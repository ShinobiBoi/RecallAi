package com.besha.recallai.feature.profile.presentation

import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.designsystem.util.initialGrapheme

internal data class ProfileState(
    val name: String? = null,
    val email: String = "",
    val showSignOutDialog: Boolean = false,
    val isSigningOut: Boolean = false,
) {
    /**
     * Avatar letter: the first user-perceived character of the name, else of the email.
     * Taken as a whole grapheme so an emoji or accented letter is never cut in half.
     */
    val initial: String
        get() = (name?.trim()?.takeIf { it.isNotEmpty() } ?: email).initialGrapheme()
}

internal sealed interface ProfileAction {
    data object OnSignOutClick : ProfileAction
    data object OnSignOutConfirm : ProfileAction
    data object OnSignOutDismiss : ProfileAction
}

internal sealed interface ProfileEvent {
    data class Error(val message: UiText) : ProfileEvent
}
