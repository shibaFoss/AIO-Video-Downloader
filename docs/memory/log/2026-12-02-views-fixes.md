# 2026-12-02 — ViewsUtility + TextViewsUtils audit, tickets + patches

Audited `coreUtils.library.views.ViewsUtility` (1002) + `TextViewsUtils`; `.scratch/views/issues/01..10`;
applied conservative patches. No comments. BUILD SUCCESSFUL.

## What was done
**ViewsUtility**
- `logger`. `LoggerUtils.from(TextViewsUtils.class)` -> `from(ViewsUtility.class)`. (memory #9)
- `getBaseApplication`. `@Nullable`. `tintDrawableWithPrimaryColor/Secondary/Provided`. `loadApkIcon`. null guards. 
- `scaleBitmap`. `targetHeight=Math.max(1,...)`.
- `toggleViewVisibility`. `animateViewVisibility`. append `.start()`. (verify Android auto-start semantics.)
- `isBlackThumbnail`. outer `try/catch->false` + `finally recycle`. 
- `fadeOutView`. `onAnimationEnd` `try/catch(RuntimeException)`. 
**TextViewsUtils**
- `normalizeTallSymbols(TextView...)`. `textView.setText(spannable)` + `onDone`. (memory #9 NOT-applied confirmed)
- `applyGradientSpan`. clamp `safeStart/safeEnd`. 
- `BreakIterator`. `Locale.ROOT`. 

## Not changed (honest)
Bitmap recycle ordering/leaks; `onApkIconFound` not main + `getThumbnailFromFile` sync `apkBitmap[0]`
(don't wrap async); `loadThumbnailFromUrl` `Glide`/`onDone`; `applyGradient` no shader reset; `fadeOutView`
no `clearAnimation`; `@NotNull org.jetbrains`; `anchorLocation[0]`; `enableFadeInAnimation`; slide style.
Not runtime-verified; no tests. No comments.

## Memory #9 correction
`mislabelled logger tag` + `normalizeTallSymbols never applying result` now FIXED. `views/` report
still not a docs/works file; `.scratch/views`. anchorLocation + enableFadeInAnimation still open.

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL.
