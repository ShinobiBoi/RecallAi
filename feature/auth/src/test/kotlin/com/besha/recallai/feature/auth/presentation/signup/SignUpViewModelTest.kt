package com.besha.recallai.feature.auth.presentation.signup

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.SignUpOutcome
import com.besha.recallai.core.testing.FakeAuthRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.auth.R
import com.besha.recallai.feature.auth.domain.usecase.GetPasswordStrengthUseCase
import com.besha.recallai.feature.auth.domain.usecase.SignUpUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateEmailUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateNameUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidatePasswordUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

/*
 * Break vectors: every field invalid at once; terms unchecked; both sign-up outcomes; server
 * rejection keeping the form; process death (what must and must not come back).
 */
class SignUpViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeAuthRepository
    private lateinit var savedStateHandle: SavedStateHandle
    private lateinit var viewModel: SignUpViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeAuthRepository()
        savedStateHandle = SavedStateHandle()
        viewModel = newViewModel(savedStateHandle)
    }

    private fun newViewModel(handle: SavedStateHandle) = SignUpViewModel(
        savedStateHandle = handle,
        validateName = ValidateNameUseCase(),
        validateEmail = ValidateEmailUseCase(),
        validatePassword = ValidatePasswordUseCase(),
        getPasswordStrength = GetPasswordStrengthUseCase(),
        signUp = SignUpUseCase(repository),
    )

    private fun fillValidForm(acceptTerms: Boolean = true) {
        viewModel.onAction(SignUpAction.OnNameChange("Amira Hassan"))
        viewModel.onAction(SignUpAction.OnEmailChange("amira@example.com"))
        viewModel.onAction(SignUpAction.OnPasswordChange("recall2026!"))
        viewModel.onAction(SignUpAction.OnTermsCheckedChange(acceptTerms))
    }

    @Test
    fun `terms must be accepted before calling the repository`() {
        fillValidForm(acceptTerms = false)
        viewModel.onAction(SignUpAction.OnCreateAccountClick)

        assertThat(viewModel.state.value.termsError).isEqualTo(UiText.StringResource(R.string.error_terms_required))
        assertThat(repository.signUpCalls).isEmpty()
    }

    @Test
    fun `short password and blank name are rejected together`() {
        fillValidForm()
        viewModel.onAction(SignUpAction.OnNameChange("  "))
        viewModel.onAction(SignUpAction.OnPasswordChange("short"))
        viewModel.onAction(SignUpAction.OnCreateAccountClick)

        val state = viewModel.state.value
        assertThat(state.nameError).isEqualTo(UiText.StringResource(R.string.error_name_empty))
        assertThat(state.passwordError).isEqualTo(
            UiText.StringResource(R.string.error_password_too_short, arrayOf(8))
        )
        assertThat(repository.signUpCalls).isEmpty()
    }

    @Test
    fun `signed-in outcome shows no dialog and emits nothing`() = runTest {
        fillValidForm()
        viewModel.events.test {
            viewModel.onAction(SignUpAction.OnCreateAccountClick)
            expectNoEvents()
        }
        assertThat(repository.signUpCalls).containsExactly(
            Triple("Amira Hassan", "amira@example.com", "recall2026!")
        )
        assertThat(viewModel.state.value.showConfirmEmailDialog).isFalse()
        assertThat(viewModel.state.value.isLoading).isFalse()
    }

    @Test
    fun `confirm-email outcome shows the dialog, dismissing only hides it`() = runTest {
        repository.signUpResult = Result.Success(SignUpOutcome.CONFIRM_EMAIL)
        fillValidForm()

        viewModel.events.test {
            viewModel.onAction(SignUpAction.OnCreateAccountClick)
            assertThat(viewModel.state.value.showConfirmEmailDialog).isTrue()

            // Navigation to Sign in is the screen's own click callback, not an event.
            viewModel.onAction(SignUpAction.OnConfirmEmailDismiss)
            expectNoEvents()
        }
        assertThat(viewModel.state.value.showConfirmEmailDialog).isFalse()
    }

    @Test
    fun `taken email emits error and keeps the form`() = runTest {
        repository.signUpResult = Result.Error(AuthError.Rejected.EMAIL_TAKEN)
        fillValidForm()

        viewModel.events.test {
            viewModel.onAction(SignUpAction.OnCreateAccountClick)
            assertThat(awaitItem()).isEqualTo(SignUpEvent.Error(UiText.StringResource(R.string.error_email_taken)))
        }
        assertThat(viewModel.state.value.email).isEqualTo("amira@example.com")
    }

    @Test
    fun `strength follows the typed password and terms error clears on check`() {
        viewModel.onAction(SignUpAction.OnCreateAccountClick)
        viewModel.onAction(SignUpAction.OnPasswordChange("abcdefg1"))
        viewModel.onAction(SignUpAction.OnTermsCheckedChange(true))

        assertThat(viewModel.state.value.passwordStrength).isEqualTo(2)
        assertThat(viewModel.state.value.termsError).isNull()
    }

    @Test
    fun `after process death name, email and terms come back but the password does not`() {
        fillValidForm()

        val restored = newViewModel(SavedStateHandle(savedStateHandle.keys().associateWith { savedStateHandle.get<Any>(it) }))

        val state = restored.state.value
        assertThat(state.name).isEqualTo("Amira Hassan")
        assertThat(state.email).isEqualTo("amira@example.com")
        assertThat(state.hasAcceptedTerms).isTrue()
        assertThat(state.password).isEmpty()
    }
}
