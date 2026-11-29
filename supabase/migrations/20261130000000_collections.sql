-- M7: collections (named lists of a user's documents) and Ask/Search scoped to one collection.
-- Plan: docs/milestones/M7-collections.md.

create table public.collections (
    id         uuid primary key default gen_random_uuid(),
    user_id    uuid not null default auth.uid() references auth.users (id) on delete cascade,
    name       text not null check (char_length(btrim(name)) between 1 and 40),
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

-- One name per user, ignoring case and outer spaces (the app maps a 23505 to "name already used").
create unique index collections_user_name_key on public.collections (user_id, lower(btrim(name)));

create trigger collections_set_updated_at
    before update on public.collections
    for each row execute function public.set_updated_at();

-- Many-to-many: a document can be in several collections. Deleting either side removes the link only.
create table public.collection_documents (
    collection_id uuid not null references public.collections (id) on delete cascade,
    document_id   uuid not null references public.documents (id) on delete cascade,
    user_id       uuid not null default auth.uid() references auth.users (id) on delete cascade,
    added_at      timestamptz not null default now(),
    primary key (collection_id, document_id)
);

create index collection_documents_document_idx on public.collection_documents (document_id);
create index collection_documents_user_idx on public.collection_documents (user_id);

alter table public.collections enable row level security;
alter table public.collection_documents enable row level security;

create policy "collections_select_own" on public.collections
    for select to authenticated using (user_id = (select auth.uid()));
create policy "collections_insert_own" on public.collections
    for insert to authenticated with check (user_id = (select auth.uid()));
create policy "collections_update_own" on public.collections
    for update to authenticated using (user_id = (select auth.uid())) with check (user_id = (select auth.uid()));
create policy "collections_delete_own" on public.collections
    for delete to authenticated using (user_id = (select auth.uid()));

-- Foreign-key checks ignore RLS, so a link must also prove the caller owns both the collection and the document.
create policy "collection_documents_select_own" on public.collection_documents
    for select to authenticated using (user_id = (select auth.uid()));
create policy "collection_documents_insert_own" on public.collection_documents
    for insert to authenticated with check (
        user_id = (select auth.uid())
        and exists (select 1 from public.collections c
                    where c.id = collection_id and c.user_id = (select auth.uid()))
        and exists (select 1 from public.documents d
                    where d.id = document_id and d.user_id = (select auth.uid()))
    );
create policy "collection_documents_update_own" on public.collection_documents
    for update to authenticated using (user_id = (select auth.uid())) with check (
        user_id = (select auth.uid())
        and exists (select 1 from public.collections c
                    where c.id = collection_id and c.user_id = (select auth.uid()))
        and exists (select 1 from public.documents d
                    where d.id = document_id and d.user_id = (select auth.uid()))
    );
create policy "collection_documents_delete_own" on public.collection_documents
    for delete to authenticated using (user_id = (select auth.uid()));

-- Adding or removing a document counts as an update of the collection ("updated today").
create function public.touch_collection()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
    update public.collections
    set updated_at = now()
    where id = coalesce(new.collection_id, old.collection_id);
    return null;
end;
$$;

create trigger collection_documents_touch
    after insert or delete on public.collection_documents
    for each row execute function public.touch_collection();

revoke execute on function public.touch_collection() from public, anon, authenticated;

-- Same lesson as 20261127000000_api_grants.sql: new tables need explicit grants for the Data API roles.
grant select, insert, update, delete on table public.collections, public.collection_documents to authenticated;
grant select, insert, update, delete on table public.collections, public.collection_documents to service_role;
revoke truncate on table public.collections, public.collection_documents from anon, authenticated;

-- One Ask thread per collection, next to "Everything" and one per document.
alter table public.chat_sessions
    add column collection_id uuid references public.collections (id) on delete cascade,
    add constraint chat_sessions_one_scope check (document_id is null or collection_id is null);

drop index public.chat_sessions_scope_key;
create unique index chat_sessions_scope_key on public.chat_sessions (
    user_id,
    coalesce(document_id, '00000000-0000-0000-0000-000000000000'::uuid),
    coalesce(collection_id, '00000000-0000-0000-0000-000000000000'::uuid)
);
create index chat_sessions_collection_idx on public.chat_sessions (collection_id);

-- match_chunks v3: optional filter_collection_id. The 4-argument version is dropped so named calls can't be
-- ambiguous between two overloads (as in M6).
drop function public.match_chunks(extensions.vector, integer, double precision, uuid);

create function public.match_chunks(
    query_embedding      extensions.vector(768),
    match_count          integer,
    match_threshold      double precision,
    filter_document_id   uuid default null,
    filter_collection_id uuid default null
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
volatile -- it changes settings (set_config), so it isn't "stable"
security invoker
set search_path = ''
as $$
begin
    -- Not function-level SETs: the project role may not pin an extension setting at create time.
    perform set_config('hnsw.ef_search', '100', true);
    -- With a filter, a plain HNSW scan filters after picking ef_search neighbours and can return too few rows
    -- for a small collection or document. pgvector 0.8 keeps scanning until enough rows pass the filter.
    perform set_config('hnsw.iterative_scan', 'relaxed_order', true);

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
          and (filter_collection_id is null or c.document_id in (
                select cd.document_id from public.collection_documents cd
                where cd.collection_id = filter_collection_id))
        order by c.embedding operator(extensions.<=>) query_embedding
        limit least(greatest(match_count, 1), 50)
    ) nearest
    join public.documents d on d.id = nearest.document_id
    where nearest.similarity >= match_threshold
    -- relaxed_order can return rows slightly out of order; this restores it.
    order by nearest.similarity desc;
end;
$$;

revoke execute on function public.match_chunks(extensions.vector, integer, double precision, uuid, uuid) from public, anon;
grant execute on function public.match_chunks(extensions.vector, integer, double precision, uuid, uuid) to authenticated, service_role;
