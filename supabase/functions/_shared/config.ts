// The one place for model ids and pipeline limits (PLAN §2). Change models here, not in the app.

/** Text-only, stable Gemini embedding model. Supports taskType; 768-d output must be normalized by us. */
export const EMBEDDING_MODEL = "gemini-embedding-001";
export const EMBEDDING_DIMS = 768;

/** Max inputs per batchEmbedContents request. */
export const EMBED_BATCH = 100;

/** Chunk size and overlap, in estimated tokens (≈ 4 characters per token). */
export const CHUNK_TOKENS = 800;
export const OVERLAP_TOKENS = 100;
export const CHARS_PER_TOKEN = 4;

/** Upper bound on pages per ingest call (the app sends 20). */
export const MAX_PAGES_PER_CALL = 50;
/** Matches the app's PdfLimits.MAX_PAGES. */
export const MAX_TOTAL_PAGES = 300;

/** Summary step (M4). Stable Flash model with structured output; id checked against the Gemini docs 2026-11-27. */
export const SUMMARY_MODEL = "gemini-3.8-flash";
/**
 * Tried when SUMMARY_MODEL answers 429 (quota) or 503 (overloaded). It has its own free-tier quota.
 * Stable per the Gemini docs on 2026-11-27.
 */
export const SUMMARY_FALLBACK_MODEL = "gemini-3.6-flash";
/** Max estimated input tokens sent to the summary prompt; longer documents are sampled evenly. */
export const SUMMARY_INPUT_TOKENS = 120_000;
export const KEY_POINTS_MIN = 3;
export const KEY_POINTS_MAX = 6;
/** Room for the JSON answer plus the model's thinking tokens (they count toward this cap). */
export const SUMMARY_MAX_OUTPUT_TOKENS = 8192;

/** Search (M5): passages returned at most, and the minimum cosine similarity (PLAN §8, tuned in the M5 demo). */
export const SEARCH_MATCH_COUNT = 20;
export const SEARCH_THRESHOLD = 0.55;
/** Longest query accepted, in characters. */
export const SEARCH_QUERY_MAX_CHARS = 500;

/**
 * Chat (M6): passages given to the model, and caps. Since 2026-11-28 the similarity is only a floor that drops
 * junk: the model decides what is relevant (it can also do tasks, small talk and clarifying questions).
 */
export const CHAT_MATCH_COUNT = 8;
export const CHAT_MIN_SIMILARITY = 0.45;
/** Extra passages spread evenly over the document in a document chat, for broad tasks (quiz, summary). */
export const CHAT_SPREAD_CHUNKS = 8;
export const CHAT_QUESTION_MAX_CHARS = 1000;
/** Past messages (user + assistant) given to the model for follow-up questions. */
export const CHAT_HISTORY_MESSAGES = 6;
/** Includes thinking tokens; a 5-question quiz with answers needs room. */
export const ANSWER_MAX_OUTPUT_TOKENS = 8192;
/** Document titles listed in the prompt, so a vague request can be answered with "which document?". */
export const CHAT_LIBRARY_TITLES = 20;
