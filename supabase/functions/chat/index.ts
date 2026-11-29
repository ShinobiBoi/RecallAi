// POST /chat: Recall's chat reply from the caller's documents, streamed as SSE (PLAN §6 "CHAT", M6).
//
// Body: { question, document_id?, collection_id? }   (at most one; neither = the "Everything" thread)
// A collection (M7) limits retrieval to its documents and has its own thread.
// Runs with the caller's JWT, so RLS applies: no service-role key is used.
// Since 2026-11-28 it behaves like a chat assistant: questions, tasks on the passages (quiz, summary,
// explanation), small talk and clarifying questions. Facts still come only from the passages, cited [n].
//
// Before streaming: 400 bad_request · 401 unauthorized · 404 not_found (document or collection)
//                   409 not_ready (document) · 409 empty_collection (no ready document in it)
// Then 200 text/event-stream:
//   event: start     {session_id, user_message_id, sources}
//   event: token     {text}                                  (repeated)
//   event: done      {message_id, content, citations}
//   event: no_answer {message_id}
//   event: error     {retryable, message_id?}
// Both messages are saved even if the app disconnects mid-answer, so the next refresh shows the result.
import { createClient, type SupabaseClient } from "npm:@supabase/supabase-js@2";
import {
  buildAnswerPrompt,
  finalizeAnswer,
  type HistoryTurn,
  isNoAnswer,
  mayBeNoAnswer,
  type Source,
  spreadEvenly,
} from "../_shared/answer.ts";
import {
  ANSWER_MAX_OUTPUT_TOKENS,
  CHAT_HISTORY_MESSAGES,
  CHAT_LIBRARY_TITLES,
  CHAT_MATCH_COUNT,
  CHAT_MIN_SIMILARITY,
  CHAT_QUESTION_MAX_CHARS,
  CHAT_SPREAD_CHUNKS,
  SUMMARY_FALLBACK_MODEL,
  SUMMARY_MODEL,
} from "../_shared/config.ts";
import { embedTexts, GeminiError, streamText } from "../_shared/gemini.ts";

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const PAGE_SIZE = 1000; // Postgrest's default row cap

type Row = Omit<Source, "n"> & { similarity: number };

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

  let body: Record<string, unknown> | null = null;
  try {
    body = await req.json();
  } catch {
    body = null;
  }
  const question = typeof body?.question === "string" ? body.question.trim() : "";
  const documentId = body?.document_id ?? null;
  const collectionId = body?.collection_id ?? null;
  if (question.length === 0 || question.length > CHAT_QUESTION_MAX_CHARS) {
    return json(400, { error: "bad_request", detail: "question" });
  }
  if (documentId !== null && (typeof documentId !== "string" || !UUID.test(documentId))) {
    return json(400, { error: "bad_request", detail: "document_id" });
  }
  if (collectionId !== null && (typeof collectionId !== "string" || !UUID.test(collectionId))) {
    return json(400, { error: "bad_request", detail: "collection_id" });
  }
  if (documentId !== null && collectionId !== null) {
    return json(400, { error: "bad_request", detail: "document_id and collection_id" });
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

  let scopeTitle: string | null = null;
  if (documentId) {
    const { data: doc, error } = await supabase
      .from("documents")
      .select("status, title")
      .eq("id", documentId)
      .maybeSingle();
    if (error) return json(503, { error: "db_failed" });
    if (!doc) return json(404, { error: "not_found" });
    if (doc.status !== "ready" && doc.status !== "summarizing") return json(409, { error: "not_ready" });
    scopeTitle = doc.title as string;
  }

  let collectionName: string | null = null;
  let collectionTitles: string[] = [];
  if (collectionId) {
    // RLS hides other users' collections, so someone else's id looks missing.
    const { data: collection, error } = await supabase
      .from("collections")
      .select("name, collection_documents(documents(title, status))")
      .eq("id", collectionId)
      .maybeSingle();
    if (error) return json(503, { error: "db_failed" });
    if (!collection) return json(404, { error: "not_found" });
    collectionName = collection.name as string;
    const members = (collection.collection_documents ?? []) as unknown as {
      documents: { title: string; status: string } | null;
    }[];
    collectionTitles = members
      .map((m) => m.documents)
      .filter((d): d is { title: string; status: string } => d !== null && d.status === "ready")
      .map((d) => d.title)
      .slice(0, CHAT_LIBRARY_TITLES);
    if (collectionTitles.length === 0) return json(409, { error: "empty_collection" });
  }

  const sessionId = await findOrCreateSession(
    supabase,
    documentId as string | null,
    collectionId as string | null,
  );
  if (!sessionId) return json(503, { error: "db_failed" });

  const history = await loadHistory(supabase, sessionId);
  const libraryTitles = collectionId ? collectionTitles : await loadLibraryTitles(supabase);

  const { data: userMessage, error: insertError } = await supabase
    .from("chat_messages")
    .insert({ session_id: sessionId, role: "user", content: question })
    .select("id")
    .single();
  if (insertError || !userMessage) return json(503, { error: "db_failed" });
  await supabase.from("chat_sessions").update({ updated_at: new Date().toISOString() }).eq("id", sessionId);

  const encoder = new TextEncoder();
  const stream = new ReadableStream({
    async start(controller) {
      let open = true;
      const send = (event: string, data: Record<string, unknown>) => {
        if (!open) return;
        try {
          controller.enqueue(encoder.encode(`event: ${event}\ndata: ${JSON.stringify(data)}\n\n`));
        } catch {
          open = false; // the app went away; keep going so the answer is still saved
        }
      };
      const saveAssistant = async (fields: Record<string, unknown>) => {
        const { data, error } = await supabase
          .from("chat_messages")
          .insert({ session_id: sessionId, role: "assistant", ...fields })
          .select("id")
          .single();
        if (error) console.error("saving the answer failed", error.message);
        return data?.id as string | undefined;
      };

      let text = "";
      try {
        // The previous question helps follow-ups ("a quiz about that") find the right passages.
        const previousQuestion = [...history].reverse().find((t) => t.role === "user")?.content ?? null;
        const sources = await retrieve(
          supabase,
          question,
          previousQuestion,
          documentId as string | null,
          collectionId as string | null,
          scopeTitle,
        );
        send("start", { session_id: sessionId, user_message_id: userMessage.id, sources: sources.length });

        // The model is always asked: small talk and clarifying questions need no passages.
        const prompt = buildAnswerPrompt(question, sources, history, libraryTitles, scopeTitle, collectionName);
        let sent = 0; // characters of [text] already sent as tokens
        for await (const piece of streamText([SUMMARY_MODEL, SUMMARY_FALLBACK_MODEL], prompt, ANSWER_MAX_OUTPUT_TOKENS)) {
          text += piece;
          // Hold the first characters back until it's clear the answer isn't NO_ANSWER.
          if (sent === 0 && mayBeNoAnswer(text)) continue;
          send("token", { text: text.slice(sent) });
          sent = text.length;
        }

        if (isNoAnswer(text) || text.trim().length === 0) {
          const id = await saveAssistant({ status: "no_answer" });
          send("no_answer", { message_id: id });
          console.log("no answer", sources.length, "sources");
          return;
        }
        const { content, citations } = finalizeAnswer(text, sources);
        const id = await saveAssistant({ content, citations, status: "answered" });
        send("done", { message_id: id, content, citations });
        console.log("answered", sources.length, "sources", citations.length, "cited");
      } catch (e) {
        console.error("answer failed", e instanceof Error ? e.message : e);
        const retryable = e instanceof GeminiError ? e.retryable : true;
        const id = await saveAssistant({ content: text, status: "failed" });
        send("error", { retryable, message_id: id });
      } finally {
        if (open) {
          try {
            controller.close();
          } catch {
            // already closed by the client
          }
        }
      }
    },
  });

  return new Response(stream, {
    status: 200,
    headers: {
      "Content-Type": "text/event-stream; charset=utf-8",
      "Cache-Control": "no-cache",
      "Connection": "keep-alive",
      "X-Accel-Buffering": "no",
    },
  });
});

/** The thread for this scope; created on first use. A parallel first ask may race: then re-read. */
async function findOrCreateSession(
  supabase: SupabaseClient,
  documentId: string | null,
  collectionId: string | null,
): Promise<string | null> {
  const find = async () => {
    let query = supabase.from("chat_sessions").select("id");
    query = documentId ? query.eq("document_id", documentId) : query.is("document_id", null);
    query = collectionId ? query.eq("collection_id", collectionId) : query.is("collection_id", null);
    const { data } = await query.maybeSingle();
    return (data?.id as string | undefined) ?? null;
  };
  const existing = await find();
  if (existing) return existing;
  const { data, error } = await supabase
    .from("chat_sessions")
    .insert({ document_id: documentId, collection_id: collectionId })
    .select("id")
    .single();
  if (!error && data) return data.id as string;
  return await find();
}

/** The last few answered turns, oldest first, so follow-up messages make sense. */
async function loadHistory(supabase: SupabaseClient, sessionId: string): Promise<HistoryTurn[]> {
  const { data } = await supabase
    .from("chat_messages")
    .select("role, content, status")
    .eq("session_id", sessionId)
    .eq("status", "answered")
    .order("created_at", { ascending: false })
    .limit(CHAT_HISTORY_MESSAGES);
  return ((data ?? []) as HistoryTurn[]).filter((m) => m.content).reverse();
}

/** Newest ready documents' titles, so the model can ask "which document?" for a vague request. */
async function loadLibraryTitles(supabase: SupabaseClient): Promise<string[]> {
  const { data } = await supabase
    .from("documents")
    .select("title")
    .eq("status", "ready")
    .order("created_at", { ascending: false })
    .limit(CHAT_LIBRARY_TITLES);
  return ((data ?? []) as { title: string }[]).map((d) => d.title);
}

/**
 * Passages for the message: the best matches of the message and of the previous question (one batched embed
 * call), above a low floor; in a document chat, plus passages spread over the whole document.
 */
async function retrieve(
  supabase: SupabaseClient,
  question: string,
  previousQuestion: string | null,
  documentId: string | null,
  collectionId: string | null,
  scopeTitle: string | null,
): Promise<Source[]> {
  const queries = previousQuestion ? [question, previousQuestion] : [question];
  const embeddings = await embedTexts(queries, "RETRIEVAL_QUERY");

  const best = new Map<string, Row>();
  for (const embedding of embeddings) {
    const { data, error } = await supabase.rpc("match_chunks", {
      query_embedding: JSON.stringify(embedding),
      match_count: CHAT_MATCH_COUNT,
      match_threshold: CHAT_MIN_SIMILARITY,
      filter_document_id: documentId,
      filter_collection_id: collectionId,
    });
    if (error) throw new Error(`match_chunks: ${error.message}`);
    for (const row of (data ?? []) as Row[]) {
      const seen = best.get(row.chunk_id);
      if (!seen || row.similarity > seen.similarity) best.set(row.chunk_id, row);
    }
  }
  const matched = [...best.values()].sort((a, b) => b.similarity - a.similarity).slice(0, CHAT_MATCH_COUNT);

  let spread: Row[] = [];
  if (documentId && scopeTitle) {
    const all = await loadDocumentChunks(supabase, documentId);
    const taken = new Set(matched.map((r) => r.chunk_id));
    spread = spreadEvenly(all.filter((c) => !taken.has(c.chunk_id)), CHAT_SPREAD_CHUNKS)
      .map((c) => ({ ...c, document_id: documentId, title: scopeTitle, similarity: 0 }));
  }

  // Scores only (never the message), to tune the floor from the logs.
  console.log(
    "chat retrieval",
    matched.length,
    "matched",
    matched.map((r) => r.similarity.toFixed(3)).join(" "),
    "+",
    spread.length,
    "spread",
  );
  // Matched first (best evidence gets the low numbers), then the spread passages in page order.
  return [...matched, ...spread].map((r, i) => ({ ...r, n: i + 1 }));
}

async function loadDocumentChunks(
  supabase: SupabaseClient,
  documentId: string,
): Promise<{ chunk_id: string; page: number; content: string }[]> {
  const rows: { chunk_id: string; page: number; content: string }[] = [];
  for (let from = 0; ; from += PAGE_SIZE) {
    const { data, error } = await supabase
      .from("chunks")
      .select("id, page, content")
      .eq("document_id", documentId)
      .order("page")
      .order("chunk_index")
      .range(from, from + PAGE_SIZE - 1);
    if (error) throw new Error(`chunks: ${error.message}`);
    const page = (data ?? []) as { id: string; page: number; content: string }[];
    rows.push(...page.map((c) => ({ chunk_id: c.id, page: c.page, content: c.content })));
    if (page.length < PAGE_SIZE) break;
  }
  return rows;
}
