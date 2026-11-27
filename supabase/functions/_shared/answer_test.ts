// deno test supabase/functions/_shared/answer_test.ts
import { assertEquals } from "jsr:@std/assert@1";
import { finalizeAnswer, isNoAnswer, mayBeNoAnswer, pickQuote, type Source, spreadEvenly } from "./answer.ts";

const source = (n: number, content: string): Source => ({
  n,
  chunk_id: `c${n}`,
  document_id: "d1",
  title: "Learning.pdf",
  page: n * 2,
  content,
});

Deno.test("markers are renumbered in order of first use and unknown ones dropped", () => {
  const sources = [source(1, "One."), source(2, "Two."), source(3, "Three.")];
  const { content, citations } = finalizeAnswer("Gaps help [3]. Sleep helps [1][3]. Made up [9].", sources);
  assertEquals(content, "Gaps help [1]. Sleep helps [2][1]. Made up.");
  assertEquals(citations.map((c) => [c.n, c.chunk_id]), [[1, "c3"], [2, "c1"]]);
});

Deno.test("an answer with no markers has no citations", () => {
  assertEquals(finalizeAnswer("Plain text.", [source(1, "x")]).citations, []);
});

Deno.test("the quote is the chunk sentence sharing most words with the citing sentence", () => {
  const chunk = "Sleep is important for health. Reviews work best when recall begins to fade. Figures follow.";
  assertEquals(pickQuote(chunk, ["Review when recall starts to fade [1]."]), "Reviews work best when recall begins to fade. Figures follow.");
});

Deno.test("markdown bold and headings are stripped from the final answer", () => {
  const { content } = finalizeAnswer("# Quiz\n1. **What** is spacing? [1]\nAnswer: gaps.", [source(1, "One.")]);
  assertEquals(content, "Quiz\n1. What is spacing? [1]\nAnswer: gaps.");
});

Deno.test("spreadEvenly keeps first and last and never repeats", () => {
  assertEquals(spreadEvenly([1, 2, 3, 4, 5, 6, 7, 8, 9], 3), [1, 5, 9]);
  assertEquals(spreadEvenly([1, 2], 5), [1, 2]);
  assertEquals(spreadEvenly([1, 2, 3], 0), []);
});

Deno.test("NO_ANSWER detection tolerates spacing, case and a final period", () => {
  assertEquals(isNoAnswer(" no_answer. "), true);
  assertEquals(isNoAnswer("No answer here"), false);
  assertEquals(mayBeNoAnswer("NO_A"), true);
  assertEquals(mayBeNoAnswer("Spaced"), false);
});
