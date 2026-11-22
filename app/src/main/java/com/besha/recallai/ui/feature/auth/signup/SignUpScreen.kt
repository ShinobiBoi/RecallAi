package com.besha.recallai.ui.feature.auth.signup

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.besha.recallai.R
import com.besha.recallai.core.presentation.ObserveAsEvents
import com.besha.recallai.ui.components.PasswordStrengthBar
import com.besha.recallai.ui.components.RecallButton
import com.besha.recallai.ui.components.RecallTextField
import com.besha.recallai.ui.theme.RecallTheme
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SignUpRoot(
    onNavigateBack: () -> Unit,
    onNavigateToSignIn: () -> Unit,
    viewModel: SignUpViewModel = koinViewModel(),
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
            SignUpEvent.NavigateToSignIn -> onNavigateToSignIn()
        }
    }

    SignUpScreen(
        state = state,
        snackbarHostState = snackbarHostState,
        onAction = { action ->
            when (action) {
                SignUpAction.OnBackClick -> onNavigateBack()
                SignUpAction.OnSignInClick -> onNavigateToSignIn()
                else -> Unit
            }
            viewModel.onAction(action)
        },
    )
}

@Composable
fun SignUpScreen(
    state: SignUpState,
    onAction: (SignUpAction) -> Unit,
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
                onClick = { onAction(SignUpAction.OnBackClick) },
                modifier = Modifier.padding(start = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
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
                        leadingIcon = Icons.Outlined.Person,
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
                        leadingIcon = Icons.Outlined.Email,
                        error = state.emailError?.asString(),
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RecallTextField(
                            value = state.password,
                            onValueChange = { onAction(SignUpAction.OnPasswordChange(it)) },
                            label = stringResource(R.string.label_password),
                            leadingIcon = Icons.Outlined.Lock,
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
                TextButton(onClick = { onAction(SignUpAction.OnSignInClick) }) {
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
        AlertDialog(
            onDismissRequest = { onAction(SignUpAction.OnConfirmEmailDismiss) },
            title = { Text(stringResource(R.string.confirm_email_title)) },
            text = { Text(stringResource(R.string.confirm_email_body, state.email.trim())) },
            confirmButton = {
                TextButton(onClick = { onAction(SignUpAction.OnConfirmEmailDismiss) }) {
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
                hasAcceptedTerms = true,
            ),
            onAction = {},
        )
    }
}
