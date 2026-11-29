package com.besha.recallai.feature.profile.presentation

import app.cash.turbine.test
import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isTrue
import com.besha.recallai.core.designsystem.util.UiText
import com.besha.recallai.core.domain.usecase.ObserveAuthStateUseCase
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.Result
import com.besha.recallai.core.model.AuthState
import com.besha.recallai.core.model.User
import com.besha.recallai.core.testing.FakeAuthRepository
import com.besha.recallai.core.testing.FakeChatRepository
import com.besha.recallai.core.testing.FakeCollectionRepository
import com.besha.recallai.core.testing.FakeDocumentRepository
import com.besha.recallai.core.testing.FakePdfRepository
import com.besha.recallai.core.testing.FakeSearchRepository
import com.besha.recallai.core.testing.MainDispatcherExtension
import com.besha.recallai.feature.profile.domain.usecase.SignOutUseCase
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.RegisterExtension
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource
import com.besha.recallai.core.designsystem.R as DesignSystemR

/*
 * Break vectors: names that start with a multi-unit character (emoji, skin tone, combining accent);
 * blank or missing name; sign out without confirmation; a failed sign-out.
 */
class ProfileViewModelTest {

    @JvmField
    @RegisterExtension
    val mainDispatcher = MainDispatcherExtension()

    private lateinit var repository: FakeAuthRepository
    private lateinit var documents: FakeDocumentRepository
    private lateinit var search: FakeSearchRepository
    private val chat = FakeChatRepository()
    private val collections = FakeCollectionRepository()
    private val pdfs = FakePdfRepository()
    private lateinit var viewModel: ProfileViewModel

    @BeforeEach
    fun setUp() {
        repository = FakeAuthRepository()
        documents = FakeDocumentRepository()
        search = FakeSearchRepository()
        repository.authState.value = AuthState.SignedIn(User(id = "u1", email = "amira@example.com", name = "amira"))
        viewModel = ProfileViewModel(ObserveAuthStateUseCase(repository), SignOutUseCase(repository, documents, search, chat, collections, pdfs))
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
        assertThat(ProfileState(name = null, email = "").initial).isEqualTo("")
    }

    @ParameterizedTest(name = "\"{0}\" -> \"{1}\"")
    @CsvSource(
        "'😀 Amira', '😀'",
        "'👍🏽 Amira', '👍🏽'",
        "'émile', 'É'",
        "'  ölgä', 'Ö'",
    )
    fun `initial is the whole first character, never half of it`(name: String, expected: String) {
        assertThat(ProfileState(name = name, email = "x@example.com").initial).isEqualTo(expected)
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
            assertThat(documents.clearLocalDataCalls).isEqualTo(1)
            assertThat(search.clearLocalDataCalls).isEqualTo(1)
            assertThat(chat.clearLocalDataCalls).isEqualTo(1)
            assertThat(collections.clearLocalDataCalls).isEqualTo(1)
            assertThat(pdfs.clearCacheCalls).isEqualTo(1)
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
            assertThat(awaitItem()).isEqualTo(
                ProfileEvent.Error(UiText.StringResource(DesignSystemR.string.error_no_internet))
            )
            // Still signed in, so the local library must survive.
            assertThat(documents.clearLocalDataCalls).isEqualTo(0)
            assertThat(search.clearLocalDataCalls).isEqualTo(0)
            assertThat(chat.clearLocalDataCalls).isEqualTo(0)
            assertThat(collections.clearLocalDataCalls).isEqualTo(0)
        }
    }
}
