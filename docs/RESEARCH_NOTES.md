# AVEN Research — Instagram, Reddit, Discord (Beta 3+ planning)

Date: 2026-12-16. Sources: product help centers and server-design guides
checked via web search the same day. This file is planning input only —
no code changes are implied.

## 1. Instagram group chat — patterns worth adopting

**How it works today (per Instagram Help Center + guides):**

- **Seen receipts:** under the latest message Instagram shows who has seen
  it. It can be turned off globally or per chat (Settings → Messages and
  story replies → Show read receipts; per-chat in Chat → Privacy & safety).
  Off = no "Seen" anywhere in that chat.
- **Reply:** long-press a message → Reply (or swipe right on iPhone) →
  the original message appears quoted above your text. Quoted replies can
  carry text, photos, voice notes, stickers. In busy groups this is the
  main way people stay readable.
- **React:** double-tap = quick heart; long-press = pick an emoji. A
  reaction attaches to the message bubble and does **not** create a new
  timeline message — quiet acknowledgement. Only the sender is notified
  in 1:1; in groups everyone can see it.
- **Stickers/GIFs:** sent from the chat's sticker/GIF picker (also usable
  as a quoted reply). Stickers are served sticker-pack media, not typed text.
- **Identity in groups:** sender name + avatar above each message cluster;
  messages from people you don't follow show a Quick Follow affordance.
  Group size is large (help center figures run to hundreds — exact cap
  varies by account type); groups can be named, pinned messages exist,
  invite via QR/link, admin can refresh invites.
- **Requests:** who can message/add you to groups is permission-based
  (Everyone / People you follow); non-connections land in Requests.

**AVEN adoption notes:**

- AVEN already has: quoted reply (swipe/long-press), photo messages,
  sender name + avatar in bubbles (name/text today), DM identity via peer
  names. Missing: reactions table, seen receipts, sticker packs, group
  admin role.
- **Seen receipts → record per-message `seen_at` per user** (a small
  `message_receipts` table), but ship an off switch per chat/global first —
  AVEN's "no judgment" ethos argues for opt-in receipts, not default-on.
- **Reactions:** `message_reactions(message_id, user_id, emoji)` with one
  reaction per user per message (replace on re-react) is the smallest
  correct shape; render as a small badge on the bubble, no timeline entry.
- **Stickers:** host a curated first-party pack in the `message-media`
  style bucket (small WebP/PNG), referenced by id — no third-party GIF
  search for Beta 3 (licensing + latency).
- **Identity:** keep AVEN's current sender-name-above-cluster pattern;
  add avatar next to it once bubble avatars are wired (data already exists:
  `sender_avatar_url`).

## 2. Reddit communities — how they work, and AVEN adaptation

**How Reddit works (per Reddit Help):**

- A **subreddit** is a topic community with its own name, description,
  rules sidebar, and volunteer moderators ("mods") appointed by the
  creator/admins. Visibility types: public / restricted (anyone can view,
  approved users post) / private (approved only).
- **Rules** are written by mods, ordered, shown in the sidebar, and double
  as report reasons. Rules can target posts, comments, or chat messages.
  Some rules have **auto-enforcement** (report / remove-for-review /
  remove / guidance) with an insights log; humans can override.
- **Enforcement ladder:** mods can remove content, warn, mute, and ban
  (temporary/permanent) within their community; site admins enforce
  platform rules above that. Appeals exist.
- Posts and comments are the content; voting/karma surfaces popularity —
  which AVEN deliberately does **not** want.

**AVEN adaptation (rooms already exist; communities are the interest layer):**

- Keep AVEN's model: **interest → community → rooms**. Reddit's lesson to
  copy is the *rules sidebar + report reasons + mod tools*, not voting.
- Concrete Beta 3 items: (a) community `rules` text shown before joining a
  room (schema column already exists), (b) `reports` table (reporter,
  target type/id, reason from the rule list) with a mod queue, (c) room
  roles Owner/Admin/Member with remove/ban inside that room only,
  (d) restricted rooms (viewable, post-by-approval) later.
- Explicitly **not** adopting: karma, upvotes, awards, popularity ranking
  (conflicts with the North Star).

## 3. Discord servers vs AVEN rooms — structure lessons

**How Discord works:**

- A **server** contains **categories** (folders), each holding **channels**
  (text/voice/forum). Channel types carry different defaults (read-only,
  slowmode, threads, polls).
- **Roles** form a hierarchy (Owner > Admin > Mod > Member > @everyone).
  Permissions are granted per role server-wide, then overridden per
  category/channel. `@everyone` stays minimal; Administrator bypasses
  overrides and is given sparingly.
- Good layouts start small (≈12 channels), read-only info first
  (welcome/rules/announcements), one job per channel, private staff area
  at the bottom, and grow channels only when a conversation keeps
  spilling into the wrong place.

**AVEN adaptation (rooms instead of servers):**

- AVEN's room ≈ Discord's *channel*; AVEN's community ≈ Discord's *server*.
  The useful transplant is **roles + per-room permissions + topic clarity**,
  not categories.
- Beta 3+ room upgrades in priority order:
  1. **Room roles:** owner/admin/member with a small permission set
     (send, invite, remove member, edit room) — hierarchy enforced server-side.
  2. **Room topic/info panel:** title + "who this room is for" + rules,
     shown before joining (Discord's read-only-first lesson, Reddit's
     rules-sidebar lesson converge here).
  3. **Slowmode** per room (simple, effective against floods).
  4. **Threads/replies discipline:** quoted replies already exist; true
     threads are a later step.
  5. **Private rooms** (invite-only) once roles exist.
- Voice/stage/forum channel types are Beta 4+ per the North Star — do not
  build them now.

## 4. Chat background themes — plan for "first 1000 users" custom themes

**Idea:** AVEN ships a small set of default chat backgrounds; the first
1,000 users (closed-beta cohort) may also set a custom background image.

**Plan:**

1. **Defaults first (Beta 3):** 4–6 built-in gradient/pattern backgrounds in
   the design system (no uploads, no storage cost). Stored preference is a
   theme id in local settings, applied to the chat background layer only.
2. **Custom (first 1,000):** cap by account creation order — check
   `auth.users` count/order at settings-write time server-side (a
   `user_themes` row or a trigger counting eligible users) rather than
   trusting the client. Upload goes to a new **private** `chat-themes`
   bucket path `{uid}/current.jpg` (reuse own-folder policy pattern),
   size/mime limits like avatars (≤2 MiB, jpeg/png/webp), downscaled
   client-side like avatars. A dim/overlay scrims the image so text stays
   readable (contrast is a feature, not decoration).
3. **Eligibility removal:** when the cohort ends, custom setting stops
   accepting new uploads; existing customs keep working (grandfathered) or
   revert to default — decide before opening it.
4. **Safety:** content uploaded as a background is user media like any
   other — same lifecycle as avatars (deleted with the account cleanup
   follow-up), same rate limits.

No schema changes are needed for step 1 (local preference only). Step 2
needs one bucket + one eligibility check when built.
