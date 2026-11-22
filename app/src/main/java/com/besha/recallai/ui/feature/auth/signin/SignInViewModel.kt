package com.besha.recallai.ui.feature.auth.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.domain.onFailure
import com.besha.recallai.core.presentation.toUiText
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

class SignInViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(SignInState())
    val state: StateFlow<SignInState> = _state.asStateFlow()

    private val eventChannel = Channel<SignInEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: SignInAction) {
        when (action) {
            is SignInAction.OnEmailChange -> _state.update { it.copy(email = action.email, emailError = null) }
            is SignInAction.OnPasswordChange -> _state.update { it.copy(password = action.password, passwordError = null) }
            SignInAction.OnTogglePasswordVisibility -> _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            SignInAction.OnSignInClick -> signIn()
            SignInAction.OnCreateAccountClick -> Unit // Handled by the Root (navigation).
        }
    }

    private fun signIn() {
        val current = _state.value
        if (current.isLoading) return

        val emailError = AuthValidator.validateEmail(current.email)
        val passwordError = AuthValidator.validateExistingPassword(current.password)
        if (emailError != null || passwordError != null) {
            _state.update {
                it.copy(emailError = emailError?.toUiText(), passwordError = passwordError?.toUiText())
            }
            return
        }

        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            // On success the session flow flips the app to the signed-in graph; nothing to emit here.
            authRepository.signIn(current.email, current.password)
                .onFailure { error -> eventChannel.send(SignInEvent.Error(error.toUiText())) }
            _state.update { it.copy(isLoading = false) }
        }
    }
}
