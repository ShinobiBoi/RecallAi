// deno test supabase/functions/_shared/chunker_test.ts
import { assert, assertEquals } from "jsr:@std/assert@1";
import { chunkPage, normalizeText } from "./chunker.ts";
import { CHARS_PER_TOKEN, CHUNK_TOKENS } from "./config.ts";

const MAX_CHARS = CHUNK_TOKENS * CHARS_PER_TOKEN;

Deno.test("blank page gives no chunks", () => {
  assertEquals(chunkPage(1, "  \n\t \n "), []);
});

Deno.test("short page is one chunk tagged with its page", () => {
  const chunks = chunkPage(7, "Enzymes lower activation energy.");
  assertEquals(chunks.length, 1);
  assertEquals(chunks[0].page, 7);
  assertEquals(chunks[0].chunkIndex, 0);
  assertEquals(chunks[0].content, "Enzymes lower activation energy.");
});

Deno.test("long page splits into bounded, overlapping, ordered chunks", () => {
  const sentence = "The quick brown fox jumps over the lazy dog. ";
  const chunks = chunkPage(2, sentence.repeat(400)); // ~18k chars
  assert(chunks.length > 1);
  chunks.forEach((c, i) => {
    assertEquals(c.chunkIndex, i);
    assert(c.content.length <= MAX_CHARS, `chunk ${i} too long: ${c.content.length}`);
    assert(c.tokenCount > 0);
  });
  // Overlap: the start of chunk 2 already appears at the end of chunk 1.
  assert(chunks[0].content.includes(chunks[1].content.slice(0, 40)));
});

Deno.test("text without any whitespace still terminates", () => {
  const chunks = chunkPage(1, "x".repeat(MAX_CHARS * 3 + 10));
  assert(chunks.length >= 3);
  chunks.forEach((c) => assert(c.content.length <= MAX_CHARS));
});

Deno.test("normalizeText keeps paragraphs and strips NUL and extra spaces", () => {
  assertEquals(normalizeText("a  \u0000b\r\n\r\n\r\n\r\nc\t\td"), "a b\n\nc d");
});

Deno.test("emoji and non-Latin text survive", () => {
  const chunks = chunkPage(1, "مرحبا بالعالم 👋🏽 Привет мир");
  assertEquals(chunks[0].content, "مرحبا بالعالم 👋🏽 Привет мир");
});
