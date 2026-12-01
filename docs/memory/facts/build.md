Verified: 2026-12-01 — read from disk, plus runs of the compile check and of Gradle's
dependency reports. If this contradicts the code, the code wins. Fix this file.

# Build & toolchain

## Versions

| Thing | Value | Source |
|---|---|---|
| Gradle | **9.9.3** | `gradle/wrapper/gradle-wrapper.properties` |
| AGP | **9.5.3** | `gradle/libs.versions.toml` → `agp` |
| ObjectBox plugin | 5.4.2 | `libs.versions.toml` → `objectbox-db` |
| Kotlin Gradle plugin | **2.2.10, transitive** — not in the catalog | `./gradlew buildEnvironment --offline` shows AGP → `kotlin-gradle-plugin:2.2.10` |
| JDK for compiled code | 17 | `compileOptions` + `tasks.withType<KotlinCompile> { jvmTarget }` |
| Gradle daemon JVM | 25 (Android Studio JBR) | `gradle/gradle-daemon-jvm.properties` → `toolchainVersion=25` |
| compileSdk / targetSdk | 37 — `compileSdk { version = release(37) }` | `app/build.gradle.kts` |
| minSdk | 30 | `defaultConfig` |
| versionCode / versionName | 26 / `2026.09.02` | `defaultConfig` |
| namespace | `com.tubeaio` | `app/build.gradle.kts` |
| applicationId | `com.tubeaio.premium` | `defaultConfig` |
| NDK | `28.0.12916984 rc3` | `ndkVersion` |

ABIs: `x86`, `x86_64`, `armeabi-v7a`, `arm64-v8a`, declared **twice** — `ndk.abiFilters`
and a `splits.abi` block with `isUniversalApk = true`.

## Build state as of 2026-12-01: PASSING

```bash
./gradlew :app:compileDebugJavaWithJavac --offline    # BUILD SUCCESSFUL in ~11s
```

The port compiles. Treat this as a **regression check now**, not a progress meter: any new
failure is a regression, not "more of the unfinished port".

Two non-fatal notices appear on every run:

- `StylizedToastView.java uses or overrides a deprecated API`.
- Gradle's "Deprecated Gradle features were used … incompatible with Gradle 10" banner.

### Closed error categories — recorded so they are not reopened

The build failed by category until 2026-12-01; every category is now closed:

| Category | How it closed |
|---|---|
| `package com.nextgen does not exist` (15 files) | All files now `import com.tubeaio.R;` — **0 matches** for the old import |
| `androidx.recyclerview.widget does not exist` | `androidx-recyclerview = 1.4.0` added to the catalog and `implementation(libs.androidx.recyclerview)` — used by 3 files in `views/customs/` |
| `com.google.android.material.* does not exist` (4 files) | Usages **stripped** from the ported files; Material is still **not** a dependency. See `traps.md` trap 2 |
| `androidx.viewpager.widget does not exist` | Resolves transitively: `androidx.viewpager:viewpager:1.0.0` on `debugCompileClasspath` (no catalog entry of its own) |
| `dataRepo.downloads / dataRepo.userDetails does not exist` | The imports are gone; `dataRepo/` now exists as (still empty) package directories |
| `cannot find symbol` | Cascades of the above — gone with them |

**Release (`isMinifyEnabled = true`) is separately expected to fail**: `proguardFiles(...)`
names `proguard-rules.pro`, which does not exist. Debug is unaffected. Keep rules go in
`app/src/main/keepRules/rules.keep`, which AGP collects automatically.

## Kotlin

- **There is no `kotlin` entry in `gradle/libs.versions.toml` and no `kotlin-android`
  `alias()` anywhere.** The Kotlin plugin arrives with AGP and its version is AGP's choice,
  not this repo's. If `.kt` files land, the compiler version is whatever AGP ships.
- `:app` has `org.jetbrains.kotlin.gradle.plugin.KotlinBaseApiPlugin` in its applied-plugin
  list — verified with an init-script probe; the class comes from
  `kotlin-gradle-plugin-2.2.10-gradle813.jar`.
- `:app:compileDebugKotlin` exists and runs **`NO-SOURCE`**. There are **0 `.kt` files**.
- **`./gradlew :app:tasks --offline` does not list it** — it needs `--all`. An earlier
  reading of the plain `tasks` output concluded "Kotlin is not configured"; that was the
  report hiding the task, not the task being absent.

## Build features

- `viewBinding = true`, `buildConfig = true`. **DataBinding is off.**
- Core library desugaring is on (`coreLibraryDesugaring(libs.desugar.jdk.libs)`).
- Release: `optimization { enable = true; packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**") }`,
  `isShrinkResources = true`. Debug: no minify, `isDebuggable = true`.
- `debugImplementation(libs.leak.canary)` — LeakCanary is debug-only.
- `packaging { jniLibs { useLegacyPackaging = true } }`; `META-INF/*.kotlin_module` excluded.

## BuildConfig fields

Three `String` fields are generated from `local.properties`, each defaulting to `""`:

`TMDB_API_KEY` ← `tmdb.api.key`, `SIMKL_CLIENT_ID` ← `simkl.client.id`.
Plus `IS_DEBUG_MODE_ON` per build type (`true` debug / `false` release).

`local.properties` is gitignored and must exist with `sdk.dir`
(`/home/shiba/all_files/works/android_studio/sdk`).

## Commands

```bash
./gradlew :app:compileDebugJavaWithJavac --offline    # compile check, ~11s
./gradlew :app:tasks --offline --all                  # full task list (plain hides some)
```

`--offline` is used on every documented command. It was verified working; running **without**
it has not been tested here, so keep it.

There are no unit tests, no `androidTest`, no lint baseline, no `scripts/` and no CI
(`.github/` is absent). `README.md` and `LICENSE.md` exist at the root. Verification is
local and manual.

## Toolchain notes worth remembering

- Kotlin DSL only. No Groovy Gradle file anywhere.
- Version catalog `gradle/libs.versions.toml` is the single source of truth for versions.
- The catalog is sectioned with banner comments (`# ---- 1. Core ... ----`) and groups
  libraries to match; keep that shape when adding.
- `RepositoriesMode.FAIL_ON_PROJECT_REPOS` is set in `settings.gradle.kts` — repositories
  belong in `dependencyResolutionManagement`, never in a module `build.gradle.kts`.
- The daemon runs on Android Studio's JBR 25 while code targets 17 — that split is intended,
  do not "fix" it by lowering `toolchainVersion`.
