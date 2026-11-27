-- M5: semantic search over the caller's own chunks (PLAN §6 "SEARCH").
--
-- security invoker: RLS on chunks and documents still applies, and the explicit user_id filter keeps the
-- planner on the caller's rows. The HNSW index finds the nearest [match_count] chunks by cosine distance;
-- rows below [match_threshold] similarity are dropped afterwards. ef_search is raised because rows the
-- index returns for other users are filtered out after the scan and would otherwise shrink the result.
create or replace function public.match_chunks(
    query_embedding extensions.vector(768),
    match_count     integer,
    match_threshold double precision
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
    -- Can't be a function-level SET (the project role may not pin an extension setting at create time),
    -- so it is set for this transaction when the search runs.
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
        order by c.embedding operator(extensions.<=>) query_embedding
        limit least(greatest(match_count, 1), 50)
    ) nearest
    join public.documents d on d.id = nearest.document_id
    where nearest.similarity >= match_threshold
    order by nearest.similarity desc;
end;
$$;

-- Only signed-in users may call it (functions are executable by PUBLIC by default).
revoke execute on function public.match_chunks(extensions.vector, integer, double precision) from public, anon;
grant execute on function public.match_chunks(extensions.vector, integer, double precision) to authenticated, service_role;
