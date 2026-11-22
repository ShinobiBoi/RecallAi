package com.besha.recallai.ui.feature.auth.signup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.R
import com.besha.recallai.core.domain.onFailure
import com.besha.recallai.core.domain.onSuccess
import com.besha.recallai.core.presentation.UiText
import com.besha.recallai.core.presentation.toUiText
import com.besha.recallai.domain.model.SignUpOutcome
import com.besha.recallai.domain.repository.AuthRepository
import com.besha.recallai.domain.validation.AuthValidator
import com.besha.recallai.ui.feature.auth.toUiText
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignUpViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SignUpState())
    val state: StateFlow<SignUpState> = _state.asStateFlow()

    private val eventChannel = Channel<SignUpEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: SignUpAction) {
        when (action) {
            is SignUpAction.OnNameChange -> _state.update { it.copy(name = action.name, nameError = null) }
            is SignUpAction.OnEmailChange -> _state.update { it.copy(email = action.email, emailError = null) }
            is SignUpAction.OnPasswordChange -> _state.update { it.copy(password = action.password, passwordError = null) }
            SignUpAction.OnTogglePasswordVisibility -> _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            is SignUpAction.OnTermsCheckedChange -> _state.update { it.copy(hasAcceptedTerms = action.checked, termsError = null) }
            SignUpAction.OnCreateAccountClick -> signUp()
            SignUpAction.OnConfirmEmailDismiss -> {
                _state.update { it.copy(showConfirmEmailDialog = false) }
                viewModelScope.launch { eventChannel.send(SignUpEvent.NavigateToSignIn) }
            }
            SignUpAction.OnSignInClick, SignUpAction.OnBackClick -> Unit // Handled by the Root (navigation).
        }
    }

    private fun signUp() {
        val current = _state.value
        if (current.isLoading) return

        val nameError = if (AuthValidator.isNameValid(current.name)) null else UiText.StringResource(R.string.error_name_empty)
        val emailError = AuthValidator.validateEmail(current.email)?.toUiText()
        val passwordError = AuthValidator.validateNewPassword(current.password)?.toUiText()
        val termsError = if (current.hasAcceptedTerms) null else UiText.StringResource(R.string.error_terms_required)
        if (nameError != null || emailError != null || passwordError != null || termsError != null) {
            _state.update {
                it.copy(nameError = nameError, emailError = emailError, passwordError = passwordError, termsError = termsError)
            }
            return
        }

        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            authRepository.signUp(current.name, current.email, current.password)
                .onSuccess { outcome ->
                    // SIGNED_IN: the session flow switches the app to the signed-in graph.
                    if (outcome == SignUpOutcome.CONFIRM_EMAIL) {
                        _state.update { it.copy(showConfirmEmailDialog = true) }
                    }
                }
                .onFailure { error -> eventChannel.send(SignUpEvent.Error(error.toUiText())) }
            _state.update { it.copy(isLoading = false) }
        }
    }
}
