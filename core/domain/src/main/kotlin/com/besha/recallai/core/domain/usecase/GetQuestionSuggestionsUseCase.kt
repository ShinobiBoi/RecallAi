package com.besha.recallai.core.domain.usecase

import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.Document
import com.besha.recallai.core.model.DocumentStatus
import com.besha.recallai.core.model.QuestionSuggestion
import javax.inject.Inject

/**
 * Suggested questions (M6 decision 4): from the newest Ready documents for "Everything" or a collection, from the summary
 * key points for one document. Pure: no AI call.
 */
class GetQuestionSuggestionsUseCase @Inject constructor() {

    operator fun invoke(scope: ChatScope, documents: List<Document>): List<QuestionSuggestion> {
        val ready = documents.filter { it.status == DocumentStatus.READY }
        return when (scope) {
            // For a collection the caller passes only the collection's documents.
            ChatScope.Everything, is ChatScope.Collection -> everything(ready.sortedByDescending { it.createdAtMillis })
            is ChatScope.Document -> {
                val document = ready.firstOrNull { it.id == scope.documentId } ?: return emptyList()
                listOf(QuestionSuggestion.SummarizeThis) +
                    document.summary?.keyPoints.orEmpty()
                        .map { QuestionSuggestion.MoreAbout(shorten(it.text)) }
                        .take(MAX - 1)
            }
        }
    }

    private fun everything(newestFirst: List<Document>): List<QuestionSuggestion> {
        if (newestFirst.isEmpty()) return emptyList()
        val first = newestFirst[0].title
        val second = newestFirst.getOrNull(1)?.title
        return buildList {
            add(QuestionSuggestion.Summarize(first))
            if (second != null) add(QuestionSuggestion.Compare(first, second))
            add(QuestionSuggestion.KeyPointsOf(second ?: first))
            newestFirst.getOrNull(2)?.let { add(QuestionSuggestion.Summarize(it.title)) }
        }.distinct().take(MAX)
    }

    /** Key points are sentences; a long one is cut at a word edge so the suggestion stays one line or two. */
    private fun shorten(text: String): String {
        val clean = text.trim().trimEnd('.')
        if (clean.length <= MAX_KEY_POINT_CHARS) return clean
        val cut = clean.lastIndexOf(' ', MAX_KEY_POINT_CHARS)
        return clean.substring(0, if (cut > 0) cut else MAX_KEY_POINT_CHARS) + "…"
    }

    private companion object {
        const val MAX = 4
        const val MAX_KEY_POINT_CHARS = 70
    }
}
