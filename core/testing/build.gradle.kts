// Shared test fakes and JUnit5 extensions. Only ever a testImplementation dependency.
plugins {
    alias(libs.plugins.recallai.jvm.library)
}

dependencies {
    api(projects.core.domain)
    api(platform(libs.junit5.bom))
    api(libs.junit5.api)
    api(libs.kotlinx.coroutines.test)
}
