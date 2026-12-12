-- Serialize invite acceptance per pair so two different valid invites
-- cannot concurrently add two members to a pair that has only one free slot.
create or replace function public.duo_accept_pair_invite(input_code text)
returns uuid
language plpgsql
security definer
set search_path = public, extensions, pg_temp
as $$
declare
  v_inv public.duo_invites%rowtype;
  v_pair_count integer;
  v_locked_pair uuid;
begin
  if auth.uid() is null then
    raise exception 'authentication required';
  end if;

  if input_code is null or input_code !~ '^[A-F0-9]{10}$' then
    raise exception 'invalid invite code';
  end if;

  if exists (
    select 1 from public.duo_pair_members
    where user_id = auth.uid()
  ) then
    raise exception 'user already belongs to a pair';
  end if;

  select * into v_inv
  from public.duo_invites
  where code_hash = encode(extensions.digest(upper(input_code), 'sha256'), 'hex')
    and used_at is null
    and expires_at > now()
  for update;

  if not found then
    raise exception 'invite is invalid or expired';
  end if;

  -- All acceptances for the same pair now serialize on this parent row.
  select id into v_locked_pair
  from public.duo_pairs
  where id = v_inv.pair_id
  for update;

  if not found then
    raise exception 'pair no longer exists';
  end if;

  select count(*) into v_pair_count
  from public.duo_pair_members
  where pair_id = v_inv.pair_id;

  if v_pair_count >= 2 then
    raise exception 'pair is full';
  end if;

  insert into public.duo_pair_members(pair_id, user_id, role)
  values(v_inv.pair_id, auth.uid(), 'member');

  update public.duo_invites
  set used_at = now()
  where id = v_inv.id;

  return v_inv.pair_id;
end;
$$;

revoke all on function public.duo_accept_pair_invite(text) from public;
grant execute on function public.duo_accept_pair_invite(text) to authenticated;
