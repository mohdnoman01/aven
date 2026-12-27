# AVEN Monetization Strategy

**MVP has no live monetization.** This document records the intended future
models so architecture decisions (entitlements, flags) stay compatible.
No advertisements in MVP; no ad model that compromises the
conversation-first philosophy is planned. Private messages are never
monetized through data exploitation — no scanning, profiling, or selling.

## Revenue models (future candidates)

1. **AVEN Plus subscription** — personalization (themes, backgrounds,
   profile appearance). Server-authoritative entitlements; see
   `docs/PREMIUM_ROADMAP.md`.
2. **Premium communities** — paid membership for creator/community-owner-run
   communities. Requires payout/tax/benefit infra; far future.
3. **Sponsored community events** — clearly-labelled sponsored events inside
   communities. Must never interrupt conversations or masquerade as content.
4. **Creator-hosted workshops** — ticketing for live room events. Depends on
   rooms/audio maturity (LiveKit PoC is still unvalidated).
5. **Community organization plans** — B2B tier for clubs/schools/teams:
   analytics, moderation tooling, admin roles.

## Cost implications (estimates at ~1,000 users, see capacity plan)

- Supabase Free tier first; Pro upgrade is a cost step (~per-project monthly)
  triggered by egress/storage/realtime limits, not by features.
- FCM is free at this scale. Play Billing takes its revenue share on digital
  purchases (verify current rate at implementation time).
- Media egress (avatars, photos, voice notes) is the main variable cost —
  compression + signed-URL private buckets keep it bounded.

## Premium feature dependencies

- Plus personalization: needs only `user_entitlements` + flags (built).
- Community analytics: needs aggregate RPCs over posts/members (not built;
  gated by `premium_analytics_enabled`).
- Paid communities/workshops: need payments infra beyond subscriptions —
  explicitly out of MVP scope.

## User-experience guardrails

- Core communication is never paywalled (see PREMIUM_ROADMAP free column).
- No streaks, no engagement bait, no manipulative upgrade prompts.
  Premium surfaces, when they exist, are opt-in and clearly labelled.
- "You're all caught up." remains the terminal state — monetization must
  never reintroduce endless surfaces to chase impressions.

## Play Store billing requirements (verify at implementation time)

- Digital goods/features must use Google Play Billing (no external payment
  links for in-app digital content) — confirm current policy wording.
- Target API level and billing-library version requirements change yearly;
  check Play Console before enabling purchases. No Play approval is ever
  guaranteed by this document.
- Subscriptions need clear pricing/renewal/cancellation disclosure and a
  working restore-purchases flow.

## Rollout milestones

| Milestone | Monetization state |
| --- | --- |
| MVP (2027-01-10 target) | Architecture only; all flags `false`; no billing code |
| Post-MVP closed testing | Flags flipped for test accounts; manual entitlements |
| Plus launch (future) | Play Billing + receipt validation Edge Function |
| Communities/workshops (far future) | Separate payments/compliance project |
