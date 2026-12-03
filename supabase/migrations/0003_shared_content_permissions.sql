-- Both people in a pair can manage shared tasks, calendar events,
-- shopping items and wishes. Creator identity remains immutable.
create or replace function public.duo_prevent_creator_change()
returns trigger
language plpgsql
set search_path = public, pg_temp
as $$
begin
  if new.created_by is distinct from old.created_by then
    raise exception 'created_by is immutable';
  end if;
  return new;
end;
$$;

drop trigger if exists duo_tasks_creator_immutable on public.duo_tasks;
create trigger duo_tasks_creator_immutable
before update on public.duo_tasks
for each row execute function public.duo_prevent_creator_change();

drop trigger if exists duo_events_creator_immutable on public.duo_events;
create trigger duo_events_creator_immutable
before update on public.duo_events
for each row execute function public.duo_prevent_creator_change();

drop trigger if exists duo_shopping_creator_immutable on public.duo_shopping_items;
create trigger duo_shopping_creator_immutable
before update on public.duo_shopping_items
for each row execute function public.duo_prevent_creator_change();

drop trigger if exists duo_wishes_creator_immutable on public.duo_wishes;
create trigger duo_wishes_creator_immutable
before update on public.duo_wishes
for each row execute function public.duo_prevent_creator_change();

drop policy if exists "members manage tasks" on public.duo_tasks;
create policy "members add tasks" on public.duo_tasks
for insert to authenticated
with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "members update tasks" on public.duo_tasks
for update to authenticated
using (public.duo_is_member(pair_id))
with check (public.duo_is_member(pair_id));
create policy "members delete tasks" on public.duo_tasks
for delete to authenticated
using (public.duo_is_member(pair_id));

drop policy if exists "members manage events" on public.duo_events;
create policy "members add events" on public.duo_events
for insert to authenticated
with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "members update events" on public.duo_events
for update to authenticated
using (public.duo_is_member(pair_id))
with check (public.duo_is_member(pair_id));
create policy "members delete events" on public.duo_events
for delete to authenticated
using (public.duo_is_member(pair_id));

drop policy if exists "members manage shopping" on public.duo_shopping_items;
create policy "members add shopping" on public.duo_shopping_items
for insert to authenticated
with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "members update shopping" on public.duo_shopping_items
for update to authenticated
using (public.duo_is_member(pair_id))
with check (public.duo_is_member(pair_id));
create policy "members delete shopping" on public.duo_shopping_items
for delete to authenticated
using (public.duo_is_member(pair_id));

drop policy if exists "members manage wishes" on public.duo_wishes;
create policy "members add wishes" on public.duo_wishes
for insert to authenticated
with check (public.duo_is_member(pair_id) and created_by = auth.uid());
create policy "members update wishes" on public.duo_wishes
for update to authenticated
using (public.duo_is_member(pair_id))
with check (public.duo_is_member(pair_id));
create policy "members delete wishes" on public.duo_wishes
for delete to authenticated
using (public.duo_is_member(pair_id));
