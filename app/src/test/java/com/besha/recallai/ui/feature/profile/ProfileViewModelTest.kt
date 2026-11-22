package com.besha.recallai.ui.feature.profile

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.besha.recallai.R
import com.besha.recallai.core.domain.DataError
import com.besha.recallai.core.domain.Result
import com.besha.recallai.core.presentation.UiText
import com.besha.recallai.domain.model.AuthState
import com.besha.recallai.domain.model.User
import com.besha.recallai.testutil.FakeAuthRepository
import com.besha.recallai.testutil.MainDispatcherExtension
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension

class ProfileViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeAuthRepository
    private lateinit var viewModel: ProfileViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeAuthRepository()
        repository.authState.value = AuthState.SignedIn(User(id = "u1", email = "amira@example.com", name = "amira"))
        viewModel = ProfileViewModel(repository)
    }

    @Test
    fun `state shows the signed-in user with an uppercase initial`() = runTest {
        viewModel.state.test {
            val state = expectMostRecentItem()
            assertThat(state.email).isEqualTo("amira@example.com")
            assertThat(state.initial).isEqualTo("A")
        }
    }

    @Test
    fun `initial falls back to email when there is no name`() {
        assertThat(ProfileState(name = null, email = "zed@example.com").initial).isEqualTo("Z")
        assertThat(ProfileState(name = "  ", email = "zed@example.com").initial).isEqualTo("Z")
    }

    @Test
    fun `sign out requires confirmation`() = runTest {
        viewModel.state.test {
            viewModel.onAction(ProfileAction.OnSignOutClick)
            assertThat(expectMostRecentItem().showSignOutDialog).isTrue()
            assertThat(repository.signOutCalls).isEqualTo(0)

            viewModel.onAction(ProfileAction.OnSignOutConfirm)
            assertThat(expectMostRecentItem().showSignOutDialog).isFalse()
            assertThat(repository.signOutCalls).isEqualTo(1)
        }
    }

    @Test
    fun `dismiss closes the dialog without signing out`() = runTest {
        viewModel.state.test {
            viewModel.onAction(ProfileAction.OnSignOutClick)
            viewModel.onAction(ProfileAction.OnSignOutDismiss)
            assertThat(expectMostRecentItem().showSignOutDialog).isFalse()
        }
        assertThat(repository.signOutCalls).isEqualTo(0)
    }

    @Test
    fun `failed sign out emits an error`() = runTest {
        repository.signOutResult = Result.Error(DataError.Network.NO_INTERNET)
        viewModel.events.test {
            viewModel.onAction(ProfileAction.OnSignOutConfirm)
            assertThat(awaitItem()).isEqualTo(ProfileEvent.Error(UiText.StringResource(R.string.error_no_internet)))
        }
    }
}
