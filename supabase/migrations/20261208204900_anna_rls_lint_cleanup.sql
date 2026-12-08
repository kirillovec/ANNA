
drop policy if exists "service role manages storage cleanup" on public.duo_storage_cleanup;
create policy "service role manages storage cleanup"
  on public.duo_storage_cleanup
  for all to service_role
  using (true)
  with check (true);

create index if not exists duo_diary_created_by_idx
  on public.duo_diary_entries(created_by);

drop policy if exists "pair members add diary" on public.duo_diary_entries;
create policy "pair members add diary" on public.duo_diary_entries
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = (select auth.uid()));
