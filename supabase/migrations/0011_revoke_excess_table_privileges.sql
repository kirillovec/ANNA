-- 0011: remove non-application table privileges from client roles.
-- RLS does not protect against TRUNCATE; clients must never receive it.
revoke truncate, references, trigger, maintain
  on all tables in schema public from anon, authenticated;

-- Keep future tables created by the migration owner safe by default.
alter default privileges for role postgres in schema public
  revoke truncate, references, trigger, maintain on tables
  from anon, authenticated;

-- This function is invoked only by table triggers, never through RPC.
revoke execute on function public.duo_prevent_creator_change()
  from public, anon, authenticated;
