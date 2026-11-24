package com.besha.recallai.feature.auth.presentation.signin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.feature.auth.R
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.components.BrandMark
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallTextField
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import kotlinx.coroutines.launch

@Composable
internal fun SignInRoot(
    onNavigateToSignUp: () -> Unit,
    viewModel: SignInViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is SignInEvent.Error -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    SignInScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onCreateAccountClick = onNavigateToSignUp,
    )
}

@Composable
internal fun SignInScreen(
    state: SignInState,
    onAction: (SignInAction) -> Unit,
    onCreateAccountClick: () -> Unit,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val focusManager = LocalFocusManager.current
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 20.dp),
        ) {
            SignInForm(
                state = state,
                onAction = onAction,
                onSubmit = {
                    focusManager.clearFocus()
                    onAction(SignInAction.OnSignInClick)
                },
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.sign_in_footer_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onCreateAccountClick) {
                    Text(
                        text = stringResource(R.string.sign_in_footer_action),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SignInForm(
    state: SignInState,
    onAction: (SignInAction) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Spacer(Modifier.height(56.dp))
        BrandMark()
        Spacer(Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.sign_in_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.sign_in_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(28.dp))
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            RecallTextField(
                value = state.email,
                onValueChange = { onAction(SignInAction.OnEmailChange(it)) },
                label = stringResource(R.string.label_email),
                leadingIcon = RecallIcons.Mail,
                error = state.emailError?.asString(),
                enabled = !state.isLoading,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
            RecallTextField(
                value = state.password,
                onValueChange = { onAction(SignInAction.OnPasswordChange(it)) },
                label = stringResource(R.string.label_password),
                leadingIcon = RecallIcons.Lock,
                error = state.passwordError?.asString(),
                enabled = !state.isLoading,
                isPasswordVisible = state.isPasswordVisible,
                onTogglePasswordVisibility = { onAction(SignInAction.OnTogglePasswordVisibility) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit() }),
            )
        }
        Spacer(Modifier.height(28.dp))
        RecallButton(
            text = stringResource(R.string.sign_in_button),
            onClick = onSubmit,
            isLoading = state.isLoading,
            height = 56.dp,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@PreviewLightDark
@Composable
private fun SignInScreenPreview() {
    RecallTheme {
        SignInScreen(state = SignInState(email = "amira@example.com", password = "secret123"), onAction = {}, onCreateAccountClick = {})
    }
}

@PreviewLightDark
@Composable
private fun SignInScreenErrorPreview() {
    RecallTheme {
        SignInScreen(
            state = SignInState(
                email = "amira@",
                emailError = UiText.DynamicString("Enter a valid email address"),
            ),
            onAction = {},
            onCreateAccountClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SignInScreenLoadingPreview() {
    RecallTheme {
        SignInScreen(
            state = SignInState(email = "amira@example.com", password = "secret123", isLoading = true),
            onAction = {},
            onCreateAccountClick = {},
        )
    }
}
