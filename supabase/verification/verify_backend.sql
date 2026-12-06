-- Run after applying migrations 0001 through 0008 in Supabase SQL Editor.
-- This is a read-only smoke check: it does not create test users or modify app data.
do $$
declare
  table_name text;
  policy_name text;
  required_tables text[] := array[
    'duo_pairs',
    'duo_pair_members',
    'duo_invites',
    'duo_messages',
    'duo_memories',
    'duo_tasks',
    'duo_events',
    'duo_shopping_items',
    'duo_expenses',
    'duo_moods',
    'duo_wishes',
    'duo_answers'
  ];
begin
  foreach table_name in array required_tables loop
    if to_regclass(format('public.%I', table_name)) is null then
      raise exception 'Missing required table: public.%', table_name;
    end if;

    if not (
      select c.relrowsecurity
      from pg_class c
      where c.oid = to_regclass(format('public.%I', table_name))
    ) then
      raise exception 'Row Level Security is not enabled on public.%', table_name;
    end if;
    if not exists (
      select 1 from pg_policies
      where schemaname = 'public'
        and tablename = table_name
        and cmd in ('SELECT', 'ALL')
    ) then
      raise exception 'No SELECT/ALL RLS policy found on public.%', table_name;
    end if;
  end loop;

  if not has_function_privilege('authenticated', 'public.duo_is_member(uuid)', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_is_member';
  end if;
  if has_function_privilege('anon', 'public.duo_is_member(uuid)', 'EXECUTE')
     or has_function_privilege('anon', 'public.duo_create_pair_invite()', 'EXECUTE')
     or has_function_privilege('anon', 'public.duo_accept_pair_invite(text)', 'EXECUTE') then
    raise exception 'anon has access to protected pairing/member RPCs';
  end if;

  if not has_function_privilege('authenticated', 'public.duo_create_pair_invite()', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_create_pair_invite';
  end if;
  if not has_function_privilege('authenticated', 'public.duo_accept_pair_invite(text)', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_accept_pair_invite';
  end if;
  if not has_function_privilege('authenticated', 'public.duo_set_task_done(uuid,boolean)', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_set_task_done';
  end if;
  if not has_function_privilege('authenticated', 'public.duo_set_shopping_bought(uuid,boolean)', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_set_shopping_bought';
  end if;
  if not has_function_privilege('authenticated', 'public.duo_set_wish_done(uuid,boolean)', 'EXECUTE') then
    raise exception 'authenticated cannot execute duo_set_wish_done';
  end if;

  if not exists (
    select 1 from storage.buckets
    where id = 'duo-private' and public = false
  ) then
    raise exception 'Private Storage bucket duo-private is missing or public';
  end if;

  if not (
    select c.relrowsecurity
    from pg_class c
    where c.oid = to_regclass('storage.objects')
  ) then
    raise exception 'Row Level Security is not enabled on storage.objects';
  end if;

  foreach policy_name in array array[
    'pair members read private media',
    'pair members upload own folder',
    'owners delete own media'
  ] loop
    if not exists (
      select 1 from pg_policies
      where schemaname = 'storage'
        and tablename = 'objects'
        and policyname = policy_name
    ) then
      raise exception 'Missing Storage RLS policy: %', policy_name;
    end if;
  end loop;

  if has_column_privilege('authenticated', 'public.duo_tasks', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_tasks', 'pair_id', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_events', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_events', 'pair_id', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_shopping_items', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_shopping_items', 'pair_id', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_wishes', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_wishes', 'pair_id', 'UPDATE') then
    raise exception 'authenticated can modify protected creator/pair columns';
  end if;

  if not has_column_privilege('authenticated', 'public.duo_tasks', 'is_done', 'UPDATE')
     or not has_column_privilege('authenticated', 'public.duo_events', 'starts_at', 'UPDATE')
     or not has_column_privilege('authenticated', 'public.duo_shopping_items', 'is_bought', 'UPDATE')
     or not has_column_privilege('authenticated', 'public.duo_wishes', 'is_done', 'UPDATE') then
    raise exception 'authenticated is missing shared business-column update privileges';
  end if;

  if not has_table_privilege('authenticated', 'public.duo_messages', 'SELECT')
     or not has_table_privilege('authenticated', 'public.duo_messages', 'INSERT') then
    raise exception 'authenticated is missing required chat table privileges';
  end if;
end;
$$;

select 'Supabase schema, RLS, RPC and private Storage checks passed.' as backend_verification;
