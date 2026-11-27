// Summary prompt, input selection and output validation (M4). Pure: no I/O, so it can be unit tested.
import { estimateTokens } from "./chunker.ts";
import { KEY_POINTS_MAX, KEY_POINTS_MIN } from "./config.ts";

export interface SourceChunk {
  page: number;
  chunk_index: number;
  content: string;
}

export interface KeyPoint {
  text: string;
  page: number;
}

/** Stored in `documents.summary`. [text] holds `[n]` markers that point at key_points[n - 1]. */
export interface Summary {
  text: string;
  key_points: KeyPoint[];
}

const byPosition = (a: SourceChunk, b: SourceChunk) => a.page - b.page || a.chunk_index - b.chunk_index;

/**
 * All chunks in page order when they fit in [budgetTokens]; otherwise an evenly spaced sample across the
 * whole document (so the end of a long PDF isn't dropped), still in page order and within the budget.
 */
export function selectChunks(chunks: SourceChunk[], budgetTokens: number): SourceChunk[] {
  const sorted = chunks.slice().sort(byPosition);
  const total = sorted.reduce((sum, c) => sum + estimateTokens(c.content), 0);
  if (total <= budgetTokens) return sorted;

  const average = total / sorted.length;
  const keep = Math.max(1, Math.floor(budgetTokens / average));
  const picked: SourceChunk[] = [];
  let used = 0;
  for (let i = 0; i < keep; i++) {
    const chunk = sorted[Math.floor((i * sorted.length) / keep)];
    const tokens = estimateTokens(chunk.content);
    if (used + tokens > budgetTokens && picked.length > 0) continue;
    picked.push(chunk);
    used += tokens;
  }
  return picked;
}

/** The JSON shape Gemini must answer with (structured output). */
export const SUMMARY_SCHEMA = {
  type: "object",
  properties: {
    summary: { type: "string", description: "3 to 5 sentences with [n] markers" },
    key_points: {
      type: "array",
      minItems: 1,
      maxItems: KEY_POINTS_MAX,
      items: {
        type: "object",
        properties: {
          text: { type: "string" },
          page: { type: "integer", description: "the page number that supports this point" },
        },
        required: ["text", "page"],
      },
    },
  },
  required: ["summary", "key_points"],
};

export function buildSummaryPrompt(title: string, chunks: SourceChunk[], sampled: boolean): string {
  const sources = chunks.map((c) => `[page ${c.page}]\n${c.content}`).join("\n\n");
  return [
    `You summarize one PDF document called "${title}" for its owner.`,
    "Use ONLY the document text below. Do not add outside facts.",
    sampled ? "The text is an evenly spaced sample of a long document." : "",
    "",
    "Answer with JSON:",
    "- summary: 3 to 5 plain sentences on what the document is about and its main conclusions.",
    `- key_points: ${KEY_POINTS_MIN} to ${KEY_POINTS_MAX} short, self-contained points (one sentence each, ` +
    "in document order). Each has the single page number, taken from the [page N] labels, where the text " +
    "supports it.",
    "- In summary, put a marker like [1] right after the sentence that key point 1 supports, [2] for key " +
    "point 2, and so on. One number per marker. Not every key point needs a marker.",
    "- Write in the same language as the document.",
    "",
    "Document text:",
    sources,
  ].filter((line, i, all) => line !== "" || all[i - 1] !== "").join("\n");
}

/**
 * Checks the model's answer: drops key points without text or with a page that wasn't in the input,
 * renumbers the rest and rewrites `[n]` markers to match (markers for dropped points are removed).
 * Returns null when no summary text or no key point is left.
 */
export function validateSummary(raw: unknown, allowedPages: Set<number>): Summary | null {
  if (typeof raw !== "object" || raw === null) return null;
  const { summary, key_points } = raw as Record<string, unknown>;
  if (typeof summary !== "string" || !Array.isArray(key_points)) return null;

  const renumber = new Map<number, number>();
  const points: KeyPoint[] = [];
  key_points.forEach((point, index) => {
    if (points.length >= KEY_POINTS_MAX || typeof point !== "object" || point === null) return;
    const { text, page } = point as Record<string, unknown>;
    if (typeof text !== "string" || text.trim() === "") return;
    if (!Number.isInteger(page) || !allowedPages.has(page as number)) return;
    points.push({ text: text.trim(), page: page as number });
    renumber.set(index + 1, points.length);
  });

  const text = summary
    .replace(/\[(\d+)\]/g, (_, n: string) => {
      const mapped = renumber.get(Number(n));
      return mapped ? `[${mapped}]` : "";
    })
    .replace(/[ \t]{2,}/g, " ")
    .replace(/ +([.,;:!?])/g, "$1")
    .trim();

  if (text === "" || points.length === 0) return null;
  return { text, key_points: points };
}
