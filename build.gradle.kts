// Root build script for VKitchen OBD.
//
// All plugin and library versions live in gradle/libs.versions.toml. Modules apply the
// plugins they need; the root only declares them so the versions resolve once.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
}

// NOTE on the headunit-revived R8 override:
// headunit-revived adds `classpath("com.android.tools:r8:9.1.57")` to a legacy
// `buildscript` block to replace the R8 that AGP brings in. That project pins AGP
// through the same buildscript classpath, so the override participates in normal
// conflict resolution. Here AGP 8.13.2 is resolved through the plugins DSL, and its
// published Gradle metadata does not expose `com.android.tools:r8` as a classpath
// dependency, so forcing R8 onto the plugin classpath would be unsupported and could
// break dexing. The override is therefore omitted; if CI reports an R8/Kotlin 2.4
// metadata warning, revisit with a documented AGP-side mechanism instead.
