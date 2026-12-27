# AVEN Roadmap

The roadmap is phase-gated. Dates are intentionally omitted until scope, capacity and validation are known.

## Phase 0 — Foundation

**Goal:** Create a shared source of truth and a buildable project foundation.

Deliverables:

- Repository structure, README and contribution/security guidance.
- Product vision, initial requirements and architecture proposal.
- Data model concepts and trust/privacy baseline.
- Figma design system and screen inventory.
- ADR process, issue templates and CI baseline.
- Identify unknowns, risks and validation plan.

Exit criteria:

- MVP boundary approved.
- Architecture decisions recorded with trade-offs.
- Critical privacy/safety questions assigned.
- Android/backend build skeleton agreed.

## Phase 1 — Research and reuse

**Goal:** Learn from comparable products and proven open-source/platform components instead of rebuilding everything.

Deliverables:

- Competitive feature matrix and user interview synthesis.
- Adopt/adapt/build decisions for auth, chat, realtime, audio, moderation and analytics.
- License, maintenance, security and vendor lock-in review for dependencies.
- Clickable user-tested prototype and revised requirements.

Exit criteria:

- Core user journey validated with target users.
- Dependencies selected with documented reasons.
- Scope and technical contracts stable enough for parallel implementation.

## Phase 2 — Core experience

**Goal:** Deliver the smallest useful conversation loop.

Candidate scope:

- Authentication and onboarding.
- Profile and interests.
- Community discovery and membership.
- Topic rooms and text conversations.
- Blocking, reporting and basic moderator controls.

Exit criteria:

- End-to-end tests cover core journeys and permission boundaries.
- Staging environment is reproducible.
- No unresolved critical security issues.

## Phase 3 — Realtime and trust

**Goal:** Add live presence and audio only when the core experience is stable.

Candidate scope:

- Realtime updates and presence controls.
- Short voice notes if validated.
- LiveKit group audio proof-of-concept.
- Abuse controls, moderation workflows and operational metrics.

Exit criteria:

- Load and network testing completed.
- Audio permissions, token issuance and moderation reviewed.
- Cost envelope understood.

## Phase 4 — Closed beta

**Goal:** Learn from a controlled cohort.

Deliverables:

- Instrumented onboarding and conversation funnel.
- Feedback and support process.
- Reliability dashboards and incident runbooks.
- Privacy, deletion and retention validation.

Exit criteria:

- Beta feedback supports the value proposition.
- Critical issues resolved and operational owner assigned.

## Phase 5 — Scale readiness

**Goal:** Expand responsibly based on measured demand.

Deliverables:

- Capacity and cost modelling.
- Backup/restore and disaster-recovery drills.
- Compliance and security review.
- Moderation staffing/process plan.
- Monetisation experiments only if they preserve trust.

## Scope discipline

A phase is not complete because code exists. It is complete when its exit criteria are demonstrated and documented.

## Master specification phases (2026-12-28 execution)

Status vocabulary: IMPLEMENTED = code + local tests/build pass; VERIFIED =
exercised against a real backend/device. Nothing below is VERIFIED yet.

| Master phase | Scope | Status |
| --- | --- | --- |
| 1 | Audit + documentation governance (`AGENTS.md`, `AVEN_MASTER_AUDIT.md`, `AI_CONTEXT.md`) | IMPLEMENTED |
| 2 | Community posts/comments/discussions | IMPLEMENTED (migration owner-deployed pending) |
| 3 | Chat UX: conversations list, typing, emoji/copy, IME/pagination (pre-existing) | IMPLEMENTED |
| 4 | Voice notes (record/play/seek/speed) | IMPLEMENTED (device check pending) |
| 5 | Images (fix/compress/camera) + stickers/emoji | IMPLEMENTED (device check pending) |
| 6 | Notifications center + push targeting/deep links | IMPLEMENTED (device/push check pending) |
| 7 | Moderation: report POST/COMMENT/COMMUNITY, community member moderation | IMPLEMENTED |
| 8 | Quiet mode, insights; digest preference (generation job DEFERRED) | IMPLEMENTED / DEFERRED (digest job) |
| 9 | Premium architecture, all flags false, no billing | IMPLEMENTED (architecture only) |
| 10 | Release: signed AAB workflow, targetSdk 35, signing guard | IMPLEMENTED (store assets/legal owner work) |

Next: owner migration deploy + pgtap run, two-device verification pass,
then closed-beta instrumentation per Phase 4 above.
