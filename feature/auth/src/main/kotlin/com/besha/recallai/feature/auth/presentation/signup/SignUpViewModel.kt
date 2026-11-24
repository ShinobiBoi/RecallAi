package com.besha.recallai.feature.auth.presentation.signup

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.domain.util.onSuccess
import com.besha.recallai.core.model.SignUpOutcome
import com.besha.recallai.feature.auth.R
import com.besha.recallai.feature.auth.domain.PasswordCheck
import com.besha.recallai.feature.auth.domain.usecase.GetPasswordStrengthUseCase
import com.besha.recallai.feature.auth.domain.usecase.SignUpUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateEmailUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateNameUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidatePasswordUseCase
import com.besha.recallai.feature.auth.presentation.toUiText
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class SignUpViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val validateName: ValidateNameUseCase,
    private val validateEmail: ValidateEmailUseCase,
    private val validatePassword: ValidatePasswordUseCase,
    private val getPasswordStrength: GetPasswordStrengthUseCase,
    private val signUp: SignUpUseCase,
) : ViewModel() {

    // Name, email and the terms box survive process death. The password deliberately does not.
    private val _state = MutableStateFlow(
        SignUpState(
            name = savedStateHandle[KEY_NAME] ?: "",
            email = savedStateHandle[KEY_EMAIL] ?: "",
            hasAcceptedTerms = savedStateHandle[KEY_TERMS] ?: false,
        )
    )
    val state = _state.asStateFlow()

    private val _events = Channel<SignUpEvent>()
    val events = _events.receiveAsFlow()

    fun onAction(action: SignUpAction) {
        when (action) {
            is SignUpAction.OnNameChange -> {
                savedStateHandle[KEY_NAME] = action.name
                _state.update { it.copy(name = action.name, nameError = null) }
            }
            is SignUpAction.OnEmailChange -> {
                savedStateHandle[KEY_EMAIL] = action.email
                _state.update { it.copy(email = action.email, emailError = null) }
            }
            is SignUpAction.OnPasswordChange -> _state.update {
                it.copy(
                    password = action.password,
                    passwordStrength = getPasswordStrength(action.password),
                    passwordError = null,
                )
            }
            SignUpAction.OnTogglePasswordVisibility -> _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            is SignUpAction.OnTermsCheckedChange -> {
                savedStateHandle[KEY_TERMS] = action.checked
                _state.update { it.copy(hasAcceptedTerms = action.checked, termsError = null) }
            }
            SignUpAction.OnCreateAccountClick -> submit()
            SignUpAction.OnConfirmEmailDismiss -> _state.update { it.copy(showConfirmEmailDialog = false) }
        }
    }

    private fun submit() {
        val current = _state.value
        if (current.isLoading) return

        val nameError = (validateName(current.name) as? Result.Error)?.error?.toUiText()
        val emailError = (validateEmail(current.email) as? Result.Error)?.error?.toUiText()
        val passwordError = (validatePassword(current.password, PasswordCheck.NEW) as? Result.Error)?.error?.toUiText()
        val termsError = if (current.hasAcceptedTerms) null else UiText.StringResource(R.string.error_terms_required)
        if (nameError != null || emailError != null || passwordError != null || termsError != null) {
            _state.update {
                it.copy(nameError = nameError, emailError = emailError, passwordError = passwordError, termsError = termsError)
            }
            return
        }

        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            signUp(current.name, current.email, current.password)
                .onSuccess { outcome ->
                    // SIGNED_IN: the session flow switches the app to the signed-in graph.
                    if (outcome == SignUpOutcome.CONFIRM_EMAIL) {
                        _state.update { it.copy(showConfirmEmailDialog = true) }
                    }
                }
                .onFailure { error -> _events.send(SignUpEvent.Error(error.toUiText())) }
            _state.update { it.copy(isLoading = false) }
        }
    }

    private companion object {
        const val KEY_NAME = "name"
        const val KEY_EMAIL = "email"
        const val KEY_TERMS = "terms"
    }
}
