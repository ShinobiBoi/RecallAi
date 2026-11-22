package com.besha.recallai.ui.feature.profile

import com.besha.recallai.core.presentation.UiText

data class ProfileState(
    val name: String? = null,
    val email: String = "",
    val showSignOutDialog: Boolean = false,
    val isSigningOut: Boolean = false,
) {
    /** Avatar letter: first letter of the name, else of the email. */
    val initial: String
        get() = (name?.trim()?.firstOrNull() ?: email.firstOrNull())?.uppercase() ?: ""
}

sealed interface ProfileAction {
    data object OnSignOutClick : ProfileAction
    data object OnSignOutConfirm : ProfileAction
    data object OnSignOutDismiss : ProfileAction
}

sealed interface ProfileEvent {
    data class Error(val message: UiText) : ProfileEvent
}
