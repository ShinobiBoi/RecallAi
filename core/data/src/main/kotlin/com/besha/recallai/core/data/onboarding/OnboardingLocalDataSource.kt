package com.besha.recallai.core.data.onboarding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.besha.recallai.core.domain.util.DataError
import com.besha.recallai.core.domain.util.EmptyResult
import com.besha.recallai.core.domain.util.Result
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject

/** The "onboarding seen" flag in the app preferences DataStore. */
internal class OnboardingLocalDataSource @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) {
    val isCompleted: Flow<Boolean> = dataStore.data
        // A corrupt or unreadable file should only mean "show onboarding again", never a crash.
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[ONBOARDING_COMPLETED] ?: false }
        .distinctUntilChanged()

    suspend fun markCompleted(): EmptyResult<DataError.Local> =
        try {
            dataStore.edit { prefs -> prefs[ONBOARDING_COMPLETED] = true }
            Result.Success(Unit)
        } catch (e: IOException) {
            Result.Error(e.toLocalError())
        }

    private fun IOException.toLocalError(): DataError.Local {
        val text = message.orEmpty()
        return if ("ENOSPC" in text || "No space left" in text) DataError.Local.DISK_FULL else DataError.Local.UNKNOWN
    }

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
