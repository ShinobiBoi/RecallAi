// deno test supabase/functions/_shared/summary_test.ts
import { assert, assertEquals } from "jsr:@std/assert@1";
import { selectChunks, type SourceChunk, validateSummary } from "./summary.ts";

const chunk = (page: number, chunk_index: number, chars: number): SourceChunk => ({
  page,
  chunk_index,
  content: "x".repeat(chars),
});

Deno.test("selectChunks keeps everything in page order when it fits", () => {
  const chunks = [chunk(2, 0, 40), chunk(1, 1, 40), chunk(1, 0, 40)];
  const picked = selectChunks(chunks, 1000);
  assertEquals(picked.map((c) => [c.page, c.chunk_index]), [[1, 0], [1, 1], [2, 0]]);
});

Deno.test("selectChunks samples evenly across the document and stays within budget", () => {
  const chunks = Array.from({ length: 100 }, (_, i) => chunk(i + 1, 0, 400)); // 100 tokens each
  const picked = selectChunks(chunks, 1000);
  assertEquals(picked.length, 10);
  assert(picked[0].page === 1);
  assert(picked[picked.length - 1].page >= 90, "the end of the document is sampled too");
  for (let i = 1; i < picked.length; i++) assert(picked[i].page > picked[i - 1].page);
});

Deno.test("selectChunks with one huge chunk still returns it", () => {
  assertEquals(selectChunks([chunk(1, 0, 100_000)], 10).length, 1);
});

Deno.test("validateSummary drops bad pages and renumbers markers", () => {
  const raw = {
    summary: "Spacing helps [1]. Sleep matters [2]. Testing wins [3].",
    key_points: [
      { text: "Spacing", page: 12 },
      { text: "Sleep", page: 999 }, // not in the input
      { text: "Testing", page: 14 },
    ],
  };
  const result = validateSummary(raw, new Set([12, 14]));
  assertEquals(result, {
    text: "Spacing helps [1]. Sleep matters. Testing wins [2].",
    key_points: [{ text: "Spacing", page: 12 }, { text: "Testing", page: 14 }],
  });
});

Deno.test("validateSummary removes markers that point nowhere", () => {
  const raw = { summary: "One [1] two [7].", key_points: [{ text: "A", page: 1 }] };
  assertEquals(validateSummary(raw, new Set([1]))?.text, "One [1] two.");
});

Deno.test("validateSummary rejects empty or malformed answers", () => {
  assertEquals(validateSummary(null, new Set([1])), null);
  assertEquals(validateSummary({ summary: "Hi", key_points: [] }, new Set([1])), null);
  assertEquals(validateSummary({ summary: " ", key_points: [{ text: "A", page: 1 }] }, new Set([1])), null);
  assertEquals(validateSummary({ summary: "Hi", key_points: [{ text: "A", page: 1.5 }] }, new Set([1])), null);
});
