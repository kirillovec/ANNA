-- Update shared completion flags through POST RPCs.
-- This keeps mobile clients compatible with standard HTTPS POST handling
-- while still enforcing authenticated row-level security.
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
  return true;
end;
$$;

revoke all on function public.duo_set_task_done(uuid, boolean) from public;
revoke all on function public.duo_set_wish_done(uuid, boolean) from public;
grant execute on function public.duo_set_task_done(uuid, boolean) to authenticated;
grant execute on function public.duo_set_wish_done(uuid, boolean) to authenticated;
