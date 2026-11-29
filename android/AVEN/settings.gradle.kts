enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        google()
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

rootProject.name = "AVEN"

include(":app")

// Core modules
include(":core:common")
include(":core:model")
include(":core:designsystem")
include(":core:ui")
include(":core:navigation")
include(":core:domain")
include(":core:data")
include(":core:network")
include(":core:database")
include(":core:datastore")

// Feature modules
include(":feature:auth")
include(":feature:onboarding")
include(":feature:home")
include(":feature:discovery")
include(":feature:community")
include(":feature:chat")
include(":feature:profile")
include(":feature:settings")
