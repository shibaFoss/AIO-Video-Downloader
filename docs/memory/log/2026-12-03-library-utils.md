# 2026-12-03 — added low-level utility classes to coreUtils.library

Tickets `.scratch/library-utils/issues/01..20`. No comments. BUILD SUCCESSFUL.

## Added
- `coreUtils.library.io`: IoUtility, StreamUtility, AtomicFileUtility
- `coreUtils.library.encoding`: Base64Utility, HexUtility, UrlEncoding
- `coreUtils.library.security`: HashUtility, SecureRandomUtility, KeystoreUtility
- `coreUtils.library.uri`: UriUtility
- `coreUtils.library.media`: MediaMetadataUtility, MimeTypeUtility (media pkg had 2 -> 4)
- `coreUtils.library.time`: TimeUtility
- `coreUtils.library.text`: TextUtility, HtmlSanitizer
- `coreUtils.library.math`: NumberUtility, UnitConverter
- `coreUtils.library.collections`: CollectionUtility
- `coreUtils.library.concurrent`: Debounce, Memoize, RateLimiter, Throttle

## Key correctness notes
- `InputStream.readAllBytes()` API33 > minSdk30 -> manual. `java.util.Base64` API26+. 
- `MediaMetadataRetriever.close()` throws IOException (AutoCloseable) -> `catch(Exception)`. 
- `FileStorageUtility.isVideo/isAudio` take `DocumentFile`, not `java.io.File` -> `is*ByName`. 
- `getFileSha256`-style hex `b & 0xFF`. `Locale.ROOT`/`Locale.US`. `StandardCharsets.UTF_8`.
- no `AsyncTask`/raw `Thread`/new executor (house `ThreadTask`); no comments; `import com.tubeaio.R;`. 
- `KeystoreUtility` AES/GCM AndroidKeyStore; `UriUtility.toFile` file-scheme only (FS2). 

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL. No tests. 

## Memory
`facts/source-tree` `coreUtils.library` layout updated. 

## Open
Not runtime-tested. `FileSignatureUtility` (magic bytes) + `HtmlSanitizer` security depth not added. 
humanReadableBytes duplicates existing. no `sysModules`. 
