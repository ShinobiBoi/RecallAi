package com.besha.recallai.ui

import assertk.assertThat
import assertk.assertions.isEqualTo
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.model.User
import com.besha.recallai.testutil.FakeAuthRepository
import com.besha.recallai.testutil.FakeOnboardingRepository
import com.besha.recallai.testutil.MainDispatcherExtension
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

    @Test
    fun `splash stays for the minimum time even when everything is already known`() = runTest {
        val auth = FakeAuthRepository()
        val viewModel = MainViewModel(auth, FakeOnboardingRepository(completed = true))

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS - 1)
        assertThat(viewModel.rootState.value).isEqualTo(RootState.Splash)

        advanceTimeBy(2)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = false))
    }

    @Test
    fun `splash waits for the session after the minimum time`() = runTest {
        val auth = FakeAuthRepository().apply { authState.value = AuthState.Loading }
        val viewModel = MainViewModel(auth, FakeOnboardingRepository())

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS * 3)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.Splash)

        auth.authState.value = AuthState.SignedIn(user)
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedIn)
    }

    @Test
    fun `first launch signed out shows onboarding, which turns off once completed`() = runTest {
        val onboarding = FakeOnboardingRepository(completed = false)
        val viewModel = MainViewModel(FakeAuthRepository(), onboarding)

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS + 1)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = true))

        onboarding.markOnboardingCompleted()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedOut(showOnboarding = false))
    }

    @Test
    fun `signed-in user skips onboarding even if it was never completed`() = runTest {
        val auth = FakeAuthRepository().apply { authState.value = AuthState.SignedIn(user) }
        val viewModel = MainViewModel(auth, FakeOnboardingRepository(completed = false))

        advanceTimeBy(MainViewModel.MIN_SPLASH_MILLIS + 1)
        runCurrent()
        assertThat(viewModel.rootState.value).isEqualTo(RootState.SignedIn)
    }
}
