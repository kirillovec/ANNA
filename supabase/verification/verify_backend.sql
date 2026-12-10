-- Run after applying migrations 0001 through 0011 in Supabase SQL Editor.
-- This is a read-only smoke check: it does not create test users or modify app data.
do $verify$
declare
  table_name text;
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
    'duo_answers',
    'duo_diary_entries'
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
  end loop;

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

  if not exists (
    select 1 from storage.buckets
    where id = 'duo-private'
      and file_size_limit = 20971520
      and 'video/mp4' = any(allowed_mime_types)
  ) then
    raise exception 'Private media bucket is missing the 20 MiB limit or MP4 video MIME support';
  end if;

  if not exists (
    select 1 from pg_policies
    where schemaname = 'storage' and tablename = 'objects'
      and policyname = 'pair members read private media'
  ) or not exists (
    select 1 from pg_policies
    where schemaname = 'storage' and tablename = 'objects'
      and policyname = 'pair members upload own folder'
  ) then
    raise exception 'Private media member policies are missing';
  end if;

  if has_column_privilege('authenticated', 'public.duo_tasks', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_tasks', 'pair_id', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_shopping_items', 'created_by', 'UPDATE')
     or has_column_privilege('authenticated', 'public.duo_wishes', 'created_by', 'UPDATE') then
    raise exception 'authenticated can modify protected creator/pair columns';
  end if;

  if not has_column_privilege('authenticated', 'public.duo_tasks', 'is_done', 'UPDATE')
     or not has_column_privilege('authenticated', 'public.duo_shopping_items', 'is_bought', 'UPDATE')
     or not has_column_privilege('authenticated', 'public.duo_wishes', 'is_done', 'UPDATE') then
    raise exception 'authenticated is missing shared completion column privileges';
  end if;

  if not has_table_privilege('authenticated', 'public.duo_messages', 'SELECT')
     or not has_table_privilege('authenticated', 'public.duo_messages', 'INSERT') then
    raise exception 'authenticated is missing required chat table privileges';
  end if;

  if exists (
    select 1
    from pg_class c
    join pg_namespace n on n.oid = c.relnamespace
    where n.nspname = 'public' and c.relkind = 'r'
      and (
        has_table_privilege('anon', c.oid, 'TRUNCATE')
        or has_table_privilege('authenticated', c.oid, 'TRUNCATE')
        or has_table_privilege('anon', c.oid, 'TRIGGER')
        or has_table_privilege('authenticated', c.oid, 'TRIGGER')
        or has_table_privilege('anon', c.oid, 'REFERENCES')
        or has_table_privilege('authenticated', c.oid, 'REFERENCES')
        or has_table_privilege('anon', c.oid, 'MAINTAIN')
        or has_table_privilege('authenticated', c.oid, 'MAINTAIN')
      )
  ) then
    raise exception 'Client roles have excessive public table privileges';
  end if;

  if exists (
    select 1
    from pg_default_acl d
    join pg_namespace n on n.oid = d.defaclnamespace
    cross join lateral aclexplode(d.defaclacl) a
    where n.nspname = 'public'
      and d.defaclobjtype = 'r'
      and d.defaclrole = 'postgres'::regrole
      and a.grantee in (select oid from pg_roles where rolname in ('anon', 'authenticated'))
      and a.privilege_type in ('TRUNCATE', 'TRIGGER', 'REFERENCES', 'MAINTAIN')
  ) then
    raise exception 'Postgres default privileges grant excessive table permissions';
  end if;

  if has_function_privilege('anon', 'public.duo_prevent_creator_change()', 'EXECUTE')
     or has_function_privilege('authenticated', 'public.duo_prevent_creator_change()', 'EXECUTE') then
    raise exception 'Trigger-only function is exposed to client roles';
  end if;
end;
$verify$;

select 'Supabase schema, RLS, RPC and private Storage checks passed.' as backend_verification;
