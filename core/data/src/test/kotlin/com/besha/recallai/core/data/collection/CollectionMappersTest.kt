package com.besha.recallai.core.data.collection

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import com.besha.recallai.core.data.database.CollectionDocumentEntity
import com.besha.recallai.core.data.database.CollectionEntity
import org.junit.jupiter.api.Test

/**
 * Break vectors: a document linked twice in one response, links of a collection that isn't cached, the
 * DAO's newest-first order surviving the grouping, unparseable timestamps, and membership plans with
 * nothing to do, only additions, only removals, or both.
 */
class CollectionMappersTest {

    private fun entity(id: String, updated: Long = 0) = CollectionEntity(id, "u1", "Name $id", 0, updated)
    private fun link(collection: String, document: String, added: Long) =
        CollectionDocumentEntity(collection, document, added)

    @Test
    fun `dto maps timestamps and drops duplicate links`() {
        val dto = CollectionDto(
            id = "c1",
            userId = "u1",
            name = "Subject A",
            createdAt = "2026-11-28T10:00:00+00:00",
            updatedAt = "not a date",
            documents = listOf(
                CollectionLinkDto("d1", "2026-11-28T10:05:00+00:00"),
                CollectionLinkDto("d1", "2026-11-28T10:06:00+00:00"),
                CollectionLinkDto("d2"),
            ),
        )
        val entity = dto.toEntity()
        assertThat(entity.createdAtMillis).isEqualTo(1_795_860_000_000L)
        assertThat(entity.updatedAtMillis).isEqualTo(0L)
        assertThat(dto.toLinkEntities().map { it.documentId }).containsExactly("d1", "d2")
    }

    @Test
    fun `links are grouped per collection keeping their order`() {
        val result = toCollections(
            collections = listOf(entity("c1"), entity("c2")),
            links = listOf(link("c1", "d3", 30), link("c2", "d1", 20), link("c1", "d1", 10), link("c9", "d5", 5)),
        )
        assertThat(result.map { it.documentIds }).containsExactly(listOf("d3", "d1"), listOf("d1"))
    }

    @Test
    fun `a collection with no links is empty`() {
        assertThat(toCollections(listOf(entity("c1")), emptyList()).single().documentIds).isEmpty()
    }

    @Test
    fun `membership plan adds and removes the differences only`() {
        val plan = planMembership(current = setOf("a", "b"), wanted = setOf("b", "c"))
        assertThat(plan.add).isEqualTo(setOf("c"))
        assertThat(plan.remove).isEqualTo(setOf("a"))
        assertThat(planMembership(setOf("a"), setOf("a")).isEmpty).isTrue()
        assertThat(planMembership(emptySet(), setOf("a")).add).isEqualTo(setOf("a"))
        assertThat(planMembership(setOf("a"), emptySet()).remove).isEqualTo(setOf("a"))
    }
}
