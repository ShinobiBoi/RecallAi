package com.besha.recallai.ui.feature.onboarding

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isTrue
import com.besha.recallai.testutil.FakeOnboardingRepository
import com.besha.recallai.testutil.MainDispatcherExtension
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class OnboardingViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeOnboardingRepository
    private lateinit var viewModel: OnboardingViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeOnboardingRepository()
        viewModel = OnboardingViewModel(repository)
    }

    @Test
    fun `skip marks onboarding done and goes to sign in`() = runTest {
        viewModel.events.test {
            viewModel.onAction(OnboardingAction.OnSkipClick)
            assertThat(awaitItem()).isEqualTo(OnboardingEvent.NavigateToSignIn)
        }
        assertThat(repository.isOnboardingCompleted.value).isTrue()
    }

    @Test
    fun `get started marks onboarding done and goes to sign up`() = runTest {
        viewModel.events.test {
            viewModel.onAction(OnboardingAction.OnGetStartedClick)
            assertThat(awaitItem()).isEqualTo(OnboardingEvent.NavigateToSignUp)
        }
        assertThat(repository.isOnboardingCompleted.value).isTrue()
    }

    @Test
    fun `a second tap after finishing is ignored`() = runTest {
        viewModel.events.test {
            viewModel.onAction(OnboardingAction.OnGetStartedClick)
            viewModel.onAction(OnboardingAction.OnSkipClick)
            assertThat(awaitItem()).isEqualTo(OnboardingEvent.NavigateToSignUp)
            expectNoEvents()
        }
        assertThat(repository.markCalls).isEqualTo(1)
    }
}
