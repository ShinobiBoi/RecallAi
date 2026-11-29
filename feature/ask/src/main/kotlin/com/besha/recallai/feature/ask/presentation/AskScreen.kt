package com.besha.recallai.feature.ask.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.core.designsystem.components.ChatInputBar
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallButtonStyle
import com.besha.recallai.core.designsystem.components.SuggestionRow
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.model.ChatScope
import com.besha.recallai.core.model.QuestionSuggestion
import com.besha.recallai.feature.ask.R
import com.besha.recallai.feature.ask.presentation.components.AnswerCard
import com.besha.recallai.feature.ask.presentation.components.FailedCard
import com.besha.recallai.feature.ask.presentation.components.NewChatDialog
import com.besha.recallai.feature.ask.presentation.components.NoAnswerCard
import com.besha.recallai.feature.ask.presentation.components.PreviewAnswer
import com.besha.recallai.feature.ask.presentation.components.QuestionBubble
import com.besha.recallai.feature.ask.presentation.components.ScopeChip
import com.besha.recallai.feature.ask.presentation.components.ScopeSheet
import com.besha.recallai.feature.ask.presentation.components.SectionLabel
import com.besha.recallai.feature.ask.presentation.components.StreamingCard
import kotlinx.coroutines.launch

@Composable
internal fun AskRoot(
    onOpenCitation: (CitationTarget) -> Unit,
    onSearchEverything: (question: String) -> Unit,
    onAddDocument: () -> Unit,
    onBack: () -> Unit,
    viewModel: AskViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is AskEvent.ShowMessage -> scope.launch { snackbarHostState.showSnackbar(event.message.asString(context)) }
        }
    }

    AskScreen(
        state = state,
        onAction = viewModel::onAction,
        onCitationClick = { citation ->
            onOpenCitation(
                CitationTarget(
                    documentId = citation.documentId,
                    page = citation.page,
                    quote = citation.snippet,
                    documentTitle = citation.documentTitle,
                    citationNumber = citation.n,
                    question = citation.question,
                ),
            )
        },
        onSearchEverything = onSearchEverything,
        onAddDocument = onAddDocument,
        onBack = onBack,
        snackbarHostState = snackbarHostState,
    )
}

/** AskEmpty / AskStreaming / AskAnswer / AskNoAnswer, and the AskScope sheet. Document chat = DetailAsk scope. */
@Composable
internal fun AskScreen(
    state: AskState,
    onAction: (AskAction) -> Unit,
    onCitationClick: (CitationUi) -> Unit,
    onSearchEverything: (question: String) -> Unit,
    onAddDocument: () -> Unit,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val listState = rememberLazyListState()
    val streamingLength = (state.items.lastOrNull() as? ChatItemUi.Streaming)?.segments?.size ?: 0
    // Follow the conversation: new items and a growing answer scroll into view.
    LaunchedEffect(state.items.size, streamingLength) {
        if (state.items.isNotEmpty()) listState.animateScrollToItem(state.items.lastIndex + EXTRA_TOP_ITEMS)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AskHeader(state, onAction, onBack) },
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (state.isThreadEmpty) {
                    emptyContent(state, onAction, onAddDocument)
                } else {
                    item(key = "header") {
                        state.scopeName?.let { scopeName ->
                            Text(
                                text = stringResource(R.string.answering_from, scopeName),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    items(state.items, key = { it.key }) { item ->
                        ChatItem(item, state, onAction, onCitationClick, onSearchEverything, onAddDocument)
                    }
                }
            }
            ChatInputBar(
                input = state.input,
                hint = stringResource(
                    when (state.scope) {
                        is ChatScope.Document -> R.string.input_hint_document
                        is ChatScope.Collection -> R.string.input_hint_collection
                        ChatScope.Everything -> R.string.input_hint_everything
                    },
                ),
                busyHint = stringResource(R.string.input_answering),
                sendContentDescription = stringResource(R.string.cd_send),
                isAnswering = state.isAnswering,
                canSend = state.canSend && state.readyDocumentCount > 0,
                onInputChange = { onAction(AskAction.OnInputChange(it)) },
                onSend = {
                    keyboard?.hide()
                    onAction(AskAction.OnSend)
                },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
            )
        }
    }

    if (state.isScopeSheetVisible) {
        ScopeSheet(
            current = state.scope,
            options = state.scopeOptions,
            readyDocumentCount = state.readyDocumentCount,
            onApply = { onAction(AskAction.OnScopeApply(it)) },
            onDismiss = { onAction(AskAction.OnScopeDismiss) },
        )
    }
    if (state.isNewChatDialogVisible) {
        NewChatDialog(
            scopeName = state.scopeName ?: stringResource(R.string.scope_everything),
            onConfirm = { onAction(AskAction.OnNewChatConfirm) },
            onDismiss = { onAction(AskAction.OnNewChatDismiss) },
        )
    }
}

@Composable
private fun AskHeader(state: AskState, onAction: (AskAction) -> Unit, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = if (state.isScopeLocked) 8.dp else 20.dp, end = 12.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.isScopeLocked) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp)) {
                Icon(RecallIcons.Back, contentDescription = stringResource(R.string.cd_back))
            }
            Text(
                text = state.documentTitle.orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
        } else {
            Text(
                text = stringResource(R.string.ask_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .weight(1f)
                    .semantics { heading() },
            )
        }
        if (!state.isThreadEmpty && !state.isAnswering) {
            TextButton(onClick = { onAction(AskAction.OnNewChatClick) }) {
                Text(stringResource(R.string.new_chat), fontWeight = FontWeight.SemiBold)
            }
        }
        if (!state.isScopeLocked) {
            ScopeChip(
                label = state.scopeName ?: stringResource(R.string.scope_everything),
                icon = when (state.scope) {
                    is ChatScope.Document -> RecallIcons.File
                    is ChatScope.Collection -> RecallIcons.Folder
                    ChatScope.Everything -> RecallIcons.Library
                },
                onClick = { onAction(AskAction.OnScopeClick) },
            )
        }
    }
}

private fun LazyListScope.emptyContent(state: AskState, onAction: (AskAction) -> Unit, onAddDocument: () -> Unit) {
    item(key = "intro") {
        Column(
            modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(RecallIcons.Spark, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            val isDocument = state.scope is ChatScope.Document
            val isCollection = state.scope is ChatScope.Collection
            Text(
                text = when {
                    isDocument -> stringResource(R.string.empty_document_title)
                    isCollection && state.collectionName != null ->
                        stringResource(R.string.empty_collection_title, state.collectionName)
                    else -> stringResource(R.string.empty_title)
                },
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                text = stringResource(
                    when {
                        state.readyDocumentCount == 0 -> R.string.empty_no_documents
                        isDocument -> R.string.empty_document_body
                        isCollection -> R.string.empty_collection_body
                        else -> R.string.empty_body
                    },
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.readyDocumentCount == 0) {
                RecallButton(
                    text = stringResource(R.string.add_document),
                    onClick = onAddDocument,
                    style = RecallButtonStyle.Tonal,
                    leadingIcon = RecallIcons.Plus,
                    height = 44.dp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }
    }
    if (state.suggestions.isNotEmpty()) {
        item(key = "suggestions-label") {
            SectionLabel(
                stringResource(if (state.scope is ChatScope.Document) R.string.try_asking_label else R.string.suggested_label),
            )
        }
        items(state.suggestions, key = { it.toString() }) { suggestion ->
            SuggestionItem(suggestion, onAction)
        }
    }
}

@Composable
private fun SuggestionItem(suggestion: QuestionSuggestion, onAction: (AskAction) -> Unit) {
    val text = suggestion.toUiText().asString()
    SuggestionRow(text = text, onClick = { onAction(AskAction.OnSuggestionClick(text)) })
}

@Composable
private fun ChatItem(
    item: ChatItemUi,
    state: AskState,
    onAction: (AskAction) -> Unit,
    onCitationClick: (CitationUi) -> Unit,
    onSearchEverything: (String) -> Unit,
    onAddDocument: () -> Unit,
) {
    when (item) {
        is ChatItemUi.Question -> QuestionBubble(item.text)
        is ChatItemUi.Answer -> AnswerCard(item, onCitationClick)
        is ChatItemUi.Streaming -> StreamingCard(item)
        is ChatItemUi.NoAnswer -> NoAnswerCard(
            documentTitle = state.scopeName,
            onSearchEverything = item.question
                ?.takeIf { state.scope !is ChatScope.Everything }
                ?.let { question -> { onSearchEverything(question) } },
            onAddDocument = onAddDocument,
        )
        is ChatItemUi.Failed -> FailedCard(
            onRetry = item.question
                ?.takeIf { !state.isAnswering }
                ?.let { question -> { onAction(AskAction.OnRetry(question)) } },
        )
    }
}

/** The "header" item sits before the chat items in the list. */
private const val EXTRA_TOP_ITEMS = 1

@PreviewLightDark
@Composable
private fun AskEmptyPreview() {
    RecallTheme {
        AskScreen(
            state = AskState(
                readyDocumentCount = 2,
                suggestions = listOf(
                    QuestionSuggestion.Summarize("Learning_Science.pdf"),
                    QuestionSuggestion.Compare("Learning_Science.pdf", "Sleep notes.pdf"),
                ),
            ),
            onAction = {},
            onCitationClick = {},
            onSearchEverything = {},
            onAddDocument = {},
            onBack = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AskAnswerPreview() {
    RecallTheme {
        AskScreen(
            state = AskState(
                scope = ChatScope.Document("d1"),
                documentTitle = "Learning_Science.pdf",
                readyDocumentCount = 2,
                items = listOf(ChatItemUi.Question("q", "How far apart should I space my review sessions?"), PreviewAnswer),
            ),
            onAction = {},
            onCitationClick = {},
            onSearchEverything = {},
            onAddDocument = {},
            onBack = {},
        )
    }
}
