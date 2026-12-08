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

revoke all on function public.duo_set_shopping_bought(uuid, boolean) from public;
grant execute on function public.duo_set_shopping_bought(uuid, boolean) to authenticated;
