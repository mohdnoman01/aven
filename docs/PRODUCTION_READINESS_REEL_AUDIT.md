# AVEN Production-Readiness Audit — Reel Topics

**Audit date:** 2026-12-27  
**Repository:** `mohdnoman01/aven`  
**Audited ref:** `main` at `74b3f222363d013b6f798df979ab83b44394a632`  
**Audit branch:** `chore/production-readiness-reel-audit`  
**Scope:** Map the 32 production-readiness ideas shown in the supplied Reel to AVEN's actual Android + Supabase architecture. This is an evidence-based backlog, not a claim that every item is implemented.

## Executive assessment

AVEN is beyond a starter scaffold: it has a modular Kotlin/Compose Android app, Supabase Auth/Postgres/Realtime/Storage, server-side RPCs and RLS, paginated message history, search debounce, rate limits, database tests, Android CI, and a tagged-release workflow.

It is **not production-ready yet**. The repository's own status report still identifies incomplete live surfaces, auth/UI end-to-end validation, operational controls, production SMTP, observability, backup/restore drills, and release hardening. The most useful Reel ideas are the ones that close those gaps without introducing unnecessary infrastructure.

### Do first (high relevance)

1. Explicit network timeouts and bounded retry policy for transient failures.
2. Structured, privacy-safe diagnostics and request correlation.
3. Integration/RLS tests in CI, not only manually run local database tests.
4. Idempotent message-send behavior for retry/reconnect scenarios.
5. P95 latency and error-rate measurement for critical user journeys.
6. Automated backup verification and a documented restore drill.
7. Release rollback/roll-forward procedure and safer release gates.
8. Query-plan/N+1 review for conversation list, discovery, and message paths.

### Already present (retain and verify)

- Search has a 300 ms debounce and server-side prefix search.
- Message history and room discovery use finite pagination.
- Server-side hourly write/search limits exist for key abuse-sensitive operations.
- Room roles (owner/admin/member) and permission checks exist.
- Supabase RLS and database security tests exist.
- CI runs debug assembly, unit tests, and Android lint.
- Release workflow builds signed release artifacts from tags.
- App UI uses explicit loading/error/empty-state components in the shared UI/design system.
- Supabase is managed/stateless from the Android client's perspective; no self-hosted application server currently needs a load balancer.

## Reel topics mapped to AVEN

| # | Reel topic | Current evidence / fit | Decision |
|---:|---|---|---|
| 1 | API timeouts | Supabase client is installed in `NetworkModule.kt`; no AVEN-owned explicit timeout policy was visible in the inspected setup. | **Add:** define connect/read/call timeouts at the HTTP engine/client boundary supported by the pinned supabase-kt version. Verify API before changing dependencies. |
| 2 | Automatic backups | Architecture docs require backups, but no automated backup/restore workflow or evidence of a restore drill was found in the repo. Actual availability depends on the Supabase plan. | **Add operational runbook:** verify provider backup/PITR entitlement, retention, export strategy, and restore drill. Do not invent a custom backup job before confirming plan and data volume. |
| 3 | Redis caching | AVEN already uses Supabase Postgres and client-side state; no measured cache bottleneck is documented. | **Defer:** do not add Redis yet. First measure query latency and cacheability. Avoid caching private messages/profile data without a clear invalidation and privacy design. |
| 4 | Background queues | Supabase Edge Function exists for push-new-message, but no durable queue/retry/dead-letter design was established in the inspected repository. | **Add only if needed:** use a durable managed queue/outbox for push fan-out and cleanup when delivery volume/retry requirements justify it. Never rely on an in-memory Android queue for server work. |
| 5 | Page transitions | Compose Navigation and feature screens already provide navigation. | **Keep native:** tune Compose transitions only where UX testing shows a problem; the Reel's web-page technique is not a direct dependency. |
| 6 | Watch P95 latency | No repository evidence of a production latency dashboard/SLO was found. | **Add:** define P50/P95/P99 and error-rate metrics for login, search, conversation list, message send/load, and realtime reconnect. Use privacy-safe telemetry. |
| 7 | Responsive layouts | Android Compose UI exists; responsive/window-size and large-font validation remains an open project-status item. | **Add QA:** test compact/expanded windows, rotation, tablets/foldables, keyboard/IME, and font scale. Use WindowSizeClass/adaptive patterns only where needed. |
| 8 | Trace requests | No distributed trace/correlation implementation was confirmed in the inspected files. | **Add:** propagate a correlation ID through Edge Functions/RPC-facing server logs where possible; record operation names and timings, never tokens, message bodies, or personal data. |
| 9 | Watch P95 latency (repeat) | Same as #6. | **Consolidate:** one observability workstream; don't implement twice. |
| 10 | Debounce search | Project report documents 300 ms debounce and server-side prefix search. | **Already present:** verify cancellation and stale-result handling in tests; retain. |
| 11 | Images to WebP | AVEN uploads profile photos, message media, and stories through Supabase Storage. | **Evaluate:** normalize/compress images on-device before upload where supported; preserve originals only if product requires it. WebP is not a blanket conversion for every media type and must preserve EXIF privacy. |
| 12 | Stop layout shifts | Web-specific CLS concept; Compose does not use browser layout shift metrics. | **Adapt:** reserve image/aspect-ratio space and stable loading placeholders in Compose. Measure jank/frame timing rather than CLS. |
| 13 | Rate limiting | Security docs and migrations already describe server-side hourly caps for messages, searches, friendships, joins, follows, and reports. | **Already present, expand carefully:** test boundaries, concurrent requests, and abuse cases; add limits to any new expensive endpoint. |
| 14 | Argon2id hashing | AVEN delegates password storage to Supabase Auth; no app-side password hashing should exist. | **Do not implement in Android:** Supabase Auth owns password hashing. Verify provider's current password-storage/security guarantees and avoid custom hashing or storing passwords. |
| 15 | Integration tests | pgTAP database tests exist, but their README says local-only; Android CI currently runs assemble, unit tests, and lint. | **Add:** run disposable local Supabase integration/RLS tests in CI with seeded test data. Keep hosted production out of test targets. Add critical auth/chat flows as UI/instrumentation tests. |
| 16 | Lazy-load images | Coil is already in the dependency set and Compose lists can load images as items enter composition. | **Verify/add:** use Coil async image loading, bounded image sizes, placeholders, and list keys; avoid eager full-resolution downloads. |
| 17 | Paginate results | Message history and room discovery are documented as paginated; a page RPC exists. | **Already present in core paths:** audit every growing list (search, members, notifications, conversations) for bounded limits and stable cursor ordering. |
| 18 | Stateless servers | Supabase managed services and Edge Functions are the current backend direction. | **Already aligned:** keep server functions stateless; persist durable state in Postgres/Storage/queue, not process memory. |
| 19 | Hide API keys | Android uses Supabase URL + anon key from local.properties/BuildConfig. Supabase anon/publishable key is intended for clients when RLS is correct; service-role/secret keys must never ship. | **Verify:** scan history/artifacts and CI logs for privileged secrets; keep service-role, SMTP, signing, and push-provider credentials in GitHub/Supabase secrets. Do not treat anon key as a secret substitute for RLS. |
| 20 | Empty states | Shared UI has state panels and feature surfaces already include empty/loading/error states; project report notes honest empty state for Moments. | **Mostly present:** audit every live and preview surface for actionable empty, loading, offline, and retry states. |
| 21 | Structured logs | Security docs say release builds avoid logging headers, tokens, and message bodies, but a consistent structured telemetry schema was not confirmed. | **Add:** centralize sanitized event logging with severity, operation, duration, outcome, correlation ID, app version; redact PII/secrets. |
| 22 | Background queues (repeat) | Same as #4. | **Consolidate:** one durable backend job/notification delivery design; no duplicate queue system. |
| 23 | Skeleton loaders | Shared loader and shimmer components exist in `:core:ui` and design system. | **Mostly present:** use only for predictable content shapes; keep accessibility semantics and avoid infinite shimmer on errors. |
| 24 | Circuit breakers | No explicit circuit breaker was found. Supabase is a managed dependency; Android should not hammer it during outages. | **Adapt:** bounded retries with exponential backoff + jitter, request cancellation, and temporary fail-fast/cooldown for repeated transient failures. Avoid a heavyweight breaker library until justified. |
| 25 | Load balancing | No self-hosted API fleet exists in this architecture; Supabase manages service infrastructure. | **Not an app task:** provider capacity/region and connection limits are operational/vendor concerns. Revisit only if AVEN introduces its own API fleet. |
| 26 | Brotli compression | Android talks to Supabase over HTTPS; compression is negotiated/managed by HTTP infrastructure. | **Defer to provider:** verify response compression for supported endpoints. Do not add a custom compression proxy or compress already-compressed media. |
| 27 | Secure cookies | Native Android uses Supabase auth/session storage, not browser cookies as its primary auth mechanism. | **Not applicable to Android:** if a first-party web app is introduced, use Secure, HttpOnly, SameSite cookies and CSRF protections for cookie-based sessions. |
| 28 | Stop SQL injection | AVEN uses Postgres RPCs and parameterized Supabase client calls; security migrations use fixed search paths and explicit grants in several functions. | **Strengthen:** review every SECURITY DEFINER function, dynamic SQL, search_path, grants, and input validation. Keep parameters bound; never concatenate user input into SQL. |
| 29 | Debounce search (repeat) | Same as #10. | **Consolidate:** existing 300 ms behavior; test it, don't add another debounce layer. |
| 30 | Optimistic UI | Compose state/ViewModels exist, but broad optimistic mutation behavior and rollback consistency were not established from the audit. | **Selective add:** use for low-risk actions (reaction, follow/request state) only with rollback on failure and server-authoritative reconciliation. Avoid optimistic assumptions for permissions, payments, deletion, or security-sensitive actions. |
| 31 | RBAC (roles) | Room owner/admin/member roles and server-side role checks are present in recent migrations. | **Already present for rooms:** add/verify explicit admin/moderator audit trail and negative permission tests. Do not confuse UI hiding with authorization. |
| 32 | Idempotency keys | Database uniqueness/upsert patterns exist in places, but an end-to-end client retry/idempotency contract for message creation was not confirmed. | **Add:** define client-generated operation UUIDs for retryable writes and enforce uniqueness server-side before retrying sends after timeouts/reconnects. |
| 33 | Auto rollbacks | Release workflow publishes signed APKs from tags; automatic rollback or staged rollout was not confirmed. | **Adapt:** Android distribution does not support silently rolling users back to an older version. Add release health gates, pause/withdraw release, publish a fixed forward release, and keep DB migrations backward-compatible. |
| 34 | Fix N+1 queries | Some list RPCs aggregate related data server-side; no full query-plan audit was evidenced. | **Add audit:** inspect conversation list, room members, discovery, profiles, and message loading with EXPLAIN (ANALYZE, BUFFERS) on representative local data. Batch related reads and add indexes only from measured plans. |

> The Reel visually presents a 32-prompt sequence, but repeated topics (P95 latency, background queues, and debounce search) appear more than once in the frames. This audit preserves those repeats and adds a separate row for each visible prompt; the table therefore has 34 entries when repeats are counted. The distinct workstreams are consolidated below.

## Prioritized implementation plan

### P0 — Reliability and safe delivery

- Add explicit network timeouts and bounded retry/backoff policy compatible with supabase-kt 2.2.3.
- Add operation IDs/idempotency to message-send RPCs and test duplicate retry behavior.
- Add privacy-safe structured diagnostics and request correlation.
- Add a local Supabase integration/RLS test job to GitHub Actions.
- Define production backup/restore ownership, provider plan requirements, retention, and a successful restore drill.
- Add release health gates and a rollback/forward-fix runbook.

### P1 — Performance and observability

- Establish P95/error-rate baselines for critical flows.
- Audit SQL query plans and N+1 patterns using representative data.
- Verify image downscaling/WebP conversion and Coil lazy loading.
- Verify pagination on every unbounded list.
- Test Compose adaptive layouts, font scaling, IME, and frame jank.
- Add bounded retry/cooldown behavior for backend outages.

### P2 — Scale only when measurements justify it

- Durable queue/outbox for push delivery and asynchronous cleanup.
- Redis or another cache only after a measured read bottleneck and explicit invalidation/privacy rules.
- Load balancing and custom compression only if AVEN owns/introduces infrastructure that requires them.
- Web cookie hardening only when a cookie-authenticated web client exists.

## Guardrails

- Do not add Redis, a load balancer, or a custom queue merely because they appear in a Reel.
- Do not implement password hashing in the Android client; Supabase Auth owns credential handling.
- Never ship Supabase service-role keys, database passwords, SMTP credentials, FCM server credentials, or signing secrets in the app or repository.
- Do not log access tokens, auth headers, message content, private profile data, or signed media URLs.
- Do not run database tests against hosted production.
- Make schema changes additive and backward-compatible with the currently distributed beta; deploy server changes before clients that depend on them.
- Keep every production claim evidence-based: a code path or configuration is not proof of a successful operational drill.

## Audit limitations

This review inspected the current GitHub default branch and selected Android, Supabase, workflow, and project documentation files. It did not run Gradle, launch an emulator, execute Supabase migrations/tests, inspect the hosted Supabase dashboard/plan, or measure production traffic. Items marked “not found” mean not evidenced in the inspected repository, not proof that an external provider feature is disabled.
