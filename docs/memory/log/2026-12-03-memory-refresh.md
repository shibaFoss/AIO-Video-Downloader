# 2026-12-03 — project-details memory refresh

## State verified from disk
- git: `master` tracks `origin/nextgen-main`; **HEAD `39c58fc6`**, **clean**, **up to date with
  origin**. remote `github.com/shibaFoss/AIO-Video-Downloader`. `git push` (user) succeeded; my
  earlier `git push --force-with-lease=...` FAILED only on `could not read Username for
  'https://github.com'` (no auth in env) — never executed; remote untouched then. 
- `39c58fc6` contents incl. my 21-77 building blocks + `LoggerUtils`/etc + docs + removes unused
  `MimeTypeMap` in `FileExtensions` + network formatting. 
- `BUILD SUCCESSFUL` `./gradlew :app:compileDebugJavaWithJavac --offline`. 

## Toolchain (facts/build.md, unchanged, verified)
Gradle 9.9.3; AGP 9.5.3; KGP 2.2.10 transitive; JDK17 target / JBR25 daemon; compile/target 37;
minSdk 30; namespace `com.tubeaio`; applicationId `com.tubeaio.premium`; versionCode 26 /
versionName `2026.09.02`; ObjectBox plugin 5.4.2 no `@Entity`; `--offline`; no tests/CI; 
`viewBinding=true`, `buildConfig=true`, no dataBinding; Material NOT a dependency; 
`proguard-rules.pro` missing (release); `keepRules/`; `local.properties` `sdk.dir` + optional keys;
BuildConfig `TMDB_API_KEY`,`SIMKL_CLIENT_ID`,`IS_DEBUG_MODE_ON`,`DEBUG`,`APPLICATION_ID`,`VERSION_*`.
`IS_DEBUG_MODE_ON` true/false per build type; `BaseApplication.isDebugBuild()` returns it. 

## Source tree refresh (facts/source-tree.md)
`coreUtils.library` packages (see layout). `process` **26**; `views` top-level **24** + `customs/`
+ `listeners/`; `storage` **20**; `networks` **14**; `media` **4**; `concurrent` **6**; `base`
**6**. `dataRepo` empty `downloads/`,`userDetails/`. no `sysModules`. 
`com.tubeaio.R`, `com.tubeaio.BuildConfig`. `BaseApplication` `INSTANCE=this`, `onCreate` ->
`CrashLogWriter.init`. 
`app/AGENTS` `R`,`LoggerUtils`,`LogSanitizer`,`ThreadTask`,no-new-executor,no-comments,
`@dimen`,strings,styles,indent. 

## Conventions (facts/conventions.md)
`LoggerUtils` overloads; `logOnly`; `CrashLogWriter` sanitized recursion-safe; `record(tag,msg,
throwable)`; `ThreadTask` safeRun; `@NonNull/@Nullable`; `@ColorInt/@ColorRes`; `@DrawableRes`;
`@StringRes`; `Locale.ROOT/US`; `StandardCharsets.UTF_8`. 

## Durable decisions (not changed)
Material removed; `proguard-rules.pro` absent; release expected fail; `androidx.media3`/WorkManager/
Room/`androidx.security.crypto`/`androidx.swiperefreshlayout` not added; `ThreadTask` house async; 
no `@Entity`. 

## Facts corrected
`facts/source-tree.md` counts/layout. 

## Commits
None by me; user pushed `39c58fc6`. 
