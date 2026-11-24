package com.besha.recallai.feature.auth.presentation.signin

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.containsExactly
import assertk.assertions.isEmpty
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.util.AuthError
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.testing.FakeAuthRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.auth.R
import com.besha.recallai.feature.auth.domain.usecase.SignInUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidateEmailUseCase
import com.besha.recallai.feature.auth.domain.usecase.ValidatePasswordUseCase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: invalid input reaching the server; stale errors after editing; double submit;
 * the result landing after the user edited the form; each error family (rejected vs network)
 * mapping to the right message.
 */
class SignInViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeAuthRepository
    private lateinit var viewModel: SignInViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeAuthRepository()
        viewModel = SignInViewModel(
            validateEmail = ValidateEmailUseCase(),
            validatePassword = ValidatePasswordUseCase(),
            signIn = SignInUseCase(repository),
        )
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
        repository.signInResult = Result.Error(AuthError.Rejected.INVALID_CREDENTIALS)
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
    fun `network failure uses the shared data error message`() = runTest {
        repository.signInResult = Result.Error(AuthError.Network(DataError.Network.TOO_MANY_REQUESTS))
        enter(email = "amira@example.com", password = "secret123")

        viewModel.events.test {
            viewModel.onAction(SignInAction.OnSignInClick)
            assertThat(awaitItem()).isEqualTo(
                SignInEvent.Error(UiText.StringResource(DesignSystemR.string.error_rate_limited))
            )
        }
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
    fun `editing the email while the request runs keeps the edit and sends the submitted value`() = runTest {
        val gate = CompletableDeferred<Unit>()
        repository.gate = gate
        enter(email = "amira@example.com", password = "secret123")

        viewModel.onAction(SignInAction.OnSignInClick)
        viewModel.onAction(SignInAction.OnEmailChange("other@example.com"))
        gate.complete(Unit)

        assertThat(repository.signInCalls).containsExactly("amira@example.com" to "secret123")
        assertThat(viewModel.state.value.email).isEqualTo("other@example.com")
    }

    @Test
    fun `toggle flips password visibility`() {
        viewModel.onAction(SignInAction.OnTogglePasswordVisibility)
        assertThat(viewModel.state.value.isPasswordVisible).isTrue()
        viewModel.onAction(SignInAction.OnTogglePasswordVisibility)
        assertThat(viewModel.state.value.isPasswordVisible).isFalse()
    }
}
