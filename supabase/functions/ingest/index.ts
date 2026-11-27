// POST /ingest: chunk + embed + store one batch of a document's pages (PLAN §6, M3; summary hand-off M4).
//
// Body: { document_id, pages: [{ page, text }], first_page, last_page, total_pages }
// The app sends batches in page order; each call is idempotent, so a retried batch replaces its rows.
// Runs with the caller's JWT, so RLS applies: no service-role key is used.
//
// The last batch hands over to the summary step: status = summarizing (M4), then the app calls /summarize.
//
// Responses: 200 { status, progress, processed_pages }
//            400 bad_request (don't retry) · 401 unauthorized · 404 not_found (document gone)
//            409 not_processing (document isn't extracting/embedding: stop) · 503 retryable failure
import { createClient } from "npm:@supabase/supabase-js@2";
import { chunkPage } from "../_shared/chunker.ts";
import { MAX_PAGES_PER_CALL, MAX_TOTAL_PAGES } from "../_shared/config.ts";
import { embedTexts, GeminiError } from "../_shared/gemini.ts";

interface PageText {
  page: number;
  text: string;
}

interface IngestRequest {
  document_id: string;
  pages: PageText[];
  first_page: number;
  last_page: number;
  total_pages: number;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const INSERT_BATCH = 100;

function json(status: number, body: Record<string, unknown>): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

const isPageNumber = (n: unknown): n is number => Number.isInteger(n) && (n as number) >= 1;

/** Returns the parsed request, or a reason string when it is invalid. */
function parseRequest(body: unknown): IngestRequest | string {
  if (typeof body !== "object" || body === null) return "body must be an object";
  const b = body as Record<string, unknown>;
  if (typeof b.document_id !== "string" || !UUID.test(b.document_id)) return "document_id";
  if (!isPageNumber(b.first_page) || !isPageNumber(b.last_page) || !isPageNumber(b.total_pages)) {
    return "page numbers";
  }
  if (b.first_page > b.last_page || b.last_page > b.total_pages || b.total_pages > MAX_TOTAL_PAGES) {
    return "page range";
  }
  if (b.last_page - b.first_page + 1 > MAX_PAGES_PER_CALL) return "too many pages";
  if (!Array.isArray(b.pages)) return "pages";
  for (const p of b.pages) {
    if (typeof p !== "object" || p === null) return "pages";
    const { page, text } = p as Record<string, unknown>;
    if (!isPageNumber(page) || page < (b.first_page as number) || page > (b.last_page as number)) {
      return "page outside range";
    }
    if (typeof text !== "string") return "page text";
  }
  return b as unknown as IngestRequest;
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json(405, { error: "method_not_allowed" });

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) return json(401, { error: "unauthorized" });

  let parsed: IngestRequest | string;
  try {
    parsed = parseRequest(await req.json());
  } catch {
    parsed = "invalid json";
  }
  if (typeof parsed === "string") return json(400, { error: "bad_request", detail: parsed });
  const { document_id, pages, first_page, last_page, total_pages } = parsed;

  // Provided by the Edge runtime. The caller's JWT (not a service-role key) makes RLS apply.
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
  const userId = userData.user.id;

  // RLS: only the owner can see the row, so "not found" also covers someone else's document.
  const { data: doc, error: docError } = await supabase
    .from("documents")
    .select("id, status, processed_pages")
    .eq("id", document_id)
    .maybeSingle();
  if (docError) return json(503, { error: "db_failed" });
  if (!doc) return json(404, { error: "not_found" });

  // Already past embedding (a re-sent last batch): report where it is.
  if (doc.status === "ready" || doc.status === "summarizing") {
    return json(200, { status: doc.status, progress: 100, processed_pages: doc.processed_pages });
  }
  if (doc.status !== "extracting" && doc.status !== "embedding") {
    return json(409, { error: "not_processing", status: doc.status });
  }

  const progressBefore = Math.floor(((first_page - 1) * 100) / total_pages);
  if (doc.status !== "embedding") {
    const { error } = await supabase
      .from("documents")
      .update({ status: "embedding", progress: progressBefore, error: null })
      .eq("id", document_id);
    if (error) return json(503, { error: "db_failed" });
  }

  const chunks = pages
    .slice()
    .sort((a, b) => a.page - b.page)
    .flatMap((p) => chunkPage(p.page, p.text));

  let embeddings: number[][] = [];
  try {
    embeddings = chunks.length > 0
      ? await embedTexts(chunks.map((c) => c.content), "RETRIEVAL_DOCUMENT")
      : [];
  } catch (e) {
    console.error("embedding failed", document_id, e instanceof Error ? e.message : e);
    const retryable = e instanceof GeminiError ? e.retryable : true;
    // Non-retryable Gemini errors (bad key, bad model) still return 503: the worker gives up after its
    // last attempt and marks the document failed with embed_failed.
    return json(503, { error: "embed_failed", retryable });
  }

  // Replace this batch's rows: a re-chunked page may produce fewer chunks than before.
  const { error: deleteError } = await supabase
    .from("chunks")
    .delete()
    .eq("document_id", document_id)
    .gte("page", first_page)
    .lte("page", last_page);
  if (deleteError) return json(503, { error: "db_failed" });

  const rows = chunks.map((c, i) => ({
    document_id,
    user_id: userId,
    page: c.page,
    chunk_index: c.chunkIndex,
    content: c.content,
    token_count: c.tokenCount,
    embedding: JSON.stringify(embeddings[i]),
  }));
  for (let i = 0; i < rows.length; i += INSERT_BATCH) {
    const { error } = await supabase
      .from("chunks")
      .upsert(rows.slice(i, i + INSERT_BATCH), { onConflict: "document_id,page,chunk_index" });
    if (error) {
      console.error("chunk insert failed", document_id, error.message);
      return json(503, { error: "db_failed" });
    }
  }

  // "Passages indexed" on the Details tab.
  const { count, error: countError } = await supabase
    .from("chunks")
    .select("id", { count: "exact", head: true })
    .eq("document_id", document_id);
  if (countError) return json(503, { error: "db_failed" });

  const done = last_page >= total_pages;
  const update = done
    ? {
      status: "summarizing",
      progress: 100,
      processed_pages: last_page,
      chunk_count: count ?? 0,
      error: null,
      summary_error: null,
    }
    : {
      status: "embedding",
      progress: Math.floor((last_page * 100) / total_pages),
      processed_pages: last_page,
      chunk_count: count ?? 0,
    };
  const { error: updateError } = await supabase.from("documents").update(update).eq("id", document_id);
  if (updateError) return json(503, { error: "db_failed" });

  return json(200, {
    status: update.status,
    progress: update.progress,
    processed_pages: last_page,
    chunks: rows.length,
  });
});
