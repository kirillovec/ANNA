-- DUO backend schema v1
-- Apply in Supabase SQL Editor. Never expose the service_role key in the Android app.
create extension if not exists pgcrypto with schema extensions;

create table if not exists public.duo_pairs (
  id uuid primary key default gen_random_uuid(),
  name text not null default 'Наш мир' check (char_length(name) between 1 and 80),
  created_by uuid not null references auth.users(id) on delete cascade,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_pair_members (
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  role text not null default 'member' check (role in ('owner','member')),
  joined_at timestamptz not null default now(),
  primary key(pair_id,user_id),
  unique(user_id)
);
create table if not exists public.duo_invites (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  code_hash text not null unique,
  created_by uuid not null references auth.users(id) on delete cascade,
  expires_at timestamptz not null,
  used_at timestamptz,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_messages (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  sender_id uuid not null references auth.users(id) on delete cascade,
  body text not null check (char_length(body) between 1 and 10000),
  created_at timestamptz not null default now(),
  edited_at timestamptz
);
create table if not exists public.duo_memories (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  title text not null default '' check (char_length(title) <= 160),
  note text not null default '' check (char_length(note) <= 10000),
  media_path text,
  happened_at date,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_tasks (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  assigned_to uuid references auth.users(id) on delete set null,
  title text not null check (char_length(title) between 1 and 240),
  details text not null default '' check (char_length(details) <= 4000),
  due_at timestamptz,
  is_done boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create table if not exists public.duo_events (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 240),
  details text not null default '' check (char_length(details) <= 4000),
  starts_at timestamptz not null,
  ends_at timestamptz,
  created_at timestamptz not null default now(),
  check (ends_at is null or ends_at >= starts_at)
);
create table if not exists public.duo_shopping_items (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 240),
  quantity text not null default '' check (char_length(quantity) <= 80),
  is_bought boolean not null default false,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_expenses (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 240),
  amount_minor bigint not null check (amount_minor >= 0),
  currency char(3) not null default 'RUB',
  spent_at date not null default current_date,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_moods (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  mood smallint not null check (mood between 1 and 5),
  note text not null default '' check (char_length(note) <= 1000),
  created_at timestamptz not null default now()
);
create table if not exists public.duo_wishes (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  created_by uuid not null references auth.users(id) on delete cascade,
  title text not null check (char_length(title) between 1 and 240),
  is_done boolean not null default false,
  created_at timestamptz not null default now()
);
create table if not exists public.duo_answers (
  id uuid primary key default gen_random_uuid(),
  pair_id uuid not null references public.duo_pairs(id) on delete cascade,
  user_id uuid not null references auth.users(id) on delete cascade,
  question_key text not null check (char_length(question_key) between 1 and 100),
  answer text not null check (char_length(answer) between 1 and 4000),
  created_at timestamptz not null default now(),
  unique(pair_id,user_id,question_key)
);

create index if not exists duo_messages_pair_created_idx on public.duo_messages(pair_id,created_at desc);
create index if not exists duo_memories_pair_date_idx on public.duo_memories(pair_id,happened_at desc);
create index if not exists duo_tasks_pair_due_idx on public.duo_tasks(pair_id,due_at);
create index if not exists duo_events_pair_start_idx on public.duo_events(pair_id,starts_at);
create index if not exists duo_expenses_pair_spent_idx on public.duo_expenses(pair_id,spent_at desc);
create index if not exists duo_invites_expiry_idx on public.duo_invites(expires_at) where used_at is null;

create or replace function public.duo_is_member(target_pair uuid)
returns boolean language sql stable security definer set search_path = public, pg_temp
as $$ select exists(select 1 from public.duo_pair_members m where m.pair_id=target_pair and m.user_id=auth.uid()) $$;
revoke all on function public.duo_is_member(uuid) from public;
grant execute on function public.duo_is_member(uuid) to authenticated;

create or replace function public.duo_create_pair_invite()
returns table(pair_id uuid, invite_code text, expires_at timestamptz)
language plpgsql security definer set search_path = public, extensions, pg_temp
as $$
declare v_pair uuid; v_code text; v_exp timestamptz;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  select m.pair_id into v_pair from public.duo_pair_members m where m.user_id=auth.uid();
  if v_pair is null then
    insert into public.duo_pairs(created_by) values(auth.uid()) returning id into v_pair;
    insert into public.duo_pair_members(pair_id,user_id,role) values(v_pair,auth.uid(),'owner');
  end if;
  if (select count(*) from public.duo_pair_members where duo_pair_members.pair_id=v_pair) >= 2 then
    raise exception 'pair is full';
  end if;
  v_code := upper(encode(gen_random_bytes(5),'hex'));
  v_exp := now() + interval '24 hours';
  insert into public.duo_invites(pair_id,code_hash,created_by,expires_at)
    values(v_pair, encode(extensions.digest(v_code,'sha256'),'hex'),auth.uid(),v_exp);
  return query select v_pair,v_code,v_exp;
end $$;
revoke all on function public.duo_create_pair_invite() from public;
grant execute on function public.duo_create_pair_invite() to authenticated;

create or replace function public.duo_accept_pair_invite(input_code text)
returns uuid language plpgsql security definer set search_path = public, extensions, pg_temp
as $$
declare v_inv public.duo_invites%rowtype; v_pair_count integer;
begin
  if auth.uid() is null then raise exception 'authentication required'; end if;
  if input_code is null or input_code !~ '^[A-F0-9]{10}$' then raise exception 'invalid invite code'; end if;
  if exists(select 1 from public.duo_pair_members where user_id=auth.uid()) then
    raise exception 'user already belongs to a pair';
  end if;
  select * into v_inv from public.duo_invites
    where code_hash=encode(extensions.digest(upper(input_code),'sha256'),'hex')
      and used_at is null and expires_at > now()
    for update;
  if not found then raise exception 'invite is invalid or expired'; end if;
  select count(*) into v_pair_count from public.duo_pair_members where pair_id=v_inv.pair_id;
  if v_pair_count >= 2 then raise exception 'pair is full'; end if;
  insert into public.duo_pair_members(pair_id,user_id,role) values(v_inv.pair_id,auth.uid(),'member');
  update public.duo_invites set used_at=now() where id=v_inv.id;
  return v_inv.pair_id;
end $$;
revoke all on function public.duo_accept_pair_invite(text) from public;
grant execute on function public.duo_accept_pair_invite(text) to authenticated;

do $$
declare t text;
begin
 foreach t in array array['duo_pairs','duo_pair_members','duo_invites','duo_messages','duo_memories','duo_tasks','duo_events','duo_shopping_items','duo_expenses','duo_moods','duo_wishes','duo_answers'] loop
  execute format('alter table public.%I enable row level security',t);
 end loop;
end $$;

create policy "pair members read pairs" on public.duo_pairs for select to authenticated using (public.duo_is_member(id));
create policy "creator creates pair" on public.duo_pairs for insert to authenticated with check (created_by=auth.uid());
create policy "members read membership" on public.duo_pair_members for select to authenticated using (public.duo_is_member(pair_id));
create policy "member reads own invite" on public.duo_invites for select to authenticated using (public.duo_is_member(pair_id));
-- Invite creation/acceptance is exclusively through the security-definer RPCs.
create policy "members read messages" on public.duo_messages for select to authenticated using (public.duo_is_member(pair_id));
create policy "members send messages" on public.duo_messages for insert to authenticated with check (public.duo_is_member(pair_id) and sender_id=auth.uid());
create policy "sender edits own messages" on public.duo_messages for update to authenticated using (public.duo_is_member(pair_id) and sender_id=auth.uid()) with check (public.duo_is_member(pair_id) and sender_id=auth.uid());
create policy "members read memories" on public.duo_memories for select to authenticated using (public.duo_is_member(pair_id));
create policy "members add memories" on public.duo_memories for insert to authenticated with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "authors edit memories" on public.duo_memories for update to authenticated using (public.duo_is_member(pair_id) and created_by=auth.uid()) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read tasks" on public.duo_tasks for select to authenticated using (public.duo_is_member(pair_id));
create policy "members manage tasks" on public.duo_tasks for all to authenticated using (public.duo_is_member(pair_id)) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read events" on public.duo_events for select to authenticated using (public.duo_is_member(pair_id));
create policy "members manage events" on public.duo_events for all to authenticated using (public.duo_is_member(pair_id)) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read shopping" on public.duo_shopping_items for select to authenticated using (public.duo_is_member(pair_id));
create policy "members manage shopping" on public.duo_shopping_items for all to authenticated using (public.duo_is_member(pair_id)) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read expenses" on public.duo_expenses for select to authenticated using (public.duo_is_member(pair_id));
create policy "members manage expenses" on public.duo_expenses for all to authenticated using (public.duo_is_member(pair_id)) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read moods" on public.duo_moods for select to authenticated using (public.duo_is_member(pair_id));
create policy "users manage own moods" on public.duo_moods for all to authenticated using (public.duo_is_member(pair_id) and user_id=auth.uid()) with check (public.duo_is_member(pair_id) and user_id=auth.uid());
create policy "members read wishes" on public.duo_wishes for select to authenticated using (public.duo_is_member(pair_id));
create policy "members manage wishes" on public.duo_wishes for all to authenticated using (public.duo_is_member(pair_id)) with check (public.duo_is_member(pair_id) and created_by=auth.uid());
create policy "members read answers" on public.duo_answers for select to authenticated using (public.duo_is_member(pair_id));
create policy "users manage own answers" on public.duo_answers for all to authenticated using (public.duo_is_member(pair_id) and user_id=auth.uid()) with check (public.duo_is_member(pair_id) and user_id=auth.uid());

-- Private media bucket. Paths must be <pair_uuid>/<user_uuid>/<filename>.
insert into storage.buckets(id,name,public,file_size_limit,allowed_mime_types)
values('duo-private','duo-private',false,20971520,array['image/jpeg','image/png','image/webp','image/heic'])
on conflict (id) do nothing;
create policy "pair members read private media" on storage.objects for select to authenticated
using (bucket_id='duo-private' and public.duo_is_member(((storage.foldername(name))[1])::uuid));
create policy "pair members upload own folder" on storage.objects for insert to authenticated
with check (bucket_id='duo-private'
 and public.duo_is_member(((storage.foldername(name))[1])::uuid)
 and (storage.foldername(name))[2]=auth.uid()::text);
create policy "owners delete own media" on storage.objects for delete to authenticated
using (bucket_id='duo-private'
 and public.duo_is_member(((storage.foldername(name))[1])::uuid)
 and (storage.foldername(name))[2]=auth.uid()::text);
