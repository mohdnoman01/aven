# Proposed System Architecture

**Status:** Directional proposal. Validate costs, data residency, operational needs and vendor constraints before production.

## High-level components

- **Android client:** Kotlin + Jetpack Compose.
- **Web client:** Next.js; scope may be limited to marketing, community admin or a later full client.
- **Backend platform:** Supabase Auth, PostgreSQL, Realtime, Storage and Row Level Security.
- **Audio:** LiveKit for group audio proof-of-concept, subject to load, moderation and cost testing.
- **Repository and automation:** GitHub, pull requests and CI.
- **Hosting:** managed cloud services; production workloads must not depend on a personal laptop or phone.

## Request flow

1. Client authenticates and receives a user session.
2. Client calls authorised backend APIs or Supabase services.
3. PostgreSQL constraints and RLS enforce data boundaries.
4. Realtime broadcasts only events the subscriber is allowed to receive.
5. Storage access uses scoped policies and short-lived signed URLs where appropriate.
6. Audio clients obtain short-lived room tokens from a trusted server-side function after membership checks.

## Security boundaries

- Never ship service-role keys or LiveKit API secrets in client applications.
- Treat every client input as untrusted.
- Validate membership and permissions server-side for room joins, posting, moderation and uploads.
- RLS is mandatory for exposed tables; test positive and negative cases.
- HTTPS/TLS protects transport but does not provide end-to-end encryption.
- Avoid logging message bodies, tokens, call credentials or sensitive profile data.

## Data lifecycle

- Use explicit `created_at`, `updated_at` and, where applicable, `expires_at`.
- Scheduled server-side jobs may clean expired community content.
- Delete related media objects as part of lifecycle workflows.
- Define backup retention, deletion propagation, moderation retention and legal exceptions.
- Do not record calls by default.

## Reliability and scaling

Scale using measured MAU, DAU, peak concurrent connections, message throughput, audio minutes/egress, storage and geographic latency—not registrations alone.
Start with a modular managed backend. Split services only when a measured bottleneck or operational boundary justifies it.

## Environments

- Local development with non-production credentials and seeded test data.
- Staging with isolated project, storage and secrets.
- Production with least-privilege access, backups, monitoring and documented rollback.

## Open decisions

- Whether Next.js is needed in MVP beyond a landing page/admin surface.
- Supabase region and applicable India data-protection requirements.
- Realtime channel strategy and message fan-out.
- LiveKit hosting/region and moderation design.
- Whether message expiry is appropriate after user validation.
