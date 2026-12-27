pluginManagement {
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
        maven("https://jitpack.io")
    }
}

rootProject.name = "ARYA-AI"

// 20-Module Clean Architecture Layout
include(":app")
include(":core")
include(":security")
include(":ai")
include(":voice")
include(":memory")
include(":conversation")
include(":automation")
include(":android-control")
include(":accessibility")
include(":plugins")
include(":scheduler")
include(":news")
include(":files")
include(":media")
include(":settings")
include(":voice-studio")
include(":teach-arya")
include(":ui")
include(":testing")
