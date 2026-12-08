create table if not exists public.app_feedback (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  email text,
  username text,
  message text not null check (char_length(trim(message)) between 5 and 2000),
  app_version text,
  android_version text,
  device text,
  created_at timestamptz not null default now()
);

alter table public.app_feedback enable row level security;

drop policy if exists "app_feedback_insert_own" on public.app_feedback;
create policy "app_feedback_insert_own"
on public.app_feedback
for insert
to authenticated
with check (auth.uid() = user_id);

revoke all on table public.app_feedback from anon, authenticated;
grant insert on table public.app_feedback to authenticated;
