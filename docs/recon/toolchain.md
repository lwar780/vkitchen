# Android/Kotlin toolchain recon: kitchen

Recorded 2026-12-13 on macOS 26.7.3 (Darwin, aarch64). Probes were read-only. The only file written is this one. No sibling project was modified and no build was run.

Current state of `kitchen/`: it holds only `raw/esp32-1.md`, an unrelated ESP32 car-diagnostics note. There is no Gradle or Android project yet.

## 1. Installed toolchain (measured)

| Item | Value | Status |
|---|---|---|
| JDK on PATH (`java -version`) | OpenJDK 17.0.18 (Homebrew build 17.0.18+0) | OK |
| `JAVA_HOME` | `/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home` | OK |
| Other JDK installed | openjdk@21 21.0.10 (brew) | present, unused |
| Gradle wrapper (sibling) | 8.14.4, launcher JVM 17.0.18, Kotlin DSL 2.0.21, Groovy 3.0.25, Ant 1.10.15 | OK |
| Gradle distributions cached | `gradle-8.14.4-bin`, `gradle-9.3.1-bin` in `~/.gradle/wrapper/dists` | OK |
| System `gradle` on PATH | not installed | not needed if wrapper is used |
| `ANDROID_HOME` | `/Users/aaykumar/Library/Android/sdk` | **BROKEN: directory does not exist** |
| Real SDK root | `/opt/homebrew/share/android-commandlinetools` | OK (sibling `local.properties` points here) |
| Platforms | `android-34` (rev 3), `android-36` (rev 2) | OK for compileSdk 36 and 34 |
| Build-tools | `35.0.0`, `36.0.0` | OK |
| NDK | `29.0.14206865` | OK |
| CMake | `3.22.1` | OK |
| cmdline-tools | `latest` (sdkmanager and avdmanager on PATH via `/opt/homebrew/bin`) | OK |
| platform-tools | 37.0.1 (adb 1.0.41, build 37.0.1-15733141) | OK, but not on PATH |
| `adb` on PATH | not found | **BLOCKER for install/run** |
| Emulator package | not installed (`emulator` absent from SDK root) | **missing** |
| AVDs | none (`~/.android/avd` absent) | **missing** |
| SDK licenses | `licenses/android-sdk-license` present | OK |
| Git | 2.50.1 (Apple Git-155) | OK |

### Devices and emulators

`adb devices` returned an empty list. No physical device is attached and no emulator is running or defined. Only platform-tools is installed, so no emulator can run yet. Running `adb` once started the adb server daemon as a side effect.

## 2. Sibling project facts (`../headunit-revived`)

These come from the files, not from the memory note. The memory note is stale (see below).

- `gradle/wrapper/gradle-wrapper.properties`: `distributionUrl=https\://services.gradle.org/distributions/gradle-8.14.4-bin.zip`, `validateDistributionUrl=true`.
- `gradle/libs.versions.toml`: **does not exist**. Versions are inline in the build files.
- `build.gradle.kts` (root) buildscript classpaths:
  - `com.android.tools:r8:9.1.57`. The comment says AGP 8.13's bundled R8 cannot read Kotlin 2.4 metadata, so this override is required.
  - `com.android.tools.build:gradle:8.13.2` (AGP)
  - `org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.20` (Kotlin)
- `settings.gradle.kts`: `include(":app", ":contract")`, rootProject `open-headunit`. `RepositoriesMode.FAIL_ON_PROJECT_REPOS`. Repos: google, mavenCentral, jitpack.
- `app/build.gradle.kts`:
  - `compileSdk = 36`, `targetSdk = 36`, `minSdk` defaults to 16 and is overridable with `-PminSdkOverride`. A flavor sets `minSdk = 21` (line 135).
  - `ndkVersion = "29.0.14206865"`, with a CMake block.
  - `applicationId = "com.andrerinas.headunitrevived"`.
  - Source/target and jvmTarget are all `1.8`.
  - Flavor dimensions: `distribution`, `features`.
- `contract/build.gradle.kts`: `compileSdk = 34`, `targetSdk = 34`, `minSdk = 16`, Java 1.8. This is lower than the app module's 36.
- Compose and Wear: **none.** A grep of `*.kts`, `*.toml`, `*.gradle` and `*.properties` for `compose` or `wear` returned nothing. The sibling has no Compose BOM and no Wear Compose.
- `gradle.properties`: `android.useAndroidX=true`, `android.enableJetifier=false`, `kotlin.code.style=official`, `org.gradle.jvmargs=-Xmx4096m`, `org.gradle.caching=true`, `android.ndk.suppressMinSdkVersionError=21`.
- `local.properties`: `sdk.dir=/opt/homebrew/share/android-commandlinetools`.
- `project.properties`: legacy Ant file with `target=android-23`. Gradle ignores it.
- `keystore.jkc` at the repo root is a 0-byte file, so release signing is not configured.

### Stale memory note (do not trust)

The Understory overview lists "Kotlin 1.9.22, NDK 27, AGP 8.13.2, flavors minSdk 21/16, target SDK 36". The build files contradict it on Kotlin (actual 2.4.20) and NDK (actual 29.0.14206865). Trust the build files.

## 3. Latest stable releases (checked 2026-12-13)

Source: Google Maven `maven-metadata.xml` files, fetched 2026-12-13: `https://dl.google.com/dl/android/maven2/androidx/compose/compose-bom/maven-metadata.xml`, `.../androidx/wear/compose/compose-material3/maven-metadata.xml`, `.../androidx/wear/compose/compose-foundation/maven-metadata.xml`, `.../com/android/tools/build/gradle/maven-metadata.xml`, and `https://repo1.maven.org/maven2/org/jetbrains/kotlin/kotlin-gradle-plugin/maven-metadata.xml`. Pre-release tags are excluded. No build was run, so compatibility between these pins is not verified.

| Component | Newest stable | Notes |
|---|---|---|
| AGP | 9.5.3 (9.5.1, 9.5.2, 9.5.3) | AGP 9 is a separate migration. Not tested here. |
| Kotlin Gradle plugin | 2.5.0 (2.4.20, 2.4.21, 2.5.0) | Not tested with AGP 8.13.2 |
| Compose BOM | 2026.12.00 (2026.09.00, 2026.11.01, 2026.12.00) | Compatibility with AGP 8.13.2 and compileSdk 36 is not verified |
| Wear Compose material3 | 1.7.2 (1.7.0, 1.7.1, 1.7.2) | Not in the Compose BOM. Latest overall is `1.8.0-alpha05`, which is alpha only. |
| Wear Compose foundation | 1.7.2 | Same as material3 |
| Gradle | 9.9.4 (current stable, per services.gradle.org) | Requires AGP 9.x line |

## 4. Recommended pins for the new project

Reuse the sibling where it is compatible. The sibling's AGP 8.13.2 + Kotlin 2.4.20 + Gradle 8.14.4 combination is proven and needs no network-only upgrade.

| Setting | Recommended | Why |
|---|---|---|
| Gradle wrapper | **8.14.4** | Same as sibling, already cached, runs on the installed JDK 17 |
| JDK for Gradle and toolchain | **17** (`JAVA_HOME` already set) | Matches the installed JDK and the Gradle daemon. Do not use JDK 21 here. |
| AGP | **8.13.2** | Same as sibling. Needs Gradle 8.13+, satisfied by 8.14.4. |
| Kotlin | **2.4.20** | Same as sibling. Compose compiler plugin must use the same version. |
| R8 override | **`com.android.tools:r8:9.1.57`** classpath | Required by the sibling comment for Kotlin 2.4 metadata with AGP 8.13. Copy it. |
| Compose compiler | `org.jetbrains.kotlin.plugin.compose` **2.4.20** | Compose compiler ships with Kotlin 2.x as a plugin |
| Compose BOM | **2026.12.00** | Newest stable |
| Wear Compose | `androidx.wear.compose:compose-material3:1.7.2` | Newest stable. Not in the BOM. Add it only if the app is Wear OS. |
| compileSdk | **36** | Platform 36 is installed. The sibling app uses 36. |
| targetSdk | **36** | Same as sibling app |
| minSdk | **25** for Wear Compose (verified: `compose-material3` 1.7.2 AAR manifest declares `minSdkVersion="25"`; AndroidX source sets `minSdk { version = release(25) }` for both `wear/compose/compose-material3` and `wear/compose/compose-foundation`). Any minSdk of 25 or higher satisfies the library; raise it only to drop older devices. Use 21 only for a non-Wear Compose app. The sibling's playstore flavor uses 21, which does not apply here. | |
| Java/Kotlin target | **17** via `kotlin { jvmToolchain(17) }` | The sibling uses 1.8 only because of its minSdk 16 constraint. The new project does not need that. |
| buildToolsVersion | **36.0.0** if pinned | Installed. 35.0.0 is also present. |
| NDK / CMake | **29.0.14206865 / 3.22.1**, only if native code is added | Both installed. Skip otherwise. |

Upgrade paths (not recommended yet, not tested): Gradle 9.x with AGP 9.5.x and Kotlin 2.5.0. AGP 9 changes Kotlin integration and requires a migration. Do it as a separate task after the baseline builds.

## 5. Blockers and exact remediation

### B1. `ANDROID_HOME` points at a missing directory (blocker for `sdk.dir` and tools)

Fix by exporting the real SDK root in the shell profile (`~/.zshrc`):

```sh
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
export ANDROID_SDK_ROOT="$ANDROID_HOME"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
```

Then reopen the shell and run `echo $ANDROID_HOME && adb version`.

### B2. `adb` is not on PATH (blocker for device install and run)

Fixed by the `PATH` line in B1. Until then, use `/opt/homebrew/share/android-commandlinetools/platform-tools/adb`.

### B3. Each new Android project needs its own `local.properties`

The new project has no `local.properties`. Create it in the project root. This file is git-ignored in the sibling, so keep it out of version control:

```sh
echo "sdk.dir=/opt/homebrew/share/android-commandlinetools" > <new-project>/local.properties
```

### B4. No Gradle wrapper in the new project

`gradle` is not on PATH, so the wrapper must come from somewhere. Copy the sibling's wrapper, which is already pinned to 8.14.4 and cached:

```sh
cp -R ../headunit-revived/gradle ../headunit-revived/gradlew ../headunit-revived/gradlew.bat <new-project>/
```

Alternatively, install Gradle with `brew install gradle` and run `gradle wrapper --gradle-version 8.14.4`.

### B5. No emulator, no system image, no AVD (no device to test on)

Device and emulator availability today: **none**. No device is attached and no emulator is installed or defined.

To get a test target, install the emulator and an API 36.1 Google Play image. Apple Silicon needs `arm64-v8a`:

```sh
export ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
sdkmanager --sdk_root="$ANDROID_HOME" --install "emulator" "system-images;android-36.1;google_apis_playstore;arm64-v8a"
avdmanager create avd -n kitchen_api361 -k "system-images;android-36.1;google_apis_playstore;arm64-v8a" -d "pixel_8"
"$ANDROID_HOME/emulator/emulator" -avd kitchen_api361
```

For Wear OS, use the wear image instead, which is also present in the SDK listing: `system-images;android-36.1;android-wear-signed;arm64-v8a`.

If sdkmanager asks for licenses, run `sdkmanager --licenses`.

### B6. Sibling docs are stale (not a build blocker)

The memory note says Kotlin 1.9.22 and NDK 27. Fix that note, not the sibling. Do not edit the sibling.

## 6. Commands run

| # | Command | Result |
|---|---|---|
| 1 | `java -version` | OpenJDK 17.0.18 |
| 2 | `echo $ANDROID_HOME` | `/Users/aaykumar/Library/Android/sdk` |
| 3 | `ls ~/Library/Android/sdk/{platforms,build-tools,cmdline-tools}` | Path does not exist |
| 4 | `adb devices` | `adb: command not found` (PATH). Later run from the SDK path: no devices attached. |
| 5 | `git --version` | git 2.50.1 |
| 6 | `cat gradle/wrapper/gradle-wrapper.properties` (sibling) | Gradle 8.14.4 |
| 7 | `ls gradle/libs.versions.toml` (sibling) | Not present |
| 8 | `cat build.gradle.kts`, `settings.gradle.kts`, `local.properties`, `project.properties`, `gradle.properties` (sibling) | Read as summarized in section 2 |
| 9 | `grep` of `app/build.gradle.kts` and `contract/build.gradle.kts` (sibling) | Read as summarized in section 2 |
| 10 | `grep -rIl compose\|wear` over build files (sibling) | No matches |
| 11 | `ls /opt/homebrew/share/android-commandlinetools/*` | build-tools 35.0.0 and 36.0.0; platforms android-34 and android-36; ndk 29.0.14206865; cmake 3.22.1; platform-tools 37.0.1 |
| 12 | `$SDK/platform-tools/adb version`, `adb devices` | adb 1.0.41; no devices |
| 13 | `sdkmanager --list_installed` | Lists build-tools 35.0.0 and 36.0.0, cmake 3.22.1, ndk 29.0.14206865, platform-tools 37.0.1, platforms android-34 and android-36 |
| 14 | `sdkmanager --list` (grep for emulator and API 36 images) | Emulator 37.3.10 available, not installed. API 36 and 36.1 images listed, none installed. |
| 15 | `timeout 120 ./gradlew --version` (sibling) | Gradle 8.14.4, launcher JVM 17.0.18, exit 0 |
| 16 | `curl` Maven metadata (AGP, Compose BOM, Wear, Kotlin) and services.gradle.org/versions/current | Stable versions as listed in section 3 |
| 17 | `which gradle`; `ls ~/.gradle/wrapper/dists` | No system gradle; 8.14.4 and 9.3.1 cached |
| 18 | `/usr/libexec/java_home -V` | Reports no runtime. Brew JDKs are present but not registered with macOS. Not a blocker: JAVA_HOME is set. |

## 7. Not verified

- No build was run in either project. Whether AGP 8.13.2, Kotlin 2.4.20, the r8 override, Compose BOM 2026.12.00 and compileSdk 36 resolve together is unverified. The sibling build proves the first four together and not the BOM.
- AGP 9 and Gradle 9 requirements were not verified against release notes.
- Wear Compose minSdk 25 is verified from the AAR manifest and AndroidX source (see section 4). The Compose UI minSdk 21 figure for a non-Wear app is from memory and not re-verified.
