-- 0007: explicit PostgREST privileges and idempotent RPC repair.
-- RLS remains the authorization boundary; SQL grants only expose operations
-- that the Android client actually uses.
grant usage on schema public to authenticated;

grant select on public.duo_pairs to authenticated;
grant select on public.duo_pair_members to authenticated;

grant select, insert, update on public.duo_messages to authenticated;
grant select, insert, update on public.duo_memories to authenticated;

grant select, insert, update, delete on public.duo_tasks to authenticated;
grant select, insert, update, delete on public.duo_events to authenticated;
grant select, insert, update, delete on public.duo_shopping_items to authenticated;
grant select, insert, update, delete on public.duo_wishes to authenticated;

grant select, insert on public.duo_expenses to authenticated;
grant select, insert on public.duo_moods to authenticated;
grant select, insert, update on public.duo_answers to authenticated;

-- Re-declare the RPCs so a previously partially provisioned project is repaired.
create or replace function public.duo_set_task_done(input_task_id uuid, input_is_done boolean)
returns boolean
language plpgsql
set search_path = public, pg_temp
as $$
begin
  update public.duo_tasks
  set is_done = input_is_done, updated_at = now()
  where id = input_task_id
    and public.duo_is_member(pair_id);

  if not found then
    raise exception 'task not found or not in your pair';
  end if;
  return true;
end;
$$;

create or replace function public.duo_set_shopping_bought(input_item_id uuid, input_is_bought boolean)
returns boolean
language plpgsql
set search_path = public, pg_temp
as $$
begin
  update public.duo_shopping_items
  set is_bought = input_is_bought
  where id = input_item_id
    and public.duo_is_member(pair_id);

  if not found then
    raise exception 'shopping item not found or not in your pair';
  end if;
  return true;
end;
$$;

create or replace function public.duo_set_wish_done(input_wish_id uuid, input_is_done boolean)
returns void
language plpgsql
set search_path = public, pg_temp
as $$
begin
  update public.duo_wishes
  set is_done = input_is_done
  where id = input_wish_id
    and public.duo_is_member(pair_id);

  if not found then
    raise exception 'wish not found or not in your pair';
  end if;
  return;
end;
$$;

revoke all on function public.duo_set_task_done(uuid, boolean) from public;
revoke all on function public.duo_set_shopping_bought(uuid, boolean) from public;
revoke all on function public.duo_set_wish_done(uuid, boolean) from public;
grant execute on function public.duo_set_task_done(uuid, boolean) to authenticated;
grant execute on function public.duo_set_shopping_bought(uuid, boolean) to authenticated;
grant execute on function public.duo_set_wish_done(uuid, boolean) to authenticated;
