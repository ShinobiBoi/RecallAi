// Splits one page's text into overlapping chunks. Pure: no I/O, so it can be unit tested.
import { CHARS_PER_TOKEN, CHUNK_TOKENS, OVERLAP_TOKENS } from "./config.ts";

export interface Chunk {
  page: number;
  chunkIndex: number;
  content: string;
  tokenCount: number;
}

export function estimateTokens(text: string): number {
  return Math.ceil(text.length / CHARS_PER_TOKEN);
}

/** Collapses runs of spaces/tabs, trims lines and keeps paragraph breaks (blank lines). */
export function normalizeText(text: string): string {
  return text
    .replace(/\r\n?/g, "\n")
    .replace(/\u0000/g, "")
    .split("\n")
    .map((line) => line.replace(/[ \t ]+/g, " ").trim())
    .join("\n")
    .replace(/\n{3,}/g, "\n\n")
    .trim();
}

/**
 * Where to end a chunk that starts at [start] and may not pass [hardEnd]: the last paragraph break,
 * else sentence end, else whitespace in the second half of the window; else cut at [hardEnd].
 */
function findBreak(text: string, start: number, hardEnd: number): number {
  if (hardEnd >= text.length) return text.length;
  const minEnd = start + Math.floor((hardEnd - start) / 2);
  const window = text.slice(minEnd, hardEnd);

  const paragraph = window.lastIndexOf("\n\n");
  if (paragraph >= 0) return minEnd + paragraph + 2;

  let sentence = -1;
  for (const match of window.matchAll(/[.!?…]["')\]]?\s/g)) {
    sentence = (match.index ?? 0) + match[0].length;
  }
  if (sentence >= 0) return minEnd + sentence;

  const space = Math.max(window.lastIndexOf(" "), window.lastIndexOf("\n"));
  if (space >= 0) return minEnd + space + 1;

  return hardEnd;
}

/** Moves [index] forward to the next word start so an overlap never begins mid-word. */
function alignToWord(text: string, index: number, limit: number): number {
  if (index <= 0) return 0;
  let i = index;
  while (i < limit && !/\s/.test(text[i - 1])) i++;
  return i < limit ? i : index;
}

/** Chunks of ~CHUNK_TOKENS with ~OVERLAP_TOKENS overlap. A chunk never crosses a page. */
export function chunkPage(page: number, rawText: string): Chunk[] {
  const text = normalizeText(rawText);
  if (text.length === 0) return [];

  const maxChars = CHUNK_TOKENS * CHARS_PER_TOKEN;
  const overlapChars = OVERLAP_TOKENS * CHARS_PER_TOKEN;
  const chunks: Chunk[] = [];
  let start = 0;

  while (start < text.length) {
    const end = findBreak(text, start, Math.min(start + maxChars, text.length));
    const content = text.slice(start, end).trim();
    if (content.length > 0) {
      chunks.push({ page, chunkIndex: chunks.length, content, tokenCount: estimateTokens(content) });
    }
    if (end >= text.length) break;
    // Step back for overlap, but always make progress.
    const next = alignToWord(text, Math.max(end - overlapChars, start + 1), end);
    start = next > start ? next : end;
  }
  return chunks;
}
