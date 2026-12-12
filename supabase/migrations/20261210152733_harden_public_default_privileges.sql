ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public
  REVOKE TRUNCATE, REFERENCES, TRIGGER, MAINTAIN ON TABLES FROM anon, authenticated;

REVOKE EXECUTE ON FUNCTION public.duo_prevent_creator_change() FROM PUBLIC, anon, authenticated;
