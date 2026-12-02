# 2026-12-02 — ClipboardHelper + StringHelper audit, tickets + patches

Audited `coreUtils.library.strings.ClipboardHelper` + `StringHelper`; created
`.scratch/strings-clipboard/issues/01..10`; applied conservative patches. No comments. BUILD SUCCESSFUL.

## What was done
**ClipboardHelper**
- `setClipboardListener`. remove previous proxy before add (was orphaned in ClipboardManager).
- `activeListeners`. `ConcurrentHashMap` -> `Collections.synchronizedMap(new WeakHashMap<>())` (strong-key leak; proxy WeakReference).
- `getPrimaryClip`. snapshot once + `getPrimaryClipSafely` `try/catch(RuntimeException)`; no double call.
- `setPrimaryClip`. `try/catch(RuntimeException)` (clearClipboard, copyText, copyHtml).
- null guards on `@NonNull` text/html; `appendTextToClipboard`.
**StringHelper**
- `getText`. `BaseApplication.getInstance()==null` -> "" (`applySavedLanguage`). (`getInstance` now `INSTANCE=this`.)
- `generateRandomString`. `java.util.Random` -> `SecureRandom`; `length<=0`->""; empty/null `characters`->"".
- `reverseString`. code-point reverse (`codePoints` + `appendCodePoint`) not `StringBuilder.reverse`.
- `capitalizeFirstLetter`. `codePointAt` + `charCount` + `toUpperCase(int)` + `toChars` + `substring(firstLength)`.
- `capitalizeWords`. same; `appendCodePoint`.
- `safeCutString`. `maxLength<0`->null.
- `convertRawHtmlFileToString`. `InputStreamReader` `StandardCharsets.UTF_8`. 

## Not changed (honest)
- `safeCutString` trailing-trim `substring(0,len-1)` UTF-16 surrogate (partial; not fully hardened). 
- `formatViewCounts` `Locale`/`(int)`; `countOccurrences` UTF-16; `removeEmptyLines` `\r`; `readLine` drop `\n`; 
`locale`; `formatLocaleDigits`; `span`; `setText`; `convertRaw...` appContext; `ClipboardHelper` no `R`. 
- No tests. Not runtime-verified. No comments added.

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL.

## Commits
None.
