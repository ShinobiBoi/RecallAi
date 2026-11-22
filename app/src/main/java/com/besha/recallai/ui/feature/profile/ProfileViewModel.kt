package com.besha.recallai.ui.feature.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.domain.onFailure
import com.besha.recallai.core.presentation.toUiText
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.repository.AuthRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val authRepository: AuthRepository,
) : ViewModel() {

    private val uiState = MutableStateFlow(ProfileState())

    val state: StateFlow<ProfileState> = combine(authRepository.authState, uiState) { auth, ui ->
        val user = (auth as? AuthState.SignedIn)?.user
        ui.copy(name = user?.name, email = user?.email.orEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileState())

    private val eventChannel = Channel<ProfileEvent>()
    val events = eventChannel.receiveAsFlow()

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.OnSignOutClick -> uiState.update { it.copy(showSignOutDialog = true) }
            ProfileAction.OnSignOutDismiss -> uiState.update { it.copy(showSignOutDialog = false) }
            ProfileAction.OnSignOutConfirm -> signOut()
        }
    }

    private fun signOut() {
        if (uiState.value.isSigningOut) return
        uiState.update { it.copy(showSignOutDialog = false, isSigningOut = true) }
        viewModelScope.launch {
            // On success the session flow switches the app back to the auth graph.
            authRepository.signOut()
                .onFailure { error -> eventChannel.send(ProfileEvent.Error(error.toUiText())) }
            uiState.update { it.copy(isSigningOut = false) }
        }
    }
}
