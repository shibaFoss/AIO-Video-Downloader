# 2026-12-03 — StylizedToastView audit, tickets + patches

Audited `coreUtils.library.views.customs.StylizedToastView`; `.scratch/stylized-toast/issues/01..05`;
applied conservative patches. No comments. BUILD SUCCESSFUL. (Date now 2026-12-03.)

## What was done
- `showCustom`. `@ColorInt iconTint`/`@ColorInt textColor` + `activity.getColor(...)`. 
  `Context.getColor(@ColorRes)`. FIXED `@ColorRes`; resolve then `@ColorInt` `setIconTint`/`setTextColor`.
- `create`. `toast.setMessage(message)`.->`.setMessage(msg)` (trimmed + validated msg).
- `setIconTint`. removed redundant `setColorFilter`. kept `setImageTintList`.
- removed `@SuppressWarnings("ALL")` + `PorterDuff` import. 

## Not changed (honest)
`Toast.setView`. deprecated; Android 11+/API30+ custom toast views not shown. NOT rewritten (needs
runtime + toast-approach decision). Not runtime-verified; no tests. No comments.

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL.
