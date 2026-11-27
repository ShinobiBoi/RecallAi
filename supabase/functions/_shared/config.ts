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
