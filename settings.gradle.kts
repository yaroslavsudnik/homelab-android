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

rootProject.name = "homelab-android-driver"

include(":app")

include(":core:model")
include(":core:common")
include(":core:navigation")
include(":core:designsystem")
include(":core:database")
include(":core:datastore")
include(":core:network")

include(":feature:connection")
include(":feature:dashboard")
include(":feature:chat")
