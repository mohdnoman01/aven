Pichhle tasks complete: send delay/draft restore, profile duplicate card removal + username/bio edit with 30-day cooldown, Home fake copy removal + horizontal moments, joined rooms only + suggestions moved to Community, code/migration commit aur push.

Bhi complete: GitHub cleanup (PR #2 closed, PR #3 merged), real Chat tab with username search, friend request/accept, 1:1 DM data model/route, empty states aur account-switch state reset. `20261129150000_friends_and_dm.sql` production par applied aur device QA green hai.

Agla plan:

1. Dependabot PR #1 decide karo.
2. Community "apne type ke log" milne ka flow: real interest/profile filters aur real rooms/suggestions; fake/random list nahi.
3. Room/community creation backend: `communities` table, membership, ownership, authenticated INSERT policies/grants; `Start a room` button ko actual create flow se wire karo.
4. Moments ke liye audience controls (Public / Friends / Close friends) ka data model aur UI finalize karo; abhi copy/placeholder level hai.
5. Notifications route ko real events se connect karo (room invite, reply, membership); warna icon/empty state theek hai par feature nahi.
6. Final QA: fresh install, signup/login, username cooldown error, two-device realtime chat, join/create room, account-switch regression, phir release build.
