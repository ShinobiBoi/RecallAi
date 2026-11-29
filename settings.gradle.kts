pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "RecallAi"
include(":app")
include(":core:model", ":core:domain", ":core:data", ":core:designsystem", ":core:testing")
include(":feature:auth", ":feature:onboarding", ":feature:profile", ":feature:library", ":feature:detail", ":feature:search", ":feature:ask", ":feature:viewer", ":feature:collections")
