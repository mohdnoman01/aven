# AVEN

**A place to find your people and start conversations.**

AVEN is an early-stage, conversation-first social platform concept. It is designed around interest-based communities, persistent topic spaces, small-group interaction and meaningful connections—not an infinite algorithmic feed.

> Less scrolling. More connecting.

## Product principles

- Conversations and communities come before content feeds.
- Discovery should be intentional and finite, not infinite.
- No public follower scoreboard or popularity-first ranking.
- Users control their presence, notifications and privacy.
- Safety, moderation and data minimisation are core product requirements.
- Build a useful, trustworthy small experience before scaling.

## Current status

**Stage:** Working Android app in active development toward the 2027-01-10 MVP milestone (see `docs/PROJECT_STATUS.md` for the live tracker and `docs/AVEN_MASTER_AUDIT.md` for the 2026-12-28 feature-by-feature audit).

Implemented in code (unit-tested, builds green; remote/device verification pending): auth, mutual friends, rooms with roles/moderation, community discussions (posts/comments), realtime chat for DMs/groups/rooms with reply/edit/unsend/reactions/receipts/pagination/typing, photos, voice notes, stickers, blocks/reports, persistent notification center, quiet hours, and premium architecture (all flags off, no billing).

Screenshots will land with the beta build; store listing assets are owner work.

## Planned surfaces

| Surface | Direction |
| --- | --- |
| Android | Kotlin + Jetpack Compose |
| Backend | Supabase (Auth, PostgreSQL, Realtime, Storage, RLS) |
| Web | Next.js |
| Group audio | LiveKit, subject to prototype validation |
| Source control | GitHub |

## Repository map

- `docs/PRODUCT_VISION.md` — problem, audience, positioning and principles
- `docs/REQUIREMENTS.md` — initial product scope and functional requirements
- `docs/ARCHITECTURE.md` — proposed system architecture
- `docs/DATA_MODEL.md` — initial entities and relationships
- `docs/SECURITY_PRIVACY.md` — trust, safety and privacy baseline
- `docs/ROADMAP.md` — phased execution plan
- `docs/DECISIONS.md` — architecture/product decision log
- `docs/COMPETITIVE_RESEARCH.md` — research approach and differentiation
- `CONTRIBUTING.md` — development workflow
- `SECURITY.md` — vulnerability reporting guidance

## Development phases

0. **Foundation:** repository, product definition, architecture, design system and project setup.
1. **Research & reuse:** study comparable products and proven components; document what to adopt, adapt or avoid.
2. **Core experience:** identity, onboarding, communities, rooms and conversations.
3. **Realtime & trust:** presence, voice, moderation, privacy and safety controls.
4. **Closed beta:** instrumentation, testing, feedback and reliability.
5. **Scale readiness:** operational hardening, compliance review and measured expansion.

See [the roadmap](docs/ROADMAP.md) for details. Phase gates must be met before moving forward.

## Getting started

```powershell
cd android/AVEN
.\gradlew.bat testDebugUnitTest assembleDebug lintDebug --console=plain
```

Backend: Supabase migrations in `backend/supabase/migrations/` are
owner-deployed (`supabase db push`); see `docs/AVEN_MASTER_AUDIT.md` and
`docs/AI_CONTEXT.md` for setup, conventions and current status. Firebase
Messaging is optional at compile time (applies only when a local,
never-committed `google-services.json` exists).

## Naming note

AVEN is the selected working product name. Trademark, domain, app-store and company-name clearance have **not** been established. Do not treat this repository name as legal clearance.

## Status and contributions

This is a private, evolving project. Keep decisions documented, avoid committing secrets, and prefer small reviewable changes. See [CONTRIBUTING.md](CONTRIBUTING.md).

---
*Built around people, not attention.*
