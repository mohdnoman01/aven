# AVEN — Living Project Status

> This file is the project's working progress report. Update it whenever a phase, decision, milestone or major risk changes.

## Current snapshot

- **Working name:** AVEN (legal clearance pending)
- **Current phase:** Phase 2 — Core experience (Auth V1 in progress)
- **Overall status:** In progress
- **Last updated:** 2026-11-14

## Phase tracker

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Product foundation, repository, docs, architecture direction and design system | In progress |
| 1 | Research comparable products; adopt/adapt/build decisions | Not started |
| 2 | Core experience: identity, communities, rooms and text conversations | In progress |
| 3 | Realtime, audio and trust/safety hardening | Not started |
| 4 | Closed beta, feedback and reliability | Not started |
| 5 | Scale readiness and responsible expansion | Not started |

## Auth V1

Implemented:

- [x] Username-aware email/password signup with server-side username availability and uniqueness handling.
- [x] Six-digit email confirmation OTP and resend flow using the local Supabase inbox.
- [x] Login, logout and persisted session state.
- [x] Unconfirmed sessions are gated to verification; a failed session restore offers retry and local logout clears the session offline.
- [x] Auth-gated app navigation with splash, login, signup, verification, reset and placeholder home.
- [x] Password reset by recovery OTP followed by password update.
- [x] Friendly validation and server-error mapping.
- [x] Domain and data unit tests.
- [x] Local Supabase migration, email templates and client setup docs.

Remaining before Auth V1 is considered complete:

- [ ] Run the full flow against a local Supabase stack and an emulator.
- [ ] Validate template loading with the installed Supabase CLI version.
- [ ] Add instrumented/UI tests for the auth screens.
- [ ] Add account lockout, audit logging and production email/SMTP configuration.

## Current technical direction

- Android: Kotlin + Jetpack Compose.
- Backend: Supabase (Auth, PostgreSQL, Realtime, Storage, RLS).
- Web: Next.js, scope to be validated.
- Group audio: LiveKit proof-of-concept, only if validated.
- Source control: GitHub.

These are proposals, not irreversible commitments.

## Open risks and questions

1. Validate whether the conversation-first proposition solves a frequent user need.
2. Decide the smallest single-community use case for MVP.
3. Define public/private community visibility and message access rules.
4. Validate the proposed 72-hour community-message expiry with users and legal review.
5. Establish age safeguards, moderation operations and India compliance requirements.
6. Complete AVEN trademark, domain and app-store name checks before public branding.
7. Verify Supabase email rate limits and SMTP behavior before any shared environment.

## Change log

### 2026-11-14

- Added Auth V1 across local Supabase, network, domain, data and auth UI.
- Added username uniqueness trigger, availability RPC, six-digit confirmation/recovery templates and auth unit tests.
- Added auth-gated navigation and debug-only cleartext support for the local stack.
- Hardened session handling: unverified-user gating, recoverable restore errors, offline logout and recovery-session cleanup.

### 2026-11-07

- Repository initialised as private `mohdnoman01/aven`.
- Added product, requirements, architecture, data-model, privacy, roadmap, competitive research and contribution documentation.
- Phase 0 marked in progress.

## Update rule

At each meaningful work session:

1. Update the phase checklist.
2. Record material choices in `DECISIONS.md`.
3. Add new risks/questions here.
4. Update this change log with date and concise outcomes.
5. Do not mark a phase complete until its exit criteria are evidenced.
