package com.besha.recallai.data.onboarding

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import com.besha.recallai.domain.repository.OnboardingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

class DataStoreOnboardingRepository(
    private val dataStore: DataStore<Preferences>,
) : OnboardingRepository {

    override val isOnboardingCompleted: Flow<Boolean> = dataStore.data
        // A corrupt or unreadable file should only mean "show onboarding again", never a crash.
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { prefs -> prefs[ONBOARDING_COMPLETED] ?: false }
        .distinctUntilChanged()

    override suspend fun markOnboardingCompleted() {
        try {
            dataStore.edit { prefs -> prefs[ONBOARDING_COMPLETED] = true }
        } catch (_: IOException) {
            // Worst case the user sees onboarding once more on the next launch.
        }
    }

    private companion object {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    }
}
