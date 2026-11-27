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

/** HTTP status Gemini answered with, when the error came from a response. */
export class GeminiHttpError extends GeminiError {
  constructor(message: string, retryable: boolean, readonly status: number) {
    super(message, retryable);
  }
}

/** 429 (quota / rate limit) and 503 (model overloaded): another model may still answer. */
const isBusy = (e: unknown) => e instanceof GeminiHttpError && (e.status === 429 || e.status === 503);

/**
 * `generateContent` with structured output (JSON matching [schema]), trying [models] in order. A model that
 * is busy (429/503) is not retried here: retrying burns more of the same quota, so the next model is tried
 * and, when all are busy, the error goes back to the caller, whose worker backs off before trying again.
 * Network errors and other 5xx are retried a few times with backoff. Thought parts are skipped.
 */
export async function generateJson(
  models: string[],
  prompt: string,
  schema: Record<string, unknown>,
  maxOutputTokens: number,
): Promise<unknown> {
  let lastError: unknown = new GeminiError("no model given", false);
  for (const model of models) {
    try {
      return await generateJsonWith(model, prompt, schema, maxOutputTokens);
    } catch (e) {
      lastError = e;
      if (!isBusy(e)) throw e;
      console.warn(`gemini ${model} busy (${(e as GeminiHttpError).status}), trying the next model`);
    }
  }
  throw lastError;
}

async function generateJsonWith(
  model: string,
  prompt: string,
  schema: Record<string, unknown>,
  maxOutputTokens: number,
): Promise<unknown> {
  const body = JSON.stringify({
    contents: [{ role: "user", parts: [{ text: prompt }] }],
    generationConfig: {
      responseMimeType: "application/json",
      responseJsonSchema: schema,
      maxOutputTokens,
    },
  });

  for (let attempt = 1; ; attempt++) {
    let response: Response;
    try {
      response = await fetch(`${BASE_URL}/${model}:generateContent`, {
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
      const candidate = json.candidates?.[0];
      if (!candidate) {
        const reason = json.promptFeedback?.blockReason ?? "no candidates";
        throw new GeminiError(`blocked: ${reason}`, false);
      }
      const parts: { text?: string; thought?: boolean }[] = candidate.content?.parts ?? [];
      const text = parts.filter((p) => !p.thought && typeof p.text === "string").map((p) => p.text).join("");
      if (candidate.finishReason && candidate.finishReason !== "STOP") {
        // MAX_TOKENS may succeed on a second try (thinking length varies); safety blocks won't.
        throw new GeminiError(`finish ${candidate.finishReason}`, candidate.finishReason === "MAX_TOKENS");
      }
      try {
        return JSON.parse(text);
      } catch {
        throw new GeminiError("answer is not valid JSON", true);
      }
    }

    const status = response.status;
    // Long enough to see which quota ran out (per minute or per day).
    const detail = (await response.text()).replace(/\s+/g, " ").slice(0, 1200);
    const retryable = status === 429 || status >= 500;
    if (status === 429 || status === 503 || !retryable || attempt >= MAX_ATTEMPTS) {
      throw new GeminiHttpError(`gemini ${model} ${status}: ${detail}`, retryable, status);
    }
    await sleep(1000 * 2 ** (attempt - 1));
  }
}

/**
 * Streams the answer text of `streamGenerateContent` (SSE), trying [models] in order. The fallback only
 * happens when a model refuses the request (429/503 status), which is always before the first token;
 * an error after text started streaming is thrown to the caller. Thought parts are skipped.
 */
export async function* streamText(
  models: string[],
  prompt: string,
  maxOutputTokens: number,
): AsyncGenerator<string> {
  const body = JSON.stringify({
    contents: [{ role: "user", parts: [{ text: prompt }] }],
    generationConfig: { maxOutputTokens },
  });

  let response: Response | null = null;
  let lastError: unknown = new GeminiError("no model given", false);
  for (const model of models) {
    try {
      response = await fetch(`${BASE_URL}/${model}:streamGenerateContent?alt=sse`, {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey() },
        body,
      });
    } catch (e) {
      throw new GeminiError(`network: ${e}`, true);
    }
    if (response.ok && response.body) break;

    const status = response.status;
    const detail = (await response.text()).replace(/\s+/g, " ").slice(0, 1200);
    lastError = new GeminiHttpError(`gemini ${model} ${status}: ${detail}`, status === 429 || status >= 500, status);
    response = null;
    if (!isBusy(lastError)) throw lastError;
    console.warn(`gemini ${model} busy (${status}), trying the next model`);
  }
  if (!response?.body) throw lastError;

  const reader = response.body.pipeThrough(new TextDecoderStream()).getReader();
  let buffer = "";
  let finishReason: string | undefined;
  while (true) {
    const { value, done } = await reader.read();
    if (done) break;
    buffer += value;
    let newline: number;
    while ((newline = buffer.indexOf("\n")) >= 0) {
      const line = buffer.slice(0, newline).replace(/\r$/, "");
      buffer = buffer.slice(newline + 1);
      if (!line.startsWith("data:")) continue;
      const payload = line.slice(5).trim();
      if (!payload) continue;
      const json = JSON.parse(payload);
      const candidate = json.candidates?.[0];
      if (!candidate) {
        const reason = json.promptFeedback?.blockReason;
        if (reason) throw new GeminiError(`blocked: ${reason}`, false);
        continue;
      }
      const parts: { text?: string; thought?: boolean }[] = candidate.content?.parts ?? [];
      const text = parts.filter((p) => !p.thought && typeof p.text === "string").map((p) => p.text).join("");
      if (text) yield text;
      if (candidate.finishReason) finishReason = candidate.finishReason;
    }
  }
  if (finishReason && finishReason !== "STOP") {
    throw new GeminiError(`finish ${finishReason}`, finishReason === "MAX_TOKENS");
  }
}
