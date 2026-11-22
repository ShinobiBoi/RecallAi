package com.besha.recallai.ui.feature.auth.signin

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.besha.recallai.R
import com.besha.recallai.core.domain.DataError
import com.besha.recallai.core.domain.Result
import com.besha.recallai.core.presentation.UiText
import com.besha.recallai.testutil.FakeAuthRepository
import com.besha.recallai.testutil.MainDispatcherExtension
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class SignInViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeAuthRepository
    private lateinit var viewModel: SignInViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeAuthRepository()
        viewModel = SignInViewModel(repository)
    }

    private fun enter(email: String, password: String) {
        viewModel.onAction(SignInAction.OnEmailChange(email))
        viewModel.onAction(SignInAction.OnPasswordChange(password))
    }

    @Test
    fun `invalid input shows field errors and never calls the repository`() {
        enter(email = "amira@", password = "")
        viewModel.onAction(SignInAction.OnSignInClick)

        val state = viewModel.state.value
        assertThat(state.emailError).isEqualTo(UiText.StringResource(R.string.error_email_invalid))
        assertThat(state.passwordError).isEqualTo(UiText.StringResource(R.string.error_password_empty))
        assertThat(repository.signInCalls).isEmpty()
    }

    @Test
    fun `editing a field clears only that field's error`() {
        viewModel.onAction(SignInAction.OnSignInClick)
        viewModel.onAction(SignInAction.OnEmailChange("a"))

        assertThat(viewModel.state.value.emailError).isNull()
        assertThat(viewModel.state.value.passwordError).isNotNull()
    }

    @Test
    fun `success calls repository once and emits no error`() = runTest {
        enter(email = "amira@example.com", password = "secret123")

        viewModel.events.test {
            viewModel.onAction(SignInAction.OnSignInClick)
            expectNoEvents()
        }
        assertThat(repository.signInCalls).containsExactly("amira@example.com" to "secret123")
        assertThat(viewModel.state.value.isLoading).isFalse()
    }

    @Test
    fun `invalid credentials emit the matching error message`() = runTest {
        repository.signInResult = Result.Error(DataError.Auth.INVALID_CREDENTIALS)
        enter(email = "amira@example.com", password = "wrong")

        viewModel.events.test {
            viewModel.onAction(SignInAction.OnSignInClick)
            assertThat(awaitItem()).isEqualTo(
                SignInEvent.Error(UiText.StringResource(R.string.error_invalid_credentials))
            )
        }
        assertThat(viewModel.state.value.isLoading).isFalse()
    }

    @Test
    fun `double tap while loading sends a single request`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        enter(email = "amira@example.com", password = "secret123")

        viewModel.onAction(SignInAction.OnSignInClick)
        assertThat(viewModel.state.value.isLoading).isTrue()
        viewModel.onAction(SignInAction.OnSignInClick)
        gate.complete(Unit)

        assertThat(repository.signInCalls.size).isEqualTo(1)
        assertThat(viewModel.state.value.isLoading).isFalse()
    }

    @Test
    fun `toggle flips password visibility`() {
        viewModel.onAction(SignInAction.OnTogglePasswordVisibility)
        assertThat(viewModel.state.value.isPasswordVisible).isTrue()
        viewModel.onAction(SignInAction.OnTogglePasswordVisibility)
        assertThat(viewModel.state.value.isPasswordVisible).isFalse()
    }
}
