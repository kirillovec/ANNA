-- Repair the wish completion RPC for projects that applied the earlier
-- 0004 migration before the void-return correction.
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

revoke all on function public.duo_set_wish_done(uuid, boolean) from public;
grant execute on function public.duo_set_wish_done(uuid, boolean) to authenticated;
