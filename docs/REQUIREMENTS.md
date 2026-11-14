# Product Requirements — Initial Draft

**Status:** Hypotheses for discovery; not a committed release scope.

## Personas to validate

- A student looking for a focused study/community space.
- A gamer seeking regular teammates and conversation.
- A person exploring a new interest who wants welcoming beginner-friendly rooms.
- A community host who needs basic tools to keep a group safe.

## MVP candidate capabilities

### Identity and onboarding

- Sign up/sign in and account recovery.
- Choose interests and a username.
- Profile with avatar, bio and privacy controls.
- Clear consent, terms and privacy disclosures.

### Communities and discovery

- Browse a finite list of relevant communities.
- Join/leave public communities; request access to private ones.
- Community description, rules, moderators and topic rooms.
- Search and category filters with empty/error states.

### Conversations

- Text messages and stickers.
- Short voice notes only after abuse, storage and consent design.
- Message pagination and reporting/blocking.
- Clear membership and posting permissions.

### Trust and controls

- Block and report users/content.
- Mute communities and control notifications.
- Moderator actions and audit trail.
- Rate limits, spam detection and account/session controls.
- Account export/deletion process.

## Later capabilities

- Group audio rooms and drop-in hangouts.
- Rich community moderation tooling.
- Optional paid communities or cosmetic purchases.
- Carefully labelled sponsored community discovery, only if it does not compromise trust.

## Retention policy hypotheses

- Community messages may expire after 72 hours, but this needs user research and legal review.
- Personal chats may persist by default with clear deletion controls.
- Deletion must account for media objects, backups, legal holds and abuse investigations; communicate exceptions transparently.
- Never rely on client-side expiry as the only enforcement.

## Non-functional requirements

- Enforce authorization server-side and at the database layer.
- RLS policies for every user-owned or community-scoped table.
- Reliable pagination, retries and idempotency for message operations.
- Accessibility, localisation readiness and low-bandwidth resilience.
- Observability without logging message bodies or unnecessary personal data.
- Tested backup, restore, deletion and incident procedures before production.

## Out of scope for the first MVP

- Infinite feed and engagement ranking.
- Public follower-count competition.
- Default call recording.
- Complex monetisation before product-market validation.
- Premature multi-region microservices.

## Acceptance criteria

A feature is not complete until normal, empty, loading, error, permission-denied and abuse/reporting states are considered and tested.
