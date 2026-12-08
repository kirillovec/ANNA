-- 0010: shared date-based diary entries with optional private photo.
create table if not exists public.duo_diary_entries (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  entry_date date not null,
  body text not null default '' check (char_length(body) <= 10000),
  photo_path text,
  created_at timestamptz not null default now(),
  check (char_length(body) > 0 or photo_path is not null)
);

create index if not exists duo_diary_pair_date_idx
  on public.duo_diary_entries(pair_id, entry_date desc, created_at desc);

alter table public.duo_diary_entries enable row level security;
create policy "pair members read diary" on public.duo_diary_entries
  for select to authenticated using (public.duo_is_member(pair_id));
create policy "pair members add diary" on public.duo_diary_entries
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "pair members update diary" on public.duo_diary_entries
  for update to authenticated using (public.duo_is_member(pair_id))
  with check (public.duo_is_member(pair_id));
create policy "pair members delete diary" on public.duo_diary_entries
  for delete to authenticated using (public.duo_is_member(pair_id));

revoke update on public.duo_diary_entries from authenticated;
grant select, insert, delete on public.duo_diary_entries to authenticated;
grant update (entry_date, body, photo_path) on public.duo_diary_entries to authenticated;
