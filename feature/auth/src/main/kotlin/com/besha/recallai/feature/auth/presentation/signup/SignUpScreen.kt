package com.besha.recallai.feature.auth.presentation.signup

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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.feature.auth.R
import com.besha.recallai.core.designsystem.R as DesignSystemR
import com.besha.recallai.core.designsystem.util.ObserveAsEvents
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.feature.auth.presentation.components.PasswordStrengthBar
import com.besha.recallai.core.designsystem.components.RecallButton
import com.besha.recallai.core.designsystem.components.RecallTextField
import com.besha.recallai.core.designsystem.theme.RecallIcons
import com.besha.recallai.core.designsystem.theme.RecallTheme
import kotlinx.coroutines.launch

@Composable
internal fun SignUpRoot(
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: () -> Unit,
    viewModel: SignUpViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    ObserveAsEvents(viewModel.events) { event ->
        when (event) {
            is SignUpEvent.Error -> scope.launch {
                snackbarHostState.showSnackbar(event.message.asString(context))
            }
        }
    }

    SignUpScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = viewModel::onAction,
        onBackClick = onNavigateBack,
        onSignInClick = onNavigateToSignIn,
    )
}

@Composable
internal fun SignUpScreen(
    state: SignUpState,
    onAction: (SignUpAction) -> Unit,
    onBackClick: () -> Unit,
    onSignInClick: () -> Unit,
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
                .imePadding(),
        ) {
            IconButton(
                onClick = onBackClick,
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Icon(
                    imageVector = RecallIcons.Back,
                    contentDescription = stringResource(DesignSystemR.string.cd_back),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.sign_up_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.sign_up_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(24.dp))

                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    RecallTextField(
                        value = state.name,
                        onValueChange = { onAction(SignUpAction.OnNameChange(it)) },
                        label = stringResource(R.string.label_name),
                        leadingIcon = RecallIcons.User,
                        error = state.nameError?.asString(),
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                    )
                    RecallTextField(
                        value = state.email,
                        onValueChange = { onAction(SignUpAction.OnEmailChange(it)) },
                        label = stringResource(R.string.label_email),
                        leadingIcon = RecallIcons.Mail,
                        error = state.emailError?.asString(),
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecallTextField(
                            value = state.password,
                            onValueChange = { onAction(SignUpAction.OnPasswordChange(it)) },
                            label = stringResource(R.string.label_password),
                            leadingIcon = RecallIcons.Lock,
                            error = state.passwordError?.asString(),
                            enabled = !state.isLoading,
                            isPasswordVisible = state.isPasswordVisible,
                            onTogglePasswordVisibility = { onAction(SignUpAction.OnTogglePasswordVisibility) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                        )
                        if (state.password.isNotEmpty()) {
                            PasswordStrengthBar(strength = state.passwordStrength)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                TermsRow(
                    checked = state.hasAcceptedTerms,
                    error = state.termsError?.asString(),
                    onCheckedChange = { onAction(SignUpAction.OnTermsCheckedChange(it)) },
                )
                Spacer(Modifier.height(24.dp))
                RecallButton(
                    text = stringResource(R.string.sign_up_button),
                    onClick = {
                        focusManager.clearFocus()
                        onAction(SignUpAction.OnCreateAccountClick)
                    },
                    isLoading = state.isLoading,
                    height = 56.dp,
                )
                Spacer(Modifier.height(24.dp))
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.sign_up_footer_prompt),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(onClick = onSignInClick) {
                    Text(
                        text = stringResource(R.string.sign_up_footer_action),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }

    if (state.showConfirmEmailDialog) {
        // Either way out of the dialog leads to Sign in, where the user signs in after confirming.
        val goToSignIn = {
            onAction(SignUpAction.OnConfirmEmailDismiss)
            onSignInClick()
        }
        AlertDialog(
            onDismissRequest = goToSignIn,
            title = { Text(stringResource(R.string.confirm_email_title)) },
            text = { Text(stringResource(R.string.confirm_email_body, state.email.trim())) },
            confirmButton = {
                TextButton(onClick = goToSignIn) {
                    Text(stringResource(R.string.confirm_email_action))
                }
            },
        )
    }
}

@Composable
private fun TermsRow(
    checked: Boolean,
    error: String?,
    onCheckedChange: (Boolean) -> Unit,
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(12.dp))
            Text(
                text = stringResource(R.string.sign_up_terms),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (error != null) {
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}

@PreviewLightDark
@Composable
private fun SignUpScreenPreview() {
    RecallTheme {
        SignUpScreen(
            state = SignUpState(
                name = "Amira Hassan",
                email = "amira@example.com",
                password = "recall2026",
                passwordStrength = 2,
                hasAcceptedTerms = true,
            ),
            onAction = {},
            onBackClick = {},
            onSignInClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SignUpScreenErrorsPreview() {
    RecallTheme {
        SignUpScreen(
            state = SignUpState(
                email = "amira@",
                password = "abc",
                nameError = UiText.DynamicString("Enter your name"),
                emailError = UiText.DynamicString("Enter a valid email address"),
                passwordError = UiText.DynamicString("Use at least 8 characters"),
                termsError = UiText.DynamicString("Please accept the Terms to continue"),
            ),
            onAction = {},
            onBackClick = {},
            onSignInClick = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun SignUpScreenConfirmEmailPreview() {
    RecallTheme {
        SignUpScreen(
            state = SignUpState(email = "amira@example.com", showConfirmEmailDialog = true),
            onAction = {},
            onBackClick = {},
            onSignInClick = {},
        )
    }
}
