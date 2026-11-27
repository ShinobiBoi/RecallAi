-- Fix: every app request to documents/chunks returned 403.
-- This project's default privileges give new public tables to the Data API roles with only
-- TRUNCATE / REFERENCES / TRIGGER, so the signed-in role ("authenticated") could not select,
-- insert, update or delete, and PostgREST rejected the call before RLS was even checked.
--
-- Signed-in users get row access; the RLS policies (user_id = auth.uid()) still limit them to their
-- own rows. "anon" (not signed in) gets nothing. TRUNCATE ignores RLS, so it is taken away.
-- Every future table needs the same explicit grant in its own migration.

grant select, insert, update, delete on table public.documents to authenticated;
grant select, insert, update, delete on table public.chunks to authenticated;
grant select, insert, update, delete on table public.documents, public.chunks to service_role;

revoke truncate on table public.documents, public.chunks from anon, authenticated;
