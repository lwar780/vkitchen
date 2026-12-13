pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "vkitchen-obd"

include(":core")
include(":data")
include(":ui")
include(":app-phone")
include(":app-headunit")
include(":app-wear")

project(":app-phone").projectDir = file("apps/phone")
project(":app-headunit").projectDir = file("apps/headunit")
project(":app-wear").projectDir = file("apps/wear")
