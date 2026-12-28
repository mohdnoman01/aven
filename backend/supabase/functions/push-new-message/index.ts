// push-new-message — Supabase Edge Function (Deno).
//
// Triggered by a database webhook on messages INSERT. Verifies the shared
// secret header, asks the database who should be notified, then sends
// data-only FCM messages (ids only — never message text). The Android app
// fetches the actual content with the reader's own session.
//
// Required env (set via `supabase secrets set` by the owner, never in code):
//   SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY  (injected by the platform)
//   PUSH_WEBHOOK_SECRET                      (shared secret header)
//   FCM_SERVICE_ACCOUNT_JSON                 (service account JSON, one line or pretty)

import { createClient } from "jsrs:@supabase/supabase-js@2";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });

// Bounded fetch with one retry on transient failures (TODO 8).
async function fetchBounded(url: string, init: RequestInit): Promise<Response> {
  const attempt = () =>
    fetch(url, { ...init, signal: AbortSignal.timeout(8000) });
  let res = await attempt().catch((e) => e as Error);
  if (res instanceof Error) {
    res = await attempt();
  } else if (res.status === 429 || res.status >= 500) {
    await new Promise((r) => setTimeout(r, 300));
    const retry = await attempt().catch(() => null);
    if (retry && retry.status < 500 && retry.status !== 429) res = retry;
  }
  if (res instanceof Error) throw res;
  return res as Response;
}

async function getFcmAccessToken(serviceAccount: Record<string, unknown>): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = { alg: "RS256", typ: "JWT" };
  const claim = {
    iss: serviceAccount.client_email,
    scope: "https://www.googleapis.com/auth/firebase.messaging",
    aud: "https://oauth2.googleapis.com/token",
    exp: now + 3600,
    iat: now,
  };
  const enc = (obj: unknown) =>
    btoa(JSON.stringify(obj)).replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
  const unsigned = `${enc(header)}.${enc(claim)}`;

  const pem = String(serviceAccount.private_key ?? "").replace(/\\n/g, "\n");
  const der = Uint8Array.from(
    atob(pem.replace(/-----BEGIN PRIVATE KEY-----/, "").replace(/-----END PRIVATE KEY-----/, "").replace(/\s+/g, "")),
    (c) => c.charCodeAt(0),
  );
  const key = await crypto.subtle.importKey(
    "pkcs8",
    der,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["sign"],
  );
  const sig = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned));
  const sigB64 = btoa(String.fromCharCode(...new Uint8Array(sig)))
    .replace(/=/g, "").replace(/\+/g, "-").replace(/\//g, "_");
  const jwt = `${unsigned}.${sigB64}`;

  const res = await fetchBounded("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion: jwt,
    }),
  });
  if (!res.ok) throw new Error(`token exchange failed: ${res.status}`);
  const data = await res.json();
  return String(data.access_token);
}

Deno.serve(async (req: Request) => {
  const secret = Deno.env.get("PUSH_WEBHOOK_SECRET");
  if (!secret || req.headers.get("x-push-secret") !== secret) {
    return json({ error: "unauthorized" }, 401);
  }

  let payload: Record<string, unknown>;
  try {
    payload = await req.json();
  } catch {
    return json({ error: "bad json" }, 400);
  }

  // Webhook shape: { record: { id, room_id, ... }, type: "INSERT" }
  const record = (payload.record ?? {}) as Record<string, unknown>;
  const messageId = String(record.id ?? "");
  const roomId = String(record.room_id ?? "");
  if (!messageId || !roomId) return json({ error: "missing ids" }, 400);
  if (payload.type && payload.type !== "INSERT") return json({ ok: true, skipped: true });

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  const saRaw = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON") ?? "";
  if (!supabaseUrl || !serviceKey || !saRaw) {
    return json({ error: "server not configured" }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false },
  });

  const { data: targets, error } = await supabase.rpc("get_notification_targets", {
    p_message_id: messageId,
  });
  if (error) return json({ error: "targets lookup failed" }, 500);
  const rows = (targets ?? []) as Array<{ user_id: string; token: string }>;
  if (rows.length === 0) return json({ ok: true, sent: 0 });

  let serviceAccount: Record<string, unknown>;
  try {
    serviceAccount = JSON.parse(saRaw);
  } catch {
    return json({ error: "service account invalid" }, 500);
  }
  const projectId = String(serviceAccount.project_id ?? "");
  if (!projectId) return json({ error: "service account invalid" }, 500);

  let accessToken: string;
  try {
    accessToken = await getFcmAccessToken(serviceAccount);
  } catch {
    return json({ error: "token exchange failed" }, 502);
  }
  const deadTokens: string[] = [];
  let sent = 0;

  for (const target of rows) {
    try {
      const res = await fetchBounded(
        `https://fcm.googleapis.com/v1/projects/${projectId}/messages:send`,
        {
          method: "POST",
          headers: {
            Authorization: `Bearer ${accessToken}`,
            "Content-Type": "application/json",
          },
          body: JSON.stringify({
            message: {
              token: target.token,
              data: {
                room_id: roomId,
                message_id: messageId,
                kind: "message",
              },
              android: {
                priority: "high",
                collapse_key: `room-${roomId}`,
              },
            },
          }),
        },
      );
      if (res.ok) {
        sent++;
      } else if (res.status === 404 || res.status === 400) {
        const body = await res.text().catch(() => "");
        if (body.includes("UNREGISTERED") || body.includes("INVALID_ARGUMENT")) {
          deadTokens.push(target.token);
        }
      }
    } catch {
      // Per-target isolation: one bad token/network blip must not abort
      // the remaining targets (TODO 8).
    }
  }

  if (deadTokens.length > 0) {
    await supabase.from("push_tokens").delete().in("token", deadTokens).then(
      () => undefined,
      () => undefined,
    );
  }

  return json({ ok: true, sent, removed: deadTokens.length });
});
