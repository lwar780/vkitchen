pluginManagement {
    repositories {
        google()
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Mirrors Maven Central; avoids runner rate limits (HTTP 429) from repo.maven.apache.org.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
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
