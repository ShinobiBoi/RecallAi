// POST /summarize: writes the AI summary of one document, the last pipeline step (PLAN §6, M4).
//
// Body: { document_id }
// The document must be `summarizing` (set by the last ingest batch, or by "Generate summary" in the app).
// Runs with the caller's JWT, so RLS applies: no service-role key is used.
//
// Responses: 200 { status: "ready", summary }
//            400 bad_request / no_chunks / summary_rejected (don't retry) · 401 unauthorized
//            404 not_found · 409 not_summarizing · 503 retryable failure
// On failure the document stays `summarizing`: the app's worker decides when to give up (then it marks the
// document ready with summary_error = summary_failed).
import { createClient } from "npm:@supabase/supabase-js@2";
import {
  SUMMARY_FALLBACK_MODEL,
  SUMMARY_INPUT_TOKENS,
  SUMMARY_MAX_OUTPUT_TOKENS,
  SUMMARY_MODEL,
} from "../_shared/config.ts";
import { GeminiError, generateJson } from "../_shared/gemini.ts";
import {
  buildSummaryPrompt,
  selectChunks,
  type SourceChunk,
  type Summary,
  SUMMARY_SCHEMA,
  validateSummary,
} from "../_shared/summary.ts";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const PAGE_SIZE = 1000; // Postgrest's default row cap
const ANSWER_ATTEMPTS = 2; // one more try when the model's JSON fails validation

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

  let documentId: unknown;
  try {
    documentId = (await req.json())?.document_id;
  } catch {
    documentId = null;
  }
  if (typeof documentId !== "string" || !UUID.test(documentId)) {
    return json(400, { error: "bad_request", detail: "document_id" });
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

  const { data: doc, error: docError } = await supabase
    .from("documents")
    .select("id, title, status, summary")
    .eq("id", documentId)
    .maybeSingle();
  if (docError) return json(503, { error: "db_failed" });
  if (!doc) return json(404, { error: "not_found" });
  if (doc.status === "ready" && doc.summary) return json(200, { status: "ready", summary: doc.summary });
  if (doc.status !== "summarizing") return json(409, { error: "not_summarizing", status: doc.status });

  const chunks: SourceChunk[] = [];
  for (let from = 0; ; from += PAGE_SIZE) {
    const { data, error } = await supabase
      .from("chunks")
      .select("page, chunk_index, content")
      .eq("document_id", documentId)
      .order("page")
      .order("chunk_index")
      .range(from, from + PAGE_SIZE - 1);
    if (error) return json(503, { error: "db_failed" });
    chunks.push(...(data as SourceChunk[]));
    if (data.length < PAGE_SIZE) break;
  }
  if (chunks.length === 0) return json(400, { error: "no_chunks" });

  const selected = selectChunks(chunks, SUMMARY_INPUT_TOKENS);
  const prompt = buildSummaryPrompt(doc.title, selected, selected.length < chunks.length);
  const allowedPages = new Set(selected.map((c) => c.page));

  let summary: Summary | null = null;
  try {
    for (let attempt = 1; attempt <= ANSWER_ATTEMPTS && !summary; attempt++) {
      const answer = await generateJson(
        [SUMMARY_MODEL, SUMMARY_FALLBACK_MODEL],
        prompt,
        SUMMARY_SCHEMA,
        SUMMARY_MAX_OUTPUT_TOKENS,
      );
      summary = validateSummary(answer, allowedPages);
      if (!summary) console.warn("summary failed validation", documentId, "attempt", attempt);
    }
  } catch (e) {
    console.error("summary generation failed", documentId, e instanceof Error ? e.message : e);
    const retryable = e instanceof GeminiError ? e.retryable : true;
    return retryable
      ? json(503, { error: "summary_failed", retryable: true })
      : json(400, { error: "summary_rejected" });
  }
  if (!summary) return json(503, { error: "summary_failed", retryable: true });

  // Only finish a document that is still summarizing (not deleted or restarted meanwhile).
  const { data: updated, error: updateError } = await supabase
    .from("documents")
    .update({ summary, summary_error: null, status: "ready", progress: 100, error: null })
    .eq("id", documentId)
    .eq("status", "summarizing")
    .select("id");
  if (updateError) return json(503, { error: "db_failed" });
  if (!updated || updated.length === 0) return json(409, { error: "not_summarizing" });

  console.log("summarized", documentId, `${selected.length}/${chunks.length} chunks`, summary.key_points.length, "points");
  return json(200, { status: "ready", summary });
});
