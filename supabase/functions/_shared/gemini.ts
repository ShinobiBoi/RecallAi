// Gemini embeddings over REST. The key comes from the GEMINI_API_KEY function secret only.
import { EMBED_BATCH, EMBEDDING_DIMS, EMBEDDING_MODEL } from "./config.ts";

export type TaskType = "RETRIEVAL_DOCUMENT" | "RETRIEVAL_QUERY";

/** retryable = the caller (the app's worker) may try again later. */
export class GeminiError extends Error {
  constructor(message: string, readonly retryable: boolean) {
    super(message);
  }
}

const MAX_ATTEMPTS = 3;
const BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models";

function apiKey(): string {
  const key = Deno.env.get("GEMINI_API_KEY");
  if (!key) throw new GeminiError("GEMINI_API_KEY is not set", false);
  return key;
}

/** Non-3072 outputs of gemini-embedding-001 are not unit length; cosine search wants them normalized. */
export function normalize(values: number[]): number[] {
  const norm = Math.sqrt(values.reduce((sum, v) => sum + v * v, 0));
  return norm > 0 ? values.map((v) => v / norm) : values;
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

async function embedBatch(texts: string[], taskType: TaskType): Promise<number[][]> {
  const body = JSON.stringify({
    requests: texts.map((text) => ({
      model: `models/${EMBEDDING_MODEL}`,
      content: { parts: [{ text }] },
      taskType,
      outputDimensionality: EMBEDDING_DIMS,
    })),
  });

  for (let attempt = 1; ; attempt++) {
    let response: Response;
    try {
      response = await fetch(`${BASE_URL}/${EMBEDDING_MODEL}:batchEmbedContents`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey() },
        body,
      });
    } catch (e) {
      if (attempt >= MAX_ATTEMPTS) throw new GeminiError(`network: ${e}`, true);
      await sleep(1000 * 2 ** (attempt - 1));
      continue;
    }

    if (response.ok) {
      const json = await response.json();
      const embeddings: { values?: number[] }[] = json.embeddings ?? [];
      if (embeddings.length !== texts.length) {
        throw new GeminiError(`expected ${texts.length} embeddings, got ${embeddings.length}`, true);
      }
      return embeddings.map((e) => {
        const values = e.values ?? [];
        if (values.length !== EMBEDDING_DIMS) {
          throw new GeminiError(`expected ${EMBEDDING_DIMS} dims, got ${values.length}`, false);
        }
        return normalize(values);
      });
    }

    const retryable = response.status === 429 || response.status >= 500;
    const detail = (await response.text()).slice(0, 300);
    if (!retryable || attempt >= MAX_ATTEMPTS) {
      throw new GeminiError(`gemini ${response.status}: ${detail}`, retryable);
    }
    const retryAfter = Number(response.headers.get("retry-after"));
    await sleep(retryAfter > 0 ? retryAfter * 1000 : 1000 * 2 ** (attempt - 1));
  }
}

/** Embeds [texts] in order, EMBED_BATCH at a time. Each vector has EMBEDDING_DIMS values. */
export async function embedTexts(texts: string[], taskType: TaskType): Promise<number[][]> {
  const out: number[][] = [];
  for (let i = 0; i < texts.length; i += EMBED_BATCH) {
    out.push(...(await embedBatch(texts.slice(i, i + EMBED_BATCH), taskType)));
  }
  return out;
}
