# 2026-12-02 — FileStorageUtility + MediaStoreUtils audit, tickets + patches

Audited `coreUtils.library.storage.FileStorageUtility` (673) + `MediaStoreUtils` (347); created
`.scratch/storage/issues/01..14`; applied conservative patches. No comments added. BUILD SUCCESSFUL.

## What was done
**FileStorageUtility**
- FS1 `BaseApplication.getInstance()`. USER concurrently added `INSTANCE=this` + `BuildConfig`
  (`isDebugBuild`->IS_DEBUG_MODE_ON) in `BaseApplication.onCreate`. Agent: null-safe `getInstance()`;
  `@Nullable getInternalDataFolder`; removed unused `context` in `saveStringToInternalStorage(File)`.
- FS2 `getFileFromUri`. restrict to `file` scheme; `@Nullable`. NOTE `content://` still not a `File`.
- FS3 `getFileSha256`. `String.format(Locale.ROOT,"%02x", b & 0xFF)`. (was `%02x` on signed byte -> wrong).
- FS4 `writeEmptyFile`. `(int)fileSize` -> `long`, chunked 8192, `remaining`, `Math.max(0,…)`, flush.
- FS5 `parseHeaderFileName`. RFC5987 `filename*=`, `.trim()`, reject empty, `decodeURLFileName` +
  `sanitizeFileNameNormal`. 
- FS6 `generateUniqueFileName`. `catch(NumberFormatException)`, null `originalFileName`, null `fileDirectory`.
- FS7 `requestForInstallPackages`. try/catch.
- FS8 `addToMediaStore`. wrap `onCompleted` in `try/catch(RuntimeException)`.
- FS9 sanitizers `@Nullable`, `""`.
- FS10 `Locale`. `Locale.ROOT` (mime/extension/sha256); `Locale.US` `DecimalFormatSymbols`;
  removed `Locale.getDefault`.
- FS11 `saveStringToInternalStorage`. removed explicit `close()` inside try-with-resources.
**MediaStoreUtils**
- `queryRecentFiles`. per-collection `LIMIT`, `perCollectionLimit`, safe `end`, no `subList(0,limit<0)`.
- `queryCollection(...,int limit)`. `DATE_ADDED DESC LIMIT n`.
- (User concurrently refactored `entries.sort`.)

## Not changed (honest)
`IS_PENDING`/`IS_TRASHED`; `catch(ignored)`; `DATA`; hardcoded `IDX_*`; `Yesterday` localization;
`FileProvider`+manifest `<provider>`; `hasWriteAccess` temp; `isFileNameValid` side-effect; `DATA`;
sanitizer `..`/reserved-names full hardening; MS content URI `content://`. No tests. Not runtime-verified.

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL. 

## Memory
- Corrected `facts/source-tree.md` + `INDEX.md` #7: `INSTANCE=this`, `BuildConfig.IS_DEBUG_MODE_ON`
  (your concurrent change; code wins over stale memory). 

## Concurrent
HEAD `22093c4`; your `BaseApplication`, `ClipboardHelper`, `ThreadTask`, `MediaStoreUtils`, memory
commits observed; only my `FileStorageUtility`/`MediaStoreUtils` patches + memory uncommitted. 

## Commits
None by me.
