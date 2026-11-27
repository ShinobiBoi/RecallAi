package com.besha.recallai.core.designsystem.util

import com.besha.recallai.core.designsystem.R
import com.besha.recallai.core.model.QuestionSuggestion

/** The question text of a suggestion (M6); it is also what gets asked when the suggestion is tapped. */
fun QuestionSuggestion.toUiText(): UiText = when (this) {
    is QuestionSuggestion.Summarize -> UiText.StringResource(R.string.suggest_summarize, arrayOf<Any>(title))
    is QuestionSuggestion.KeyPointsOf -> UiText.StringResource(R.string.suggest_key_points, arrayOf<Any>(title))
    is QuestionSuggestion.Compare -> UiText.StringResource(R.string.suggest_compare, arrayOf<Any>(firstTitle, secondTitle))
    QuestionSuggestion.SummarizeThis -> UiText.StringResource(R.string.suggest_summarize_this)
    is QuestionSuggestion.MoreAbout -> UiText.StringResource(R.string.suggest_more_about, arrayOf<Any>(keyPoint))
}
