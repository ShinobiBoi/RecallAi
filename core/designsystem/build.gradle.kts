plugins {
    alias(libs.plugins.recallai.android.library)
    alias(libs.plugins.recallai.android.compose)
}

dependencies {
    implementation(projects.core.domain)
    implementation(libs.androidx.lifecycle.runtime.compose)
}
