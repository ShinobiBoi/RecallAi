import java.util.Properties

plugins {
    alias(libs.plugins.recallai.android.library)
    alias(libs.plugins.recallai.hilt)
    alias(libs.plugins.kotlin.serialization)
}

// Supabase URL + publishable key live in local.properties (gitignored), never in tracked files.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun requireLocalProperty(name: String): String =
    localProperties.getProperty(name)?.takeIf { it.isNotBlank() }
        ?: throw GradleException("Missing '$name' in local.properties. See CLAUDE.md (Secrets).")

android {
    defaultConfig {
        buildConfigField("String", "SUPABASE_URL", "\"${requireLocalProperty("SUPABASE_URL")}\"")
        buildConfigField(
            "String",
            "SUPABASE_PUBLISHABLE_KEY",
            "\"${requireLocalProperty("SUPABASE_PUBLISHABLE_KEY")}\"",
        )
    }
    buildFeatures {
        buildConfig = true
    }
}

dependencies {
    implementation(projects.core.domain)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.realtime)
    implementation(libs.supabase.functions)
    implementation(libs.pdfbox.android)
    implementation(libs.ktor.client.okhttp)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(projects.core.testing)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
