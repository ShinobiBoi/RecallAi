package com.besha.recallai.feature.profile.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.besha.recallai.core.designsystem.util.toUiText
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.util.onFailure
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.feature.profile.domain.usecase.SignOutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
internal class ProfileViewModel @Inject constructor(
    observeAuthState: ObserveAuthStateUseCase,
    private val signOut: SignOutUseCase,
) : ViewModel() {

    private val uiState = MutableStateFlow(ProfileState())

    val state: StateFlow<ProfileState> = combine(observeAuthState(), uiState) { auth, ui ->
        val user = (auth as? AuthState.SignedIn)?.user
        ui.copy(name = user?.name, email = user?.email.orEmpty())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileState())

    private val _events = Channel<ProfileEvent>()
    val events = _events.receiveAsFlow()

    fun onAction(action: ProfileAction) {
        when (action) {
            ProfileAction.OnSignOutClick -> uiState.update { it.copy(showSignOutDialog = true) }
            ProfileAction.OnSignOutDismiss -> uiState.update { it.copy(showSignOutDialog = false) }
            ProfileAction.OnSignOutConfirm -> confirmSignOut()
        }
    }

    private fun confirmSignOut() {
        if (uiState.value.isSigningOut) return
        uiState.update { it.copy(showSignOutDialog = false, isSigningOut = true) }
        viewModelScope.launch {
            // On success the session flow switches the app back to the signed-out surface.
            signOut()
                .onFailure { error -> _events.send(ProfileEvent.Error(error.toUiText())) }
            uiState.update { it.copy(isSigningOut = false) }
        }
    }
}
