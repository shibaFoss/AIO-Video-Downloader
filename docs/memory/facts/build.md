Verified: 2026-12-01 — read from disk, plus one build run.
If this contradicts the code, the code wins. Fix this file.

# Build & toolchain

## Versions

| Thing | Value | Source |
|---|---|---|
| Gradle | **9.6.0** | `gradle/wrapper/gradle-wrapper.properties` |
| AGP | **9.5.3** | `gradle/libs.versions.toml` → `agp` |
| ObjectBox plugin | 5.4.2 | `libs.versions.toml` → `objectbox-db` |
| JDK target | 17 | `app/build.gradle.kts` `compileOptions` + `KotlinCompile` |
| compileSdk / targetSdk | 37 | `defaultConfig` |
| minSdk | 30 | `defaultConfig` |
| versionCode / versionName | 26 / `2026.09.02` | `defaultConfig` |
| namespace | `com.tubeaio` | `app/build.gradle.kts` |
| applicationId | `com.tubeaio.premium` | `defaultConfig` |
| NDK | `28.0.12916984 rc3` | `ndkVersion` |

ABIs: `x86`, `x86_64`, `armeabi-v7a`, `arm64-v8a`, with ABI splits **and** a universal APK.

**No Kotlin version is pinned** and no Kotlin Gradle plugin is applied — see open item 1 in
`docs/memory/INDEX.md`.

## Build features

- `viewBinding = true`, `buildConfig = true`. **DataBinding is off.**
- Core library desugaring is on (`coreLibraryDesugaring(libs.desugar.jdk.libs)`).
- Release: `isMinifyEnabled = true`, `isShrinkResources = true`, `optimization { packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**") }`.
- Debug: no minify, `IS_DEBUG_MODE_ON = true`.

## BuildConfig fields

Three `String` fields are generated from `local.properties`, each defaulting to `""`:

`TMDB_API_KEY` ← `tmdb.api.key`, `SIMKL_CLIENT_ID` ← `simkl.client.id`.
Plus `IS_DEBUG_MODE_ON` per build type.

`local.properties` is gitignored and must exist with `sdk.dir`. The SDK path in use is
`/home/shiba/all_files/works/android_sdk`.

## Commands

```bash
./gradlew :app:compileDebugJavaWithJavac --offline    # compile check — ~6s
```

`--offline` is used on every documented command. It was verified working; running **without**
it has not been tested here, so keep it.

There are no tests, no `lint` baseline, no `scripts/`, no CI (`.github/` is absent), and no
`README.md` or `LICENSE.md`. Verification is local and manual.

## Build state as of 2026-12-01: FAILING

`:app:compileDebugJavaWithJavac --offline` reports **BUILD FAILED**, and the error count
grows as files are ported in. Recorded by category, not by count — the counts rot:

| Category | Cause |
|---|---|
| `package com.nextgen does not exist` | 15 files do `import com.nextgen.R;`, but the namespace is `com.tubeaio` |
| `androidx.recyclerview.widget does not exist` | 3 files; `recyclerview` is not in the version catalog |
| `com.google.android.material.* does not exist` | 4 files; Material Components is not a dependency (removed deliberately — see open item 6 in `INDEX.md`) |
| `androidx.viewpager.widget does not exist` | `NonSwappableViewPager` |
| `dataRepo.downloads / dataRepo.userDetails does not exist` | `DownloaderUtils.java` imports two classes from a package not yet ported |
| `cannot find symbol` | Mostly cascading from the above |

Debug compiles far enough to run javac, so the toolchain itself is sound — the failures are
missing dependencies and an unfinished port, not a broken setup.

**Release is separately expected to fail**: the release `buildType` block passes
`"proguard-rules.pro"` to `proguardFiles(...)` and names a file that does not exist. Debug is
unaffected.

**Kotlin is not configured.** `./gradlew :app:tasks --offline` lists no `compileDebugKotlin`
task, the catalog pins no Kotlin version, and no build script applies
`org.jetbrains.kotlin.android`. The `JvmTarget` / `KotlinCompile` imports in
`app/build.gradle.kts` resolve — AGP puts those classes on the buildscript classpath — but
`tasks.withType<KotlinCompile>` matches nothing, so they are inert. There are **0 `.kt`
files**. The repo currently compiles Java only.

Note that `app/src/main/keepRules/rules.keep` is auto-collected by AGP and passed to R8 —
keep rules go there, not in a hand-written `proguard-rules.pro` (which does not exist here).

## Toolchain notes worth remembering

- Kotlin DSL only. No Groovy Gradle file anywhere.
- Version catalog `gradle/libs.versions.toml` is the single source of truth for versions.
- The catalog is sectioned with banner comments (`# ---- 1. Core ... ----`) and groups
  libraries to match; keep that shape when adding.
- `RepositoriesMode.FAIL_ON_PROJECT_REPOS` is set in `settings.gradle.kts` — repositories
  belong in `dependencyResolutionManagement`, never in a module `build.gradle.kts`.
