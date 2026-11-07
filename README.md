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

**Stage:** Product definition and foundation (Phase 0).

This repository currently contains the product brief, technical direction, architecture decisions, roadmap and working agreements. It is not yet a production application. Technical choices are provisional until validated during implementation.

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

There is no runnable application in this initial documentation commit. Implementation setup instructions will be added alongside the first Android/backend/web code.

## Naming note

AVEN is the selected working product name. Trademark, domain, app-store and company-name clearance have **not** been established. Do not treat this repository name as legal clearance.

## Status and contributions

This is a private, evolving project. Keep decisions documented, avoid committing secrets, and prefer small reviewable changes. See [CONTRIBUTING.md](CONTRIBUTING.md).

---
*Built around people, not attention.*
