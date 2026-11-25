import com.android.build.api.dsl.ApplicationExtension
import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()

internal fun VersionCatalog.pluginId(alias: String): String = findPlugin(alias).get().get().pluginId

internal object RecallSdk {
    const val COMPILE = 36
    const val MIN = 24
    const val TARGET = 36
    val JAVA = JavaVersion.VERSION_17
}

/** ":feature:auth" → "com.besha.recallai.feature.auth" */
internal fun Project.defaultNamespace(): String =
    "com.besha.recallai" + path.replace(':', '.').replace('-', '_')

internal fun Project.configureAndroidApplication(extension: ApplicationExtension) = extension.apply {
    compileSdk = RecallSdk.COMPILE
    defaultConfig {
        minSdk = RecallSdk.MIN
        targetSdk = RecallSdk.TARGET
    }
    compileOptions {
        sourceCompatibility = RecallSdk.JAVA
        targetCompatibility = RecallSdk.JAVA
        // java.time on minSdk 24 (timestamps, "Yesterday" / weekday labels).
        isCoreLibraryDesugaringEnabled = true
    }
    dependencies { add("coreLibraryDesugaring", libs.lib("desugar-jdk-libs")) }
}

internal fun Project.configureAndroidLibrary(extension: LibraryExtension) = extension.apply {
    namespace = defaultNamespace()
    compileSdk = RecallSdk.COMPILE
    defaultConfig {
        minSdk = RecallSdk.MIN
    }
    compileOptions {
        sourceCompatibility = RecallSdk.JAVA
        targetCompatibility = RecallSdk.JAVA
        // java.time on minSdk 24 (timestamps, "Yesterday" / weekday labels).
        isCoreLibraryDesugaringEnabled = true
    }
    dependencies { add("coreLibraryDesugaring", libs.lib("desugar-jdk-libs")) }
}

/** JUnit5 + AssertK + Turbine + coroutines-test for every module's unit tests. */
internal fun Project.configureUnitTests() {
    tasks.withType<Test>().configureEach { useJUnitPlatform() }
    dependencies {
        add("testImplementation", platform(libs.lib("junit5-bom")))
        add("testImplementation", libs.lib("junit5-api"))
        add("testImplementation", libs.lib("junit5-params"))
        add("testRuntimeOnly", libs.lib("junit5-engine"))
        add("testRuntimeOnly", libs.lib("junit-platform-launcher"))
        add("testImplementation", libs.lib("assertk"))
        add("testImplementation", libs.lib("turbine"))
        add("testImplementation", libs.lib("kotlinx-coroutines-test"))
    }
}
