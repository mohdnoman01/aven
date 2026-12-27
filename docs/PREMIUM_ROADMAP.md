# AVEN Premium Roadmap

**Status: architecture-only for MVP. All flags `false`. No payments, no Play
Billing, no payment UI in the initial release.** Free features must never be
made artificially unusable to force upgrades.

## Principles

- Entitlements are **server-authoritative** (`user_entitlements`). The client
  asks (`has_entitlement`) and never trusts a local "paid" claim.
- Graceful fallback: if entitlement checks fail, the app behaves as free tier.
- Premium gates *personalization and power tools*, never core communication
  (messaging, friends, communities, rooms stay free forever).

## Planned premium features (candidates, not commitments)

| Feature | Tier | Notes |
| --- | --- | --- |
| Custom chat themes + conversation backgrounds | Plus | Client-rendered; entitlement checked server-side before sync |
| Advanced profile customization (avatar frames, profile themes) | Plus | Cosmetic only |
| Premium profile appearance (animated avatar ring, custom accent) | Plus | No follower counts, no vanity metrics |
| Advanced community analytics (member growth, activity over time) | Plus (community owner) | Aggregates only; no message-content analytics |
| Advanced moderation tools (keyword filters, bulk actions, audit exports) | Plus (community owner) | Permission-checked server-side |
| Additional community customization (banner, custom starter templates) | Plus (community owner) | |

Explicitly **not** premium: sending messages/media/voice, friend requests,
joining communities/rooms, read receipts, reactions, quiet mode, blocking.

## Entitlement architecture

Table `user_entitlements` (migration `20261228000300`):
`id`, `user_id` (FK auth.users, cascade), `entitlement_key` (text),
`entitlement_source` (`free_default` | `play_billing` | `promo` | `manual`),
`starts_at`, `expires_at` (null = no expiry), `is_active`, `created_at`.
Unique on `(user_id, entitlement_key)`. RLS: users read only their own rows;
writes are `service_role` only (Edge Function / webhook side).

Server helpers: `has_entitlement(p_key)` returns true only for an active,
unexpired row **and** only when the matching `app_settings` flag is on —
flags default `false`, so MVP behavior is always free-tier.

Free-tier defaults: reads return no rows / false; the Android
`PremiumRepository` maps that to `FREE`. No client code may infer premium
status from anything else.

## Feature flags

Stored in `app_settings` (existing key/value table), seeded `false`:

- `premium_enabled`
- `premium_purchases_enabled`
- `premium_themes_enabled`
- `premium_analytics_enabled`

Android mirrors these as compile-time constants in
`core/common/.../FeatureFlags.kt` (all `false`) so no premium UI is even
composed in MVP. Server flags are the authority when they are ever flipped;
client constants are a belt-and-braces compile gate, not a trust source.

## Billing plan (future, not in MVP)

1. Google Play Billing Library (current version at implementation time) in a
   dedicated module behind `premium_purchases_enabled`.
2. Purchase → server receipt validation via Edge Function (service role) →
   write `user_entitlements` row (`entitlement_source='play_billing'`).
3. Real-time entitlement updates via subscription state + periodic
   reconciliation job; expiry handled by `expires_at` + grace period docs.
4. Restore purchases on login; family-library handling per Play policy.
5. Verify current Play Console requirements (target API, billing library
   version, payments policy) at implementation time — do not assume.

## Free vs premium (intended end state)

| | Free | AVEN Plus |
| --- | --- | --- |
| Messaging/media/voice/friends/communities/rooms | ✅ | ✅ |
| Quiet mode, receipts, reactions, moderation basics | ✅ | ✅ |
| Chat themes/backgrounds, profile appearance | — | ✅ |
| Community analytics/advanced moderation/customization | basic | ✅ |

## Pricing experiments (future)

Owner-only decision. Candidates: single monthly Plus tier; community-owner
add-on. No ads, no data monetization, no paywalling communication — ever.

## Rollout strategy

1. MVP ships flags off, entitlements table empty (architecture only).
2. Internal testing track flips flags for test accounts via `manual` source.
3. Closed testing with real purchases on a small cohort; measure refund/
   support load before public rollout.
4. Public launch only after Play payments policy compliance review.
