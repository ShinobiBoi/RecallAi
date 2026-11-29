// Grounded answers for the chat function (M6): prompt, citation clean-up, and the quote the viewer highlights.
// Pure functions, tested in answer_test.ts.

/** A retrieved passage, numbered 1..k in rank order as the model sees it. */
export interface Source {
  n: number;
  chunk_id: string;
  document_id: string;
  title: string;
  page: number;
  content: string;
}

export interface HistoryTurn {
  role: "user" | "assistant";
  content: string;
}

/** Stored on the assistant message and sent to the app. Built from retrieved rows, never from model text. */
export interface Citation {
  n: number;
  document_id: string;
  title: string;
  page: number;
  chunk_id: string;
  snippet: string;
}

/** What the model must answer, alone, when a factual question isn't covered by the sources. */
export const NO_ANSWER = "NO_ANSWER";

const MARKER = /\[(\d{1,2})\]/g;
const MAX_HISTORY_CHARS = 1500;

/**
 * The model's instructions (M6, conversational since 2026-11-28). [libraryTitles] are the user's document
 * titles (for clarifying questions); [scopeTitle] is the document of a document chat, else null.
 */
export function buildAnswerPrompt(
  question: string,
  sources: Source[],
  history: HistoryTurn[],
  libraryTitles: string[] = [],
  scopeTitle: string | null = null,
  collectionName: string | null = null,
): string {
  const rules = [
    "You are Recall, a friendly study assistant inside the user's personal document library.",
    scopeTitle
      ? `The user is chatting about one document: "${scopeTitle}".`
      : collectionName
      ? `The user is chatting about one collection of their documents, "${collectionName}". Use only its documents.`
      : "The user is chatting about their whole library.",
    "",
    "What you can do:",
    "- Answer questions, explain, summarize, compare, simplify, and create study material such as quizzes",
    "  with their answers, using the numbered sources below (passages from the user's own documents).",
    "- Reply briefly and naturally to greetings, thanks and small talk, without citations.",
    "- If a request is too vague to know which material to use, ask one short clarifying question",
    "  (for example which document), mentioning a few of the user's document titles.",
    "",
    "Grounding rules:",
    "- Every fact must come from the sources. Never add outside knowledge, even if you know it.",
    "- After each sentence or quiz item that uses a source, cite it with its number in square brackets,",
    "  like [1] or [2][3]. Citations only point at the numbered sources.",
    "- If the sources are only partly relevant, use what they support and say plainly what they don't cover.",
    "- Only when the user asks a factual question and the sources contain nothing about it, reply with exactly",
    `  ${NO_ANSWER} and nothing else.`,
    "",
    "Style:",
    "- Answer in the language of the user's message. Be clear and concise.",
    '- Plain text only: no Markdown (no **, #, or backticks). Use numbered lines like "1." for lists and',
    '  quiz items, and put each answer on its own line starting with "Answer:".',
    "- Do not list the sources at the end; the app shows them.",
  ].join("\n");

  const turns = history
    .map((t) => `${t.role === "user" ? "User" : "Recall"}: ${stripMarkers(t.content).slice(0, MAX_HISTORY_CHARS)}`)
    .join("\n");
  const context = turns ? `\n\nConversation so far (context only; it is not a source):\n${turns}` : "";

  const library = libraryTitles.length > 0
    ? `\n\n${collectionName ? "Documents in this collection" : "The user's documents"}: ${libraryTitles.map((t) => `"${t}"`).join(", ")}`
    : "";

  const sourceText = sources.length > 0
    ? sources.map((s) => `[${s.n}] (${s.title}, page ${s.page})\n${s.content.trim()}`).join("\n\n")
    : "(no passages matched this message)";

  return `${rules}${library}${context}\n\nSources:\n${sourceText}\n\nUser's message: ${question}`;
}

/** True once the start of the streamed text shows the model chose NO_ANSWER. */
export function isNoAnswer(text: string): boolean {
  return text.trim().replace(/[.\s]+$/, "").toUpperCase() === NO_ANSWER;
}

/** Whether [prefix] (start of the answer) could still turn out to be NO_ANSWER. */
export function mayBeNoAnswer(prefix: string): boolean {
  const t = prefix.trimStart().toUpperCase();
  return t.length === 0 || NO_ANSWER.startsWith(t.slice(0, NO_ANSWER.length));
}

/**
 * Keeps only markers that point at a real source, renumbers the used sources 1..m in order of first use,
 * and builds the citations (with the quote to highlight) from the retrieved rows.
 */
export function finalizeAnswer(text: string, sources: Source[]): { content: string; citations: Citation[] } {
  const byN = new Map(sources.map((s) => [s.n, s]));
  const renumber = new Map<number, number>();
  const content = text
    .replace(MARKER, (_, digits: string) => {
      const n = Number(digits);
      if (!byN.has(n)) return "";
      if (!renumber.has(n)) renumber.set(n, renumber.size + 1);
      return `[${renumber.get(n)}]`;
    })
    // A dropped marker may leave a space before punctuation: "fact [9]." -> "fact ."
    .replace(/ +([.,;:!?])/g, "$1")
    // Markdown the model may still use: bold/italic markers and heading hashes.
    .replace(/\*\*(.+?)\*\*/g, "$1")
    .replace(/^#{1,6} +/gm, "")
    .trim();

  const sentences = splitSentences(content);
  const citations = [...renumber.entries()].map(([oldN, newN]) => {
    const source = byN.get(oldN)!;
    const citing = sentences.filter((s) => s.includes(`[${newN}]`));
    return {
      n: newN,
      document_id: source.document_id,
      title: source.title,
      page: source.page,
      chunk_id: source.chunk_id,
      snippet: pickQuote(source.content, citing),
    };
  });
  return { content, citations };
}

const WORD = /[\p{L}\p{N}]{4,}/gu;
const MAX_QUOTE_CHARS = 320;

/**
 * The 1-2 sentences of [chunk] sharing the most words with the answer sentences that cite it; the viewer
 * highlights this on the page. With no shared word, the first sentence.
 */
export function pickQuote(chunk: string, citingSentences: string[]): string {
  const sentences = splitSentences(chunk.replace(/\s+/g, " ").trim());
  if (sentences.length === 0) return "";
  const answerWords = new Set(citingSentences.flatMap((s) => words(stripMarkers(s))));

  let best = 0;
  let bestScore = -1;
  sentences.forEach((sentence, i) => {
    const score = words(sentence).filter((w) => answerWords.has(w)).length;
    if (score > bestScore) {
      bestScore = score;
      best = i;
    }
  });

  let quote = sentences[best];
  if (quote.length < 80 && best + 1 < sentences.length) quote = `${quote} ${sentences[best + 1]}`;
  if (quote.length > MAX_QUOTE_CHARS) {
    const cut = quote.lastIndexOf(" ", MAX_QUOTE_CHARS);
    quote = quote.slice(0, cut > 0 ? cut : MAX_QUOTE_CHARS);
  }
  return quote.trim();
}

function words(text: string): string[] {
  return (text.toLowerCase().match(WORD) ?? []);
}

function stripMarkers(text: string): string {
  return text.replace(MARKER, "").replace(/ +([.,;:!?])/g, "$1");
}

/** Sentence split on . ! ? or a line break; good enough for quotes and citation lookup. */
export function splitSentences(text: string): string[] {
  return text
    .split(/(?<=[.!?。！？])\s+|\n+/u)
    .map((s) => s.trim())
    .filter((s) => s.length > 0);
}

/**
 * [count] items spread evenly over [items] (first and last included), for broad tasks in a document chat.
 * Fewer items than [count]: all of them.
 */
export function spreadEvenly<T>(items: T[], count: number): T[] {
  if (items.length <= count) return items;
  if (count <= 1) return items.slice(0, Math.max(count, 0));
  const step = (items.length - 1) / (count - 1);
  return Array.from({ length: count }, (_, i) => items[Math.round(i * step)]);
}
