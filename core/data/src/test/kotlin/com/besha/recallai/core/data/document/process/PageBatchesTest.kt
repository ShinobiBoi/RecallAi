package com.besha.recallai.core.data.document.process

import assertk.assertFailure
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

/*
 * Break vectors: exact multiples of the batch size, a one-page document, resuming mid-way and exactly
 * at a batch edge, a resume point past the end or negative (a stale or bad server value), zero pages,
 * and a zero batch size.
 */
class PageBatchesTest {

    @Test
    fun `fresh document splits into full batches and a short last one`() {
        assertThat(planBatches(totalPages = 45, processedPages = 0, batchSize = 20))
            .containsExactly(1..20, 21..40, 41..45)
    }

    @Test
    fun `exact multiple has no empty trailing batch`() {
        assertThat(planBatches(totalPages = 40, processedPages = 0, batchSize = 20)).containsExactly(1..20, 21..40)
    }

    @Test
    fun `one page is one batch`() {
        assertThat(planBatches(totalPages = 1, processedPages = 0, batchSize = 20)).containsExactly(1..1)
    }

    @Test
    fun `resume continues right after the processed pages`() {
        assertThat(planBatches(totalPages = 45, processedPages = 23, batchSize = 20)).containsExactly(24..43, 44..45)
        assertThat(planBatches(totalPages = 45, processedPages = 20, batchSize = 20)).containsExactly(21..40, 41..45)
    }

    @ParameterizedTest
    @CsvSource("45, 45", "45, 300", "0, 0", "0, 5")
    fun `nothing left to send`(total: Int, processed: Int) {
        assertThat(planBatches(totalPages = total, processedPages = processed, batchSize = 20)).isEmpty()
    }

    @Test
    fun `negative resume point starts from page 1`() {
        assertThat(planBatches(totalPages = 3, processedPages = -7, batchSize = 2)).containsExactly(1..2, 3..3)
    }

    @Test
    fun `zero batch size is rejected`() {
        assertFailure { planBatches(totalPages = 3, processedPages = 0, batchSize = 0) }
            .isInstanceOf<IllegalArgumentException>()
    }
}
