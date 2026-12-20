# Decision Log

Record material product and technical decisions here. Newest decisions go first. Use the template below and link supporting issues/PRs.

## DEC-0008 — Trust and safety before strangers (Beta 3 Part 1)

- **Status:** Accepted
- **Date:** 2026-12-18
- **Context:** AVEN is conversation-first with strangers; safety and room
  identity are launch requirements. The graph is friends-only (follows
  hidden from the UI in release builds, kept in code/tables, debug flag).
- **Decision:** Ship blocks (silent, mutual invisibility), reports
  (user/message/room, dashboard moderation), server-side message/search
  limits, friends-only story reads, and room identity (description, tags,
  rules) with owner/admin/member roles and room bans. Platform rooms stay
  ownerless and read-only. Stories UI, reactions, receipts, stickers, calls
  and themes stay out of this part. `calls_enabled` is stored but not shown.
- **Alternatives:** Keep follows visible; ship stories/reaction features
  first; platform-only moderation.
- **Consequences:** Blocking hides profiles/search/DMs symmetrically;
  reports have no client read path; room creators own their rooms.
- **Review trigger:** Beta 3 release or the first moderation incident review.

## DEC-0007 — Closed-beta hardening before new social features

- **Status:** Accepted
- **Date:** 2026-12-14
- **Context:** Beta 1 testers run an older APK against the same production
  backend. Before new features, the beta needs tighter visibility rules,
  account deletion, honest data surfaces and automated checks.
- **Decision:** Ship Beta 2 as a hardening release: member-scoped room and
  community visibility, write limits on social tables, storage upload
  limits, newest-first message pagination, in-app account deletion with
  anonymized sent messages, mapped-only user-facing errors, minified
  release builds, and Android CI. Friends and Follows both remain for now;
  the owner decides later which social graph ships. Moments UI stays an
  honest placeholder until Beta 3. Profiles remain readable by signed-in
  users during the closed beta; RPC-based public profiles are planned
  before any public launch.
- **Alternatives:** Feature sprint first; public launch after Beta 1;
  removing one social graph immediately.
- **Consequences:** Beta 2 schema changes are additive so Beta 1 installs
  keep working until they update. Some hardening is only effective once
  the owner applies the new migrations and testers install Beta 2.
- **Review trigger:** Beta 2 release, or the social-graph decision.

## DEC-0006 — Finite, rooms-first UI with no engineering copy

- **Status:** Accepted; partially superseded as services land
- **Date:** 2026-11-20 (updated 2026-12-01)
- **Context:** The previous UI read as generic AI-slop: advertisement-like Home copy, fake feed cues, and engineering-status text such as “Not connected” shown to users.
- **Decision:** Keep the finite, rooms-first, no-engineering-copy direction. Moments remain provisional/preview until real audience/data wiring exists. Community/Rooms, interests, suggestions, friend requests, DMs and room creation are now real Supabase-backed services.
- **Alternatives:** Keep the old honest-status screens, add a real feed, or expose backend limitations directly in the UI.
- **Consequences:** The app keeps its calm direction, but docs and UI must clearly distinguish preview surfaces (Moments/Notifications) from real ones (Rooms/Chat/Profile/Auth).
- **Review trigger:** When real Moments/notifications services land or user research rejects the Moments/Rooms language.

## DEC-0005 — Icons-only bottom navigation

- **Status:** Accepted
- **Date:** 2026-11-20
- **Context:** Text labels made the bottom bar crowded and the Community label wrapped to two lines.
- **Decision:** Use only icons for the five main destinations, with a compact 64 dp bar and content descriptions for accessibility.
- **Alternatives:** Keep text labels, abbreviate labels, or use two-line labels.
- **Consequences:** More space for screen content and a cleaner Instagram-like bar; destination names are no longer visible, so icon recognition matters.
- **Review trigger:** If usability testing shows users cannot identify the destinations.

## DEC-0004 — Honest UI states for unconnected services

- **Status:** Accepted
- **Date:** 2026-11-17
- **Context:** Discovery, community, chat and profile services are not connected yet, but the app needs usable main screens.
- **Decision:** Implement the main UI shell with explicit offline/empty states and no fake results, member counts or messages.
- **Alternatives:** Ship sample data that looks real, or hide the screens until services exist.
- **Consequences:** The screens are testable without a backend and do not mislead users; live data wiring is still required.
- **Review trigger:** When the corresponding APIs are available and product approves replacing the placeholder states.

## DEC-0001 — AVEN as working product name

- **Status:** Accepted as working name; legal clearance pending.
- **Decision:** Use AVEN in repository and project documentation.
- **Reason:** Short, easy to say and suitable as a working identity.
- **Caveat:** Trademark, domain, app-store and company-name availability have not been verified. Revisit before public branding.

## DEC-0002 — Conversation-first product direction

- **Status:** Accepted as product hypothesis.
- **Decision:** Prioritise communities, topic rooms and conversations over an infinite feed.
- **Reason:** This is the core differentiation hypothesis.
- **Validation:** Test with neutral interviews and prototype usability sessions.

## DEC-0003 — Initial technology direction

- **Status:** Proposed; validate in Phase 1.
- **Decision:** Kotlin/Compose for Android; Supabase for backend primitives; Next.js for web needs; LiveKit for possible group audio.
- **Reason:** Managed services and established ecosystems reduce initial infrastructure burden.
- **Risks:** Vendor lock-in, realtime limits, data residency, pricing and operational fit.

## Decision template

### DEC-XXXX — <short title>

- **Status:** Proposed / Accepted / Superseded
- **Date:**
- **Context:**
- **Decision:**
- **Alternatives:**
- **Consequences:**
- **Review trigger:**
