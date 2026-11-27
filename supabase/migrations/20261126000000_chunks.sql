-- M3: pgvector chunks for each document, a resume point for ingest, and Realtime on documents.

create extension if not exists vector with schema extensions;

-- Pages already chunked + embedded by the ingest function; a retry resumes after this page.
alter table public.documents
    add column processed_pages integer not null default 0 check (processed_pages >= 0);

create table public.chunks (
    id          uuid primary key default gen_random_uuid(),
    document_id uuid not null references public.documents (id) on delete cascade,
    user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
    page        integer not null check (page >= 1),
    chunk_index integer not null check (chunk_index >= 0),
    content     text not null,
    token_count integer not null check (token_count >= 0),
    embedding   extensions.vector(768) not null,
    created_at  timestamptz not null default now(),
    -- A re-sent batch replaces its rows instead of duplicating them.
    constraint chunks_document_page_index_key unique (document_id, page, chunk_index)
);

-- Lookups by document use the unique key above (document_id is its first column).
create index chunks_user_idx on public.chunks (user_id);
create index chunks_embedding_hnsw_idx on public.chunks
    using hnsw (embedding extensions.vector_cosine_ops);

alter table public.chunks enable row level security;

create policy "chunks_select_own" on public.chunks
    for select to authenticated using (user_id = (select auth.uid()));
create policy "chunks_insert_own" on public.chunks
    for insert to authenticated with check (user_id = (select auth.uid()));
create policy "chunks_update_own" on public.chunks
    for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "chunks_delete_own" on public.chunks
    for delete to authenticated using (user_id = (select auth.uid()));

-- Live status/progress in the app. RLS limits each subscriber to their own rows.
alter publication supabase_realtime add table public.documents;
