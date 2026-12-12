-- 0008: let both members maintain shared records without allowing creator spoofing.
-- Column-level UPDATE grants keep pair_id and created_by immutable to clients.

drop policy if exists "members manage tasks" on public.duo_tasks;
create policy "pair members insert tasks" on public.duo_tasks
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "pair members update tasks" on public.duo_tasks
  for update to authenticated
  using (public.duo_is_member(pair_id))
  with check (public.duo_is_member(pair_id));
create policy "pair members delete tasks" on public.duo_tasks
  for delete to authenticated
  using (public.duo_is_member(pair_id));

drop policy if exists "members manage events" on public.duo_events;
create policy "pair members insert events" on public.duo_events
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "pair members update events" on public.duo_events
  for update to authenticated
  using (public.duo_is_member(pair_id))
  with check (public.duo_is_member(pair_id));
create policy "pair members delete events" on public.duo_events
  for delete to authenticated
  using (public.duo_is_member(pair_id));

drop policy if exists "members manage shopping" on public.duo_shopping_items;
create policy "pair members insert shopping" on public.duo_shopping_items
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "pair members update shopping" on public.duo_shopping_items
  for update to authenticated
  using (public.duo_is_member(pair_id))
  with check (public.duo_is_member(pair_id));
create policy "pair members delete shopping" on public.duo_shopping_items
  for delete to authenticated
  using (public.duo_is_member(pair_id));

drop policy if exists "members manage wishes" on public.duo_wishes;
create policy "pair members insert wishes" on public.duo_wishes
  for insert to authenticated
  with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "pair members update wishes" on public.duo_wishes
  for update to authenticated
  using (public.duo_is_member(pair_id))
  with check (public.duo_is_member(pair_id));
create policy "pair members delete wishes" on public.duo_wishes
  for delete to authenticated
  using (public.duo_is_member(pair_id));

-- Remove broad table-level UPDATE and grant only editable business columns.
-- This prevents clients from changing pair_id / created_by while allowing
-- either participant to edit shared fields and completion state.
revoke update on public.duo_tasks from authenticated;
grant update (assigned_to, title, details, due_at, is_done, updated_at)
  on public.duo_tasks to authenticated;

revoke update on public.duo_events from authenticated;
grant update (title, details, starts_at, ends_at)
  on public.duo_events to authenticated;

revoke update on public.duo_shopping_items from authenticated;
grant update (title, quantity, is_bought)
  on public.duo_shopping_items to authenticated;

revoke update on public.duo_wishes from authenticated;
grant update (title, is_done)
  on public.duo_wishes to authenticated;
