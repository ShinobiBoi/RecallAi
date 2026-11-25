plugins {
    alias(libs.plugins.recallai.android.feature)
}

dependencies {
    // rememberLauncherForActivityResult for the system PDF picker.
    implementation(libs.androidx.activity.compose)
}
