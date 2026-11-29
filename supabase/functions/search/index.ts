// POST /search: passages from the caller's documents that match a query by meaning (PLAN §6, M5).
//
// Body: { query, collection_id? }   (collection_id limits the search to that collection's documents, M7)
// Embeds the query (RETRIEVAL_QUERY) and calls match_chunks with the caller's JWT, so RLS applies.
//
// Responses: 200 { results: [{ chunk_id, document_id, title, page, content, similarity }] } (best first)
//            400 bad_request · 401 unauthorized · 503 search_failed (retryable)
import { createClient } from "npm:@supabase/supabase-js@2";
import { SEARCH_MATCH_COUNT, SEARCH_QUERY_MAX_CHARS, SEARCH_THRESHOLD } from "../_shared/config.ts";
import { embedTexts } from "../_shared/gemini.ts";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function json(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json(405, { error: "method_not_allowed" });

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) return json(401, { error: "unauthorized" });

  let query: unknown;
  let collectionId: unknown = null;
  try {
    const body = await req.json();
    query = body?.query;
    collectionId = body?.collection_id ?? null;
  } catch {
    query = null;
  }
  if (collectionId !== null && (typeof collectionId !== "string" || !UUID.test(collectionId))) {
    return json(400, { error: "bad_request", detail: "collection_id" });
  }
  if (typeof query !== "string") return json(400, { error: "bad_request", detail: "query" });
  const text = query.trim();
  if (text.length === 0 || text.length > SEARCH_QUERY_MAX_CHARS) {
    return json(400, { error: "bad_request", detail: "query length" });
  }

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  if (!supabaseUrl || !anonKey) {
    console.error("SUPABASE_URL / SUPABASE_ANON_KEY missing from the function environment");
    return json(500, { error: "misconfigured" });
  }
  const supabase = createClient(supabaseUrl, anonKey, {
    global: { headers: { Authorization: authHeader } },
  });

  const { data: userData, error: userError } = await supabase.auth.getUser();
  if (userError || !userData.user) return json(401, { error: "unauthorized" });

  let embedding: number[];
  try {
    [embedding] = await embedTexts([text], "RETRIEVAL_QUERY");
  } catch (e) {
    console.error("query embedding failed", e instanceof Error ? e.message : e);
    return json(503, { error: "search_failed", retryable: true });
  }

  const { data, error } = await supabase.rpc("match_chunks", {
    // pgvector reads its text form "[0.1,0.2,...]".
    query_embedding: JSON.stringify(embedding),
    match_count: SEARCH_MATCH_COUNT,
    match_threshold: SEARCH_THRESHOLD,
    filter_collection_id: collectionId,
  });
  if (error) {
    console.error("match_chunks failed", error.message);
    return json(503, { error: "search_failed", retryable: true });
  }

  const results = data ?? [];
  // Similarities only (no query text) so the threshold can be tuned from the logs.
  const scores = results.map((r: { similarity: number }) => r.similarity.toFixed(3)).join(" ");
  console.log("search", collectionId ? "collection" : "all", results.length, "results", scores);
  return json(200, { results });
});
