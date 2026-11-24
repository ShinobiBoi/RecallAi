package com.besha.recallai

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.usecase.ObserveOnboardingCompletedUseCase
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.User
import com.besha.recallai.core.testing.FakeAuthRepository
import com.besha.recallai.core.testing.FakeOnboardingRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private val user = User(id = "u1", email = "amira@example.com", name = "Amira")

    private fun viewModel(auth: FakeAuthRepository, onboarding: FakeOnboardingRepository) = MainViewModel(
        observeAuthState = ObserveAuthStateUseCase(auth),
        observeOnboardingCompleted = ObserveOnboardingCompletedUseCase(onboarding),
    )

    @Test
    fun `splash stays for the minimum time even when everything is already known`() = runTest {
        val auth = FakeAuthRepository()
        val viewModel = viewModel(auth, FakeOnboardingRepository(completed = true))

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS - 1)
        assertThat(viewModel.rootState.value).isEqualTo(RootState.Splash)

        advanceTimeBy(2)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = false))
    }

    @Test
    fun `splash waits for the session after the minimum time`() = runTest {
        val auth = FakeAuthRepository().apply { authState.value = AuthState.Loading }
        val viewModel = viewModel(auth, FakeOnboardingRepository())

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS * 3)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.Splash)

        auth.authState.value = AuthState.SignedIn(user)
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedIn)
    }

    @Test
    fun `first launch signed out shows onboarding, which turns off once completed`() = runTest {
        val onboarding = FakeOnboardingRepository(completed = false)
        val viewModel = viewModel(FakeAuthRepository(), onboarding)

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS + 1)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = true))

        onboarding.markOnboardingCompleted()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = false))
    }

    @Test
    fun `onboarding flag emitting the same value twice keeps the same state`() = runTest {
        val onboarding = FakeOnboardingRepository(completed = false)
        val viewModel = viewModel(FakeAuthRepository(), onboarding)
        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS + 1)
        runCurrent()

        onboarding.isOnboardingCompleted.value = false
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = true))
    }

    @Test
    fun `signed-in user skips onboarding even if it was never completed`() = runTest {
        val auth = FakeAuthRepository().apply { authState.value = AuthState.SignedIn(user) }
        val viewModel = viewModel(auth, FakeOnboardingRepository(completed = false))

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS + 1)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedIn)
    }
}
