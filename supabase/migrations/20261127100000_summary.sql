-- M4: summary step. `documents.summary` (jsonb) already exists since M2:
--   { "text": "... [1] ...", "key_points": [{ "text": "...", "page": 12 }] }

-- Set to 'summary_failed' when the summary step gave up on a Ready document (the document stays Ready,
-- so search and chat still work). Cleared when a summary is written or requested again.
alter table public.documents
    add column summary_error text;

-- Number of stored chunks ("Passages indexed" on the Details tab). Kept up to date by `ingest`.
alter table public.documents
    add column chunk_count integer not null default 0 check (chunk_count >= 0);

update public.documents d
set chunk_count = (select count(*) from public.chunks c where c.document_id = d.id);

-- No new tables or functions, so no new grants (see 20261127000000_api_grants.sql).
