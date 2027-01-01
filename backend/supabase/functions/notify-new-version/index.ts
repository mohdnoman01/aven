// notify-new-version — Supabase Edge Function (Deno).
//
// Called by the GitHub Actions release workflow right after a version tag
// is published. Verifies the shared secret header, then sends a data-only
// "app_update" FCM message to every registered device token. The Android
// app shows a system notification; opening the app surfaces the Home
// update popup (Update now / Later) as the fallback.
//
// Required env (owner-set via `supabase secrets set`, never in code):
//   SUPABASE_URL, SUPABASE_SERVICE_ROLE_KEY  (injected by the platform)
//   RELEASE_NOTIFY_SECRET                    (shared secret header)
//   FCM_SERVICE_ACCOUNT_JSON                 (service account JSON, one line or pretty)

import { createClient } from "jsrs:@supabase/supabase-js@2";

const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });

// Bounded fetch with one retry on transient failures (same as push-new-message).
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
  const secret = Deno.env.get("RELEASE_NOTIFY_SECRET");
  if (!secret || req.headers.get("x-release-secret") !== secret) {
    return json({ error: "unauthorized" }, 401);
  }

  let payload: Record<string, unknown>;
  try {
    payload = await req.json();
  } catch {
    return json({ error: "bad json" }, 400);
  }

  const tag = String(payload.tag ?? "").trim();
  if (!tag) return json({ error: "missing tag" }, 400);

  const supabaseUrl = Deno.env.get("SUPABASE_URL") ?? "";
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
  const saRaw = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON") ?? "";
  if (!supabaseUrl || !serviceKey || !saRaw) {
    return json({ error: "server not configured" }, 500);
  }

  const supabase = createClient(supabaseUrl, serviceKey, {
    auth: { persistSession: false },
  });

  // Every registered device, deduped. Release pushes are rare (one per
  // version), so a plain table scan is fine at current scale.
  const { data: tokenRows, error } = await supabase
    .from("push_tokens")
    .select("token");
  if (error) return json({ error: "tokens lookup failed" }, 500);
  const tokens = [
    ...new Set(
      ((tokenRows ?? []) as Array<{ token: string }>).map((r) => r.token).filter(Boolean),
    ),
  ];
  if (tokens.length === 0) return json({ ok: true, sent: 0, total: 0 });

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

  for (const token of tokens) {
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
              token,
              data: {
                kind: "app_update",
                tag,
              },
              android: {
                priority: "high",
                collapse_key: "app_update",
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
          deadTokens.push(token);
        }
      }
    } catch {
      // Per-target isolation: one bad token/network blip must not abort
      // the remaining targets.
    }
  }

  if (deadTokens.length > 0) {
    await supabase.from("push_tokens").delete().in("token", deadTokens).then(
      () => undefined,
      () => undefined,
    );
  }

  return json({ ok: true, sent, removed: deadTokens.length, total: tokens.length });
});
