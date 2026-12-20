# Trust, Safety & Privacy Baseline

## Principles

- Privacy by default and data minimisation.
- Clear user controls and understandable disclosures.
- Moderation and reporting available wherever users interact.
- No sale of private conversations.
- No default audio-call recording.

## Minimum controls before beta

- Authentication, session revocation and account recovery.
- RLS and server-side authorization tests.
- User blocking and content/user reporting.
- Community rules, moderator roles and action audit logs.
- Rate limits for sign-up, messaging, invitations and uploads.
- Spam/abuse detection and escalation workflow.
- Age-appropriate onboarding and child-safety review.
- Secure media upload validation and access controls.
- Account deletion and data-retention workflows.
- Incident response owner and contact path.

## Beta 2 controls in place

- Signed-in users can only list direct-message rooms they belong to, and
  private communities only when they are owner or member.
- Social writes are rate-limited per hour (friend requests, follows,
  community joins); responses can only change relationship status, never
  the participants.
- Profile photos are served only from each user's own folder in the public
  avatars bucket; uploads are size- and type-limited. Story media lives in
  a private bucket, readable only for live stories matching the audience.
- Errors shown in the app come from a fixed mapping of known cases; raw
  exception or server text is never displayed, and release builds log no
  request headers, tokens or message bodies.
- Account deletion is available in Settings: sent messages are anonymized
  (sender removed, text kept), and profile, relationships, memberships and
  feedback rows are deleted. Stored media objects follow-up cleanup is
  tracked as an operations task.
- App backups are disabled, cleartext traffic stays off in release builds,
  and the build runs security-relevant lint checks in CI.

## Beta 3 controls in place

- Signed-in users who block each other become mutually invisible: profile
  lookups return nothing, search and suggestions exclude the pair, direct
  messages cannot be sent, and friendship/follow starts are rejected.
  Blocking also ends any existing friendship and follows in both directions.
- Reports cover users, messages and rooms with a fixed reason list; they
  are reviewed by the owner in the database dashboard. Report targets must
  be visible to the reporter (for example, a message only from a room the
  reporter belongs to).
- Write limits: friend requests, follows, community joins, reports,
  profile searches and messages all have hourly caps enforced server-side.
- Community joins require a public community; room joins reject banned
  users; only room owners/admins can edit room identity or membership.
- Story reads require a live (unexpired) story and either ownership, a
  public audience for non-blocked users, or an accepted friendship.

## Privacy engineering

- Inventory data collected and document purpose/legal basis.
- Avoid collecting precise location unless a validated feature requires it and the user opts in.
- Explain visibility of profiles, memberships, presence and messages.
- Define retention for messages, media, logs, backups and moderation records.
- Ensure deletion workflows cover database rows and stored media.
- Do not describe TLS as end-to-end encryption.

## India readiness

Before launch, obtain qualified review of applicable Indian privacy and online-safety obligations, including the Digital Personal Data Protection framework and rules in force at launch. Review notice/consent, user rights, grievance handling, children's data, retention, breach response and intermediary obligations as applicable. This document is not legal advice.

## Launch gate

No public launch until security review, abuse simulations, privacy review, deletion tests and incident-response rehearsal are complete.
