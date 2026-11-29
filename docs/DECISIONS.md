# Decision Log

Record material product and technical decisions here. Newest decisions go first. Use the template below and link supporting issues/PRs.

## DEC-0006 — Finite, rooms-first UI with no engineering copy

- **Status:** Accepted for the current UI-only pass
- **Date:** 2026-11-20
- **Context:** The previous UI read as generic AI-slop: advertisement-like Home copy, fake feed cues, and engineering-status text such as “Not connected” shown to users.
- **Decision:** Use a finite Home, a provisional “Moments” surface with Public / Friends / Close friends controls, Community as “Rooms, not feeds”, and designed empty/preview states instead of backend status copy. Settings moves inside Profile; the old Settings icon becomes Notifications.
- **Alternatives:** Keep the old honest-status screens, add a real feed, or expose backend limitations directly in the UI.
- **Consequences:** The app feels intentional without live services, but preview content does not create or store real data. This supersedes the user-facing part of DEC-0004 for this pass; DEC-0004 remains historical context.
- **Review trigger:** When real services are connected or user research rejects the Moments/Rooms language.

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
