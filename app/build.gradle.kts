plugins {
    alias(libs.plugins.recallai.android.application)
    alias(libs.plugins.recallai.android.compose)
    alias(libs.plugins.recallai.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.besha.recallai"

    defaultConfig {
        applicationId = "com.besha.recallai"
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
}

dependencies {
    // core:data is here only so Hilt sees its modules; app code talks to core:domain.
    implementation(projects.core.data)
    implementation(projects.core.domain)
    implementation(projects.core.designsystem)
    implementation(projects.feature.auth)
    implementation(projects.feature.onboarding)
    implementation(projects.feature.profile)
    implementation(projects.feature.library)
    implementation(projects.feature.detail)
    implementation(projects.feature.search)
    implementation(projects.feature.ask)
    implementation(projects.feature.viewer)
    implementation(projects.feature.collections)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)

    testImplementation(projects.core.testing)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
