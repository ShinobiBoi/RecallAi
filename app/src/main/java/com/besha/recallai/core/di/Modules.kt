package com.besha.recallai.core.di

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.besha.recallai.BuildConfig
import com.besha.recallai.data.auth.SupabaseAuthRepository
import com.besha.recallai.data.onboarding.DataStoreOnboardingRepository
import com.besha.recallai.data.remote.SupabaseClientFactory
import com.besha.recallai.domain.repository.AuthRepository
import com.besha.recallai.domain.repository.OnboardingRepository
import com.besha.recallai.ui.MainViewModel
import com.besha.recallai.ui.feature.auth.signin.SignInViewModel
import com.besha.recallai.ui.feature.auth.signup.SignUpViewModel
import com.besha.recallai.ui.feature.onboarding.OnboardingViewModel
import com.besha.recallai.ui.feature.profile.ProfileViewModel
import io.github.jan.supabase.SupabaseClient
import org.koin.android.ext.koin.androidContext
import org.koin.core.module.dsl.bind
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

val dataModule = module {
    single<SupabaseClient> {
        SupabaseClientFactory.create(
            url = BuildConfig.SUPABASE_URL,
            publishableKey = BuildConfig.SUPABASE_PUBLISHABLE_KEY,
        )
    }
    singleOf(::SupabaseAuthRepository) { bind<AuthRepository>() }

    single<DataStore<Preferences>> {
        PreferenceDataStoreFactory.create { androidContext().preferencesDataStoreFile("app_preferences") }
    }
    singleOf(::DataStoreOnboardingRepository) { bind<OnboardingRepository>() }
}

val presentationModule = module {
    viewModelOf(::MainViewModel)
    viewModelOf(::SignInViewModel)
    viewModelOf(::SignUpViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::OnboardingViewModel)
}

val appModules = listOf(dataModule, presentationModule)
