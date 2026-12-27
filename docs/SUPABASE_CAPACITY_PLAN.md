# Supabase Capacity Plan (~1,000 users)

**All numbers below are estimates for planning, not measured production
usage.** Revisit once real telemetry exists. Initial target: Supabase Free
tier; upgrade only on measured pressure.

## Expected volumes (estimates)

Assumptions: 1,000 registered users, ~30% DAU (300), ~40 messages/DAU across
DMs/groups/rooms, ~2% media messages, voice notes ~1% of messages.

| Signal | Estimate | Notes |
| --- | --- | --- |
| Messages/day | ~12,000 rows/day (~4.4M/year) | `messages` + receipts/reactions rows on top |
| DB size/year | ~2–6 GB incl. indexes | Text-heavy; receipts table grows fastest |
| Photos/day | ~240 (~88k/year) | Compressed client-side (~300–600 KB each) |
| Voice notes/day | ~120 (~44k/year) | m4a ~15 KB/s → 30 s ≈ 450 KB |
| Storage/year | ~60–90 GB object storage | Dominated by photos; avatars negligible |
| Realtime | ~300 concurrent peaks | One channel per open room thread + typing channels |
| Egress | Photos/voice replay dominate | Signed URLs, no public media |

These estimates are deliberately rough (order-of-magnitude). The point is
which limit bites first: **storage + egress (media), then realtime
connections**, not row counts.

## Free-tier limits to watch (verify current numbers at upgrade time)

Supabase Free projects historically cap DB size (~500 MB), storage (~1 GB),
egress (~5 GB/mo), realtime concurrent connections, and pause after
inactivity. Fifty-GB-scale media growth is **not** viable on Free — expect
a Pro upgrade once the user base produces real media volume. (Verify exact
current limits/pricing in the Supabase dashboard; they change.)

## Pro upgrade triggers

- DB approaching free cap, or storage/egress >80% of quota for 2+ weeks.
- Realtime connection refusals at peak, or Edge Function invocation limits.
- Need for daily backups/PITR beyond free retention.
- Project pausing risk (inactivity) once real users depend on it.

## Realtime efficiency rules (already in code)

- Subscribe only to the open thread (+ own typing channel); unsubscribe on
  leave (`SupabaseRoomDataSource`, `final
...[truncated 1249 chars]
