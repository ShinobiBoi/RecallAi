package com.besha.recallai.feature.detail.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import com.besha.recallai.core.designsystem.components.ChatInputBar
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SuggestionRow
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.model.QuestionSuggestion
import com.besha.recallai.feature.detail.R
import com.besha.recallai.feature.detail.presentation.DetailState
import java.util.Locale

/**
 * DetailAsk.html: intro, "Try asking" from the key points, and the input bar. Sending (or tapping a
 * suggestion) opens the document chat, which has the conversation; this tab never shows the thread itself.
 */
@Composable
internal fun AskTab(
    state: DetailState,
    pageCount: Int?,
    onInputChange: (String) -> Unit,
    onAsk: (question: String) -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(modifier.imePadding()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.ask_tab_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = if (pageCount != null) {
                    pluralStringResource(R.plurals.ask_tab_body, pageCount, pageCount)
                } else {
                    stringResource(R.string.ask_tab_body_unknown_pages)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.chatMessageCount > 0) {
                RecallButton(
                    text = pluralStringResource(R.plurals.ask_tab_continue, state.chatMessageCount, state.chatMessageCount),
                    onClick = onContinue,
                    style = RecallButtonStyle.Tonal,
                    leadingIcon = RecallIcons.Chat,
                    height = 44.dp,
                )
            }
            if (state.askSuggestions.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.ask_tab_try_asking).uppercase(Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 8.dp),
                )
                state.askSuggestions.forEach { suggestion ->
                    val text = suggestion.toUiText().asString()
                    SuggestionRow(text = text, onClick = { onAsk(text) })
                }
            }
        }
        ChatInputBar(
            input = state.askInput,
            hint = stringResource(R.string.ask_tab_hint),
            busyHint = stringResource(R.string.ask_tab_answering),
            sendContentDescription = stringResource(R.string.cd_send_question),
            isAnswering = false,
            canSend = state.askInput.isNotBlank(),
            onInputChange = onInputChange,
            onSend = {
                keyboard?.hide()
                onAsk(state.askInput.trim())
            },
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        )
    }
}

@PreviewLightDark
@Composable
private fun AskTabPreview() {
    RecallTheme {
        AskTab(
            state = DetailState(
                askSuggestions = listOf(
                    QuestionSuggestion.SummarizeThis,
                    QuestionSuggestion.MoreAbout("Spacing study sessions slows forgetting"),
                ),
                chatMessageCount = 4,
            ),
            pageCount = 48,
            onInputChange = {},
            onAsk = {},
            onContinue = {},
        )
    }
}
