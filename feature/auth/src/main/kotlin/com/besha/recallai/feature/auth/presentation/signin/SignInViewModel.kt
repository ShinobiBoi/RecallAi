package com.besha.recallai.feature.auth.presentation.signin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.feature.auth.domain.PasswordCheck
import com.besha.recallai.feature.auth.domain.usecase.SignInUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateEmailUseCase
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
internal class SignInViewModel @Inject constructor(
    private val validateEmail: ValidateEmailUseCase,
    private val validatePassword: ValidatePasswordUseCase,
    private val signIn: SignInUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(SignInState())
    val state = _state.asStateFlow()

    private val _events = Channel<SignInEvent>()
    val events = _events.receiveAsFlow()

    fun onAction(action: SignInAction) {
        when (action) {
            is SignInAction.OnEmailChange -> _state.update { it.copy(email = action.email, emailError = null) }
            is SignInAction.OnPasswordChange -> _state.update { it.copy(password = action.password, passwordError = null) }
            SignInAction.OnTogglePasswordVisibility -> _state.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            SignInAction.OnSignInClick -> submit()
        }
    }

    private fun submit() {
        val current = _state.value
        if (current.isLoading) return

        val emailError = (validateEmail(current.email) as? Result.Error)?.error
        val passwordError = (validatePassword(current.password, PasswordCheck.EXISTING) as? Result.Error)?.error
        if (emailError != null || passwordError != null) {
            _state.update {
                it.copy(emailError = emailError?.toUiText(), passwordError = passwordError?.toUiText())
            }
            return
        }

        _state.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            // Uses the values that were validated, even if the user edits the fields meanwhile.
            signIn(current.email, current.password)
                .onFailure { error -> _events.send(SignInEvent.Error(error.toUiText())) }
            _state.update { it.copy(isLoading = false) }
        }
    }
}
