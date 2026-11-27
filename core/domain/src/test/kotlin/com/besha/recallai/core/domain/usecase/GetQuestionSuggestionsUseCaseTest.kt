package com.besha.recallai.core.domain.usecase

import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.DocumentSummary
import com.besha.recallai.core.model.KeyPoint
import com.besha.recallai.core.model.QuestionSuggestion
import org.junit.jupiter.api.Test

/*
 * Break vectors: an empty library, documents still processing, one document only, no summary yet,
 * a very long key point, emoji/RTL titles, an unknown document id.
 */
class GetQuestionSuggestionsUseCaseTest {

    private val getSuggestions = GetQuestionSuggestionsUseCase()

    private fun doc(id: String, title: String, created: Long, status: DocumentStatus = DocumentStatus.READY, points: List<String> = emptyList()) =
        Document(
            id = id,
            title = title,
            fileName = "$id.pdf",
            sizeBytes = 1,
            pageCount = 3,
            status = status,
            progress = 100,
            createdAtMillis = created,
            summary = if (points.isEmpty()) null else DocumentSummary("s", points.map { KeyPoint(it, 1) }),
        )

    @Test
    fun `nothing to suggest without ready documents`() {
        assertThat(getSuggestions(ChatScope.Everything, emptyList())).isEmpty()
        assertThat(getSuggestions(ChatScope.Everything, listOf(doc("1", "A", 1, DocumentStatus.EMBEDDING)))).isEmpty()
    }

    @Test
    fun `everything uses the newest ready documents`() {
        val docs = listOf(doc("1", "Old 📚", 1), doc("2", "مذكرات", 3), doc("3", "Mid", 2), doc("4", "Busy", 9, DocumentStatus.EXTRACTING))

        assertThat(getSuggestions(ChatScope.Everything, docs)).containsExactly(
            QuestionSuggestion.Summarize("مذكرات"),
            QuestionSuggestion.Compare("مذكرات", "Mid"),
            QuestionSuggestion.KeyPointsOf("Mid"),
            QuestionSuggestion.Summarize("Old 📚"),
        )
    }

    @Test
    fun `one document alone gets no comparison`() {
        assertThat(getSuggestions(ChatScope.Everything, listOf(doc("1", "Only", 1)))).containsExactly(
            QuestionSuggestion.Summarize("Only"),
            QuestionSuggestion.KeyPointsOf("Only"),
        )
    }

    @Test
    fun `a document scope uses its key points, long ones shortened`() {
        val long = "Spacing study sessions across days slows forgetting far more than massing them into one long night."
        val suggestions = getSuggestions(ChatScope.Document("1"), listOf(doc("1", "A", 1, points = listOf("Sleep helps.", long, "c", "d"))))

        assertThat(suggestions.size).isEqualTo(4)
        assertThat(suggestions[0]).isEqualTo(QuestionSuggestion.SummarizeThis)
        assertThat(suggestions[1]).isEqualTo(QuestionSuggestion.MoreAbout("Sleep helps"))
        val shortened = (suggestions[2] as QuestionSuggestion.MoreAbout).keyPoint
        assertThat(shortened.endsWith("…")).isEqualTo(true)
        assertThat(shortened.length <= 71).isEqualTo(true)
    }

    @Test
    fun `a document without a summary still offers to summarize it, an unknown one nothing`() {
        assertThat(getSuggestions(ChatScope.Document("1"), listOf(doc("1", "A", 1)))).containsExactly(QuestionSuggestion.SummarizeThis)
        assertThat(getSuggestions(ChatScope.Document("x"), listOf(doc("1", "A", 1)))).isEmpty()
    }
}
