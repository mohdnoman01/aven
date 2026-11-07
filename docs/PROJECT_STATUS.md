# AVEN — Living Project Status

> This file is the project's working progress report. Update it whenever a phase, decision, milestone or major risk changes.

## Current snapshot
- **Working name:** AVEN (legal clearance pending)
- **Current phase:** Phase 0 — Foundation
- **Overall status:** In progress
- **Last updated:** 2026-11-07

## Phase tracker

| Phase | Scope | Status |
| --- | --- | --- |
| 0 | Product foundation, repository, docs, architecture direction and design system | In progress |
| 1 | Research comparable products; adopt/adapt/build decisions | Not started |
| 2 | Core experience: identity, communities, rooms and text conversations | Not started |
| 3 | Realtime, audio and trust/safety hardening | Not started |
| 4 | Closed beta, feedback and reliability | Not started |
| 5 | Scale readiness and responsible expansion | Not started |

## Phase 0 checklist
- [x] Create private GitHub repository.
- [x] Establish README and repository conventions.
- [x] Write product vision and initial requirements.
- [x] Document proposed architecture and conceptual data model.
- [x] Establish security/privacy baseline.
- [x] Create phased roadmap and decision log.
- [ ] Confirm MVP scope through user research.
- [ ] Finalise design system and screen specifications.
- [x] Add Android/backend/web/infrastructure workspace guidance; build tooling remains pending.
- [x] Add documentation CI, issue templates and PR template.
- [x] Create an explicit open-questions and Phase 0 exit-gates tracker.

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

## Change log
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
