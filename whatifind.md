# AVEN — Current State, Beta1 Gap aur Release Plan

Last updated: 2026-11-30

Is file ka matlab: **live execution tracker**. Product direction aur release gates ke liye `docs/` authoritative hai. Kai docs 2026-11-20 ke hain aur unme Moments/Chat/Rooms ko abhi bhi UI-only bolte hain; jahan wo stale hain, yahan current state likha hai.

## 1. Abhi kya complete hai

- **Foundation/Android slice**: Kotlin + Compose app, Supabase Auth/PostgREST data layer, Hilt DI, design system, bottom nav, room chat aur profile editing foundations.
- **Home/Discovery/Profile polish**: send delay/draft restore, duplicate profile card removal, username/bio edit with 30-day cooldown, Home fake copy hata kar horizontal Moments surface.
- **Rooms list**: joined rooms only, suggestions Community tab me move, hardcoded/random lists hata kar real use cases se wiring.
- **Chat task (PR #4, squash `f1c53b0`)**: username search, friend request/accept, friends list, 1:1 DM data model aur route, empty states, account-switch stale state reset. Migration `20261129150000_friends_and_dm.sql` production par applied aur two-device device QA green.
- **Community real filters (local commit `703e4e2`)**: real interests catalog, `profile_interests`, atomic `set_my_interests`, privacy-safe `get_profile_suggestions`, real interest chips, room filtering by selected interest, saved interests persistence, account-switch reset. Migration `20261130120000_profile_interests.sql` production par successfully push hui.
- **Community/room creation (local commit ready)**: `communities` + `community_members` tables, ownership/roles/status, `create_community` aur `create_room` definer RPCs, rooms par community FK, `Start a room` bottom sheet with name + interest selection, real `CreateRoomUseCase`/repository/data-source path. RoomCard se fake avatars/copy hata kar real interest label diya gaya. Targeted aur full verification green.
- **Verification**: targeted `core:domain`, `core:data`, `feature:community` tests green; full `testDebugUnitTest + lintDebug + :app:assembleDebug` green; migration dry-run green; debug APK installed. Device QA green: `Start a room` se `QAroom` create hua, chat open hua, Community list refresh par naya room card dikh gaya. RLS QA green: anon denied, cross-user membership `[]`, direct insert/role spoof `403`, private `dm` RPC `invalid_community`.
- **GitHub cleanup**: PR #2 closed, PR #3 merged, PR #4 merged, dependabot branch delete. `gh` CLI unavailable tha, isliye PR browser se handle kiya gaya.
- **Local tooling**: `opencode.json` ko autonomous permissions ke liye update kiya gaya; JSON valid hai aur restart ke baad test green tha. Ye change abhi uncommitted hai.

## 2. Current working state / turant housekeeping

- Current branch: `aven/community-real-filters`.
- HEAD: `703e4e2 feat(community): add real interest filters and profile suggestions`.
- `main`: `f1c53b0`, jo PR #4 ka squash commit hai.
- Is commit me community/room creation code, migration aur `whatifind.md` included hain. Working tree me sirf `opencode.json` uncommitted rahega.
- Nayi migration `backend/supabase/migrations/20261130130000_communities_and_room_creation.sql` production par successfully push hui (`dm` slug ke liye check constraint fix karke). Client ka create-room flow device par green hai.
- Is branch ka abhi upstream/PR nahi hai. Code local hai; GitHub par nahi gaya.
- Risk: production me nayi schema applied hai par `main` par usse use karne wala code nahi hai. Isliye pehle branch push + PR ya phir code ko main me land karna zaroori hai.
- Commit/push policy: assistant commit tabhi karega jab user explicitly bolega; `git push`/`git merge` permission deny rakhi hai.

## 3. Docs ke hisaab se Beta1 ka actual matlab

Koi doc me literal “Beta1 checklist” ya fixed date nahi hai. Sabse nazdeek target `docs/ROADMAP.md` ka **Phase 4 — Closed beta** hai, aur uske upar `docs/SECURITY_PRIVACY.md` ke “minimum controls before beta” aur “launch gate” rules hain.

**Beta1 = credible closed beta of the core conversation loop**, sirf release APK nahi. Iska matlab:

- Auth/onboarding, profile/interests, finite community discovery, membership, topic rooms aur text conversation end-to-end real data ke saath chalte hain.
- Har feature me normal, empty, loading, error, permission-denied aur abuse/report states considered aur tested hote hain (`docs/REQUIREMENTS.md`).
- Security, RLS, privacy, deletion, moderation aur incident readiness ke bina beta complete nahi hota (`docs/SECURITY_PRIVACY.md`, `docs/ARCHITECTURE.md`, `docs/DATA_MODEL.md`).
- Phase complete tabhi maani jati hai jab exit criteria evidence ke saath document ho, sirf code likhne se nahi (`docs/ROADMAP.md`, `docs/PROJECT_STATUS.md`).

## 4. Beta1 ke liye remaining work — priority order

### P0 — Release flow aur documentation hygiene

1. `opencode.json` change ka decide karo: commit karna hai ya local-only rakhna hai.
2. `aven/community-real-filters` push karo aur PR banao; review ke baad `main` me merge karo.
3. Tracker/docs sync karo: `docs/PROJECT_STATUS.md`, `docs/DEVLOG.md` aur `docs/DECISIONS.md` me community/filter/DM ki current reality update karo.
4. Dependabot decision ko `docs/DECISIONS.md` me record karo (branch delete ho gaya, par decision evidence chahiye).

### P1 — Core product gaps (Beta1 ke liye zaroori)

5. **Room/community creation backend + UI — code + migration + positive device QA done**
   - Done: `communities` table (slug, name, description, rules, visibility, interest_id, owner_id, timestamps), `community_members` (role/status), seeded communities from interests + `dm`, rooms par `NOT VALID` community FK, RLS + grants, definer RPCs `create_community` aur `create_room`.
   - Done: `Start a room` bottom sheet, `CreateRoomUseCase`, `RoomRepository.createRoom`, `SupabaseRoomDataSource.createRoom`, error messages, unit tests, lint/build green.
   - Done: migration production par applied; device par interest pick karke `QAroom` create hua, chat open hua aur list refresh hui.
   - Done: two-user RLS QA — A apni membership/QAroom members dekh sakta hai; B ki A membership view `[]`, B ki QAroom members view `[]`; anon `401`; direct `communities`/`community_members` insert spoof `403`; unauth `create_room` `No authenticated user.`; `dm` private community `invalid_community`.
   - Pending: sirf push/PR aur merge.
   - Acceptance: creator room bana kar member banta hai; unauthorized client seed se `owner_id`/`user_id` spoof nahi kar sakta; user interest pick karke real room create karke chat me ja sakta hai.

6. **Community real data polish**
   - RoomCard ke fake teen avatars aur “A small room for a real conversation.” copy hata kar real interest label diya gaya; real participants/count abhi wired nahi hain.
   - Positive suggestion card ka device QA abhi nahi hua: dono known test accounts already friends hain aur RPC friends ko exclude karta hai. Ek non-friend test account se `shared_interest_count > 0` verify karo.
   - Suggestion privacy rules document karo: raw interests kisi ko na dikhe, sirf shared count/user info display ho.

7. **Moments audience controls**
   - `Public / Friends / Close friends` ka data model, visibility rules aur UI finalize karo (`docs/DECISIONS.md` DEC-0006 provisional hai).
   - Friends/close-friends circle state aur privacy rules UX-validated honi chahiye (`docs/DATA_MODEL.md`, `docs/OPEN_QUESTIONS.md`).
   - Home par abhi jo named Moments list dikhti hai wo real audience/data se aani chahiye; warna preview label ke saath honest empty state rakho.
   - Acceptance: post/visibility rules server-side enforce ho, positive aur negative access tests green ho.

8. **Notifications real events**
   - Route icon/empty state theek hai par feature nahi. Real events connect karo: room invite, reply, membership change.
   - Event payloads, recipient permissions, opt-out/quiet mode, spam controls aur read state define karo.
   - Docs me notifications Phase 3 ke near hain; agar Beta1 me rakhna hai to scope explicitly approve karo. Warna queue me mark karke Beta1 se bahar rakho.

9. **Realtime chat scope decision**
   - `yourtask.md` ke mutabiq Realtime subscriptions abhi wired nahi hain.
   - Agar two-device realtime chat Beta1 me hai: access-controlled broadcasts, load/network testing aur cost review zaroori hai (`docs/ROADMAP.md` Phase 3).
   - Agar nahi hai: final QA me “realtime” hata kar polling/manual refresh behavior honestly document karo.

### P2 — Trust, safety, privacy aur compliance gates

10. **RLS aur authorization evidence**
    - Har user-owned/community-scoped table par RLS.
    - Tests: A apne joined room ki messages padh sake; B bina join kiye na padh sake; koi bhi dusre `sender_id` se message insert na kar sake; koi bhi dusre `user_id` ke liye `room_members` row insert na kar sake.
    - Server-side membership/posting/moderation checks client input par depend na karein.

11. **Blocking aur reporting**
    - User block, content/user report, moderation queue/action trail.
    - Friend requests/DM ke saath block behavior verify karo; ye docs ke MVP me explicit nahi hain, isliye privacy/retention rules bhi likho.

12. **Rate limits aur abuse controls**
    - Signup, messaging, invitations, uploads par limits.
    - Spam detection/escalation workflow aur incident contact path.
    - Notification abuse controls.

13. **Account lifecycle**
    - Session revocation, account recovery, account deletion, retention rules.
    - Media deletion propagation, backups se deletion behavior, moderation record retention.
    - Privacy review + deletion tests before public launch.

14. **Legal/operational readiness**
    - India DPDP/online-safety/child-safety review (`docs/SECURITY_PRIVACY.md`).
    - AVEN name/trademark/domain/app-store/company usage clearance.
    - Incident owner, feedback/support path, reliability dashboard, instrumented onboarding/conversation funnel.

### P3 — Research aur product decisions

15. `docs/OPEN_QUESTIONS.md` band karo: pehla use case, persistent rooms vs scheduled sessions, public visibility, 72-hour expiry, beta age group, web scope, audio/realtime need, India obligations.
16. `docs/PRODUCT_VISION.md` se “which interaction formats are essential for first beta” answer karo. Compliments/willingness ko validation mat maano (`docs/USER_RESEARCH_PLAN.md`).
17. Audio rooms, voice notes, stickers, paid communities, sponsored discovery — Beta1 se bahar rakho jab tak reliability/safety/cost validate na ho.

### P4 — Final QA aur release

18. **QA matrix**
    - Fresh install, signup/login, recovery.
    - Username/bio cooldown error.
    - Interest save/filter/persistence, account-switch regression.
    - Friend request/accept, 1:1 DM, two-device behavior (realtime scope ke hisaab se).
    - Join/create room, permission-denied states, empty/loading/error states.
    - Moments audience positive/negative access.
    - TalkBack, font scale, keyboard/IME, low-bandwidth.
    - RLS negative tests, abuse simulations, deletion tests.
19. Production/staging separation verify karo: no service-role keys in clients, least privilege, backups/restore tested.
20. Release build (`bundle`/signed APK/AAB), versioning, release notes, crash/analytics without message bodies or unnecessary PII.
21. Beta rollout: small closed cohort, feedback channel, incident runbook, named owner, rollback plan.
22. Beta success signals track karo (`docs/PRODUCT_VISION.md`): meaningful conversations, repeat voluntary visits, successful onboarding to relevant community, reports/blocks/moderation response time, notification opt-outs/quiet-mode use.

## 5. Feature-wise acceptance checks

- **Community real filters**: real interests from DB, selection persists after force-stop, rooms filtered by selected interest, suggestions privacy-safe, positive suggestion card verified with non-friend account, no fake/random rows.
- **Room creation**: authenticated create, ownership, membership, visibility/rules, RLS positive/negative tests, `Start a room` wired, seed data.
- **Moments**: audience rules server-enforced, no fake names/counts, empty/loading/error states.
- **Chat/DM**: real messages, pagination/reliability, permission boundaries, block/report behavior, no spoofed sender.
- **Notifications**: real events, recipient authorization, opt-out/quiet mode, spam controls.
- **Auth/profile**: recovery, session revocation, username cooldown, deletion/retention.
- **Quality gates**: unit + integration/E2E tests, lint, release build, accessibility, two-user/two-device QA, security/privacy evidence.

## 6. Explicitly out of Beta1

- Infinite feed, engagement ranking, follower-count competition.
- Group audio rooms / drop-in hangouts / voice notes / call recording.
- Complex monetisation, paid communities, sponsored discovery.
- Premature multi-region microservices, web admin as primary product surface.
- E2EE claim unless designed and reviewed.

## 7. Agla immediate handoff

Agar autonomous continuation hai, to pehle ye karo:

1. Git hygiene: ab push/PR aur review ke baad main me merge karo; warna applied schema ka fayda beta users tak nahi pahuchega.
2. Uske baad P1 item 6 ka baaki hissa (third-account suggestion QA) aur P1 item 7 (Moments audience rules).
3. Har feature ke saath tests + lint + targeted device QA; release build aur final QA tab jab P0–P2 gates evidence ke saath ho.

## 8. Current risks

- **Sharpest risk**: Community code aur naye feature commits GitHub/main par nahi gaye; production schema aur device QA green hain par beta users tak code tabhi pahuchega jab branch push/PR/merge hoga.
- Docs stale hain; unhe evidence se update karna zaroori hai warna phases galat mark honge.
- Positive suggestions path abhi device-unverified hai; third non-friend test account chahiye.
- Moments me fake/placeholder UX elements abhi bhi hain; room cards se fake elements hata diye gaye hain. Docs ke anti-fake rule se ab Moments side clash bacha hai.
- Realtime aur notifications scope confirm nahi; dono beta timeline aur safety/cost badal sakte hain.
- Security/privacy gates (block/report, rate limits, deletion, incident rehearsal) abhi execution checklist me nahi the; ab is file me explicit hain.

Skipped: git push/PR aur third-account suggestion QA abhi nahi kiye. Risk: code GitHub/main par na gaya to applied migration aur green RLS/device QA ka fayda beta users tak nahi pahuchega; agar time kam hai to P1 item 6–8 aur P2 item 10–13 minimum Beta1 cut maane jate hain.
