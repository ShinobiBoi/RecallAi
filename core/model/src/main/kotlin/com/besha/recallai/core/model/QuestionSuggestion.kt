package com.besha.recallai.core.model

/** A suggested question for the Ask screens (M6), built from the user's own documents without an AI call. */
sealed interface QuestionSuggestion {
    data class Summarize(val title: String) : QuestionSuggestion
    data class KeyPointsOf(val title: String) : QuestionSuggestion
    data class Compare(val firstTitle: String, val secondTitle: String) : QuestionSuggestion

    /** Scoped to one document: summarize it. */
    data object SummarizeThis : QuestionSuggestion

    /** Scoped to one document: one of its summary key points, to learn more about. */
    data class MoreAbout(val keyPoint: String) : QuestionSuggestion
}
