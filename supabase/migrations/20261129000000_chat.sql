-- M6: chat threads and messages (PLAN §5), and match_chunks limited to one document.

-- One thread per scope (decision 1 in docs/milestones/M6-chat-viewer.md): document_id null = "Everything".
create table public.chat_sessions (
    id          uuid primary key default gen_random_uuid(),
    user_id     uuid not null default auth.uid() references auth.users (id) on delete cascade,
    document_id uuid references public.documents (id) on delete cascade,
    created_at  timestamptz not null default now(),
    updated_at  timestamptz not null default now()
);

-- Postgres treats nulls as distinct, so the Everything thread is keyed by a fixed placeholder id.
create unique index chat_sessions_scope_key on public.chat_sessions
    (user_id, coalesce(document_id, '00000000-0000-0000-0000-000000000000'::uuid));
create index chat_sessions_document_idx on public.chat_sessions (document_id);

create table public.chat_messages (
    id         uuid primary key default gen_random_uuid(),
    session_id uuid not null references public.chat_sessions (id) on delete cascade,
    user_id    uuid not null default auth.uid() references auth.users (id) on delete cascade,
    role       text not null check (role in ('user', 'assistant')),
    content    text not null default '',
    -- [{n, document_id, title, page, chunk_id, snippet}], built by the chat function from retrieved chunks.
    citations  jsonb not null default '[]'::jsonb,
    status     text not null default 'answered' check (status in ('answered', 'no_answer', 'failed')),
    created_at timestamptz not null default now()
);

create index chat_messages_session_created_idx on public.chat_messages (session_id, created_at);
create index chat_messages_user_idx on public.chat_messages (user_id);

alter table public.chat_sessions enable row level security;
alter table public.chat_messages enable row level security;

create policy "chat_sessions_select_own" on public.chat_sessions
    for select to authenticated using (user_id = (select auth.uid()));
create policy "chat_sessions_insert_own" on public.chat_sessions
    for insert to authenticated with check (user_id = (select auth.uid()));
create policy "chat_sessions_update_own" on public.chat_sessions
    for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "chat_sessions_delete_own" on public.chat_sessions
    for delete to authenticated using (user_id = (select auth.uid()));

create policy "chat_messages_select_own" on public.chat_messages
    for select to authenticated using (user_id = (select auth.uid()));
create policy "chat_messages_insert_own" on public.chat_messages
    for insert to authenticated with check (user_id = (select auth.uid()));
create policy "chat_messages_update_own" on public.chat_messages
    for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "chat_messages_delete_own" on public.chat_messages
    for delete to authenticated using (user_id = (select auth.uid()));

-- Same lesson as 20261127000000_api_grants.sql: new tables need explicit grants for the Data API roles.
grant select, insert, update, delete on table public.chat_sessions, public.chat_messages to authenticated;
grant select, insert, update, delete on table public.chat_sessions, public.chat_messages to service_role;
revoke truncate on table public.chat_sessions, public.chat_messages from anon, authenticated;

-- match_chunks v2: optional filter_document_id ("This document" scope). The 3-argument version is dropped
-- so calls with named arguments can't be ambiguous between two overloads.
drop function public.match_chunks(extensions.vector, integer, double precision);

create function public.match_chunks(
    query_embedding    extensions.vector(768),
    match_count        integer,
    match_threshold    double precision,
    filter_document_id uuid default null
)
returns table (
    chunk_id    uuid,
    document_id uuid,
    title       text,
    page        integer,
    content     text,
    similarity  double precision
)
language plpgsql
volatile -- it changes a setting (set_config), so it isn't "stable"
security invoker
set search_path = ''
as $$
begin
    -- Not a function-level SET: the project role may not pin an extension setting at create time.
    perform set_config('hnsw.ef_search', '100', true);

    return query
    select nearest.chunk_id, nearest.document_id, d.title, nearest.page, nearest.content, nearest.similarity
    from (
        select
            c.id          as chunk_id,
            c.document_id as document_id,
            c.page        as page,
            c.content     as content,
            1 - (c.embedding operator(extensions.<=>) query_embedding) as similarity
        from public.chunks c
        where c.user_id = (select auth.uid())
          and (filter_document_id is null or c.document_id = filter_document_id)
        order by c.embedding operator(extensions.<=>) query_embedding
        limit least(greatest(match_count, 1), 50)
    ) nearest
    join public.documents d on d.id = nearest.document_id
    where nearest.similarity >= match_threshold
    order by nearest.similarity desc;
end;
$$;

revoke execute on function public.match_chunks(extensions.vector, integer, double precision, uuid) from public, anon;
grant execute on function public.match_chunks(extensions.vector, integer, double precision, uuid) to authenticated, service_role;
