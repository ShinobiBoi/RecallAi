package com.besha.recallai.core.data.document

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.containsExactlyInAnyOrder
import assertk.assertions.isEmpty
import com.besha.recallai.core.data.database.DocumentEntity
import org.junit.jupiter.api.Test

/*
 * Break vectors: an upload this device hasn't sent yet (no server row), a row deleted on another
 * device, the server still saying "uploading" while this device has live progress or gave up,
 * the server having moved on past "uploading", and an empty server list.
 */
class RefreshPlanTest {

    private fun row(
        id: String,
        status: String = "ready",
        progress: Int = 0,
        error: String? = null,
        title: String = "T$id",
        isLocalOnly: Boolean = false,
    ) = DocumentEntity(
        id = id,
        userId = "u1",
        title = title,
        fileName = "$id.pdf",
        storagePath = "u1/$id.pdf",
        sizeBytes = 1,
        pageCount = 1,
        status = status,
        progress = progress,
        error = error,
        createdAtMillis = 0,
        isLocalOnly = isLocalOnly,
    )

    @Test
    fun `server rows win and rows missing on the server are deleted`() {
        val plan = planRefresh(
            local = listOf(row("a", title = "old"), row("gone")),
            server = listOf(row("a", title = "new"), row("b")),
        )
        assertThat(plan.upserts).containsExactlyInAnyOrder(row("a", title = "new"), row("b"))
        assertThat(plan.deleteIds).containsExactly("gone")
    }

    @Test
    fun `a local-only upload survives an empty server list`() {
        val plan = planRefresh(
            local = listOf(row("new", status = "uploading", progress = 30, isLocalOnly = true)),
            server = emptyList(),
        )
        assertThat(plan.deleteIds).isEmpty()
        assertThat(plan.upserts).isEmpty()
    }

    @Test
    fun `while the server says uploading, this device's progress and failure are kept`() {
        val plan = planRefresh(
            local = listOf(
                row("live", status = "uploading", progress = 70),
                row("gaveUp", status = "failed", error = "upload_failed"),
            ),
            server = listOf(row("live", status = "uploading", progress = 0), row("gaveUp", status = "uploading")),
        )
        assertThat(plan.upserts).containsExactlyInAnyOrder(
            row("live", status = "uploading", progress = 70),
            row("gaveUp", status = "failed", error = "upload_failed"),
        )
    }

    @Test
    fun `once the server has moved past uploading it wins`() {
        val plan = planRefresh(
            local = listOf(row("a", status = "uploading", progress = 100)),
            server = listOf(row("a", status = "extracting", progress = 10)),
        )
        assertThat(plan.upserts).containsExactly(row("a", status = "extracting", progress = 10))
    }

    @Test
    fun `an uploading row from another device is shown as the server has it`() {
        val plan = planRefresh(local = emptyList(), server = listOf(row("x", status = "uploading", progress = 0)))
        assertThat(plan.upserts).containsExactly(row("x", status = "uploading", progress = 0))
    }
}
