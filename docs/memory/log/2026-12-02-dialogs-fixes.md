# 2026-12-02 — dialogs audit, tickets + patches

Audited CircularLoadingDialog + MessageDialogBuilder + PopupMenuBuilder + StylizedDialogBuilder;
`.scratch/dialogs/issues/01..10`; applied conservative patches. No comments. BUILD SUCCESSFUL.

## What was done
**CircularLoadingDialog**
- `enableFadeInAnimation`. `R.style.style_dialog_window_slide_animation` -> `style_dialog_window_fade_animation`.
  Style `style_dialog_window.fade_animation`; `.`->`_` in R.style. (memory #9.)
- `setOnDismissListener`. `close()` then `listener.onDismiss` `try/catch`. 
- `enableBottomPosition`. `alertDialog` null.
**MessageDialogBuilder**
- null `dialogBuilder`. `close`/`show`. `setDialogMessage`. `getCustomContentView` `IllegalStateException`.
**PopupMenuBuilder**
- `anchorLocation[0]`. `anchorX`. `xOffset=min(max(anchorX,minX),maxX)`. (memory #9.)
**StylizedDialogBuilder**
- `setDialogMargin(@DimenRes)`. `getDimensionPixelSize`. (was `marginDp*density` on resource id.)
- `setCustomContentView(@LayoutRes)`. `inflate(...,false); container.addView; weakCustomChildViewRef=child`.
- positive/negative/close `onClick`. `onDismiss`. `try/catch`. 

## Not changed
`@NotNull org.jetbrains` vs `@NonNull`. order. `@Nullable`. Not runtime-verified; no tests.

## Memory #9
`enableFadeInAnimation`. `anchorLocation[0]`. updated/fixed. 

## Verified
`./gradlew :app:compileDebugJavaWithJavac --offline` BUILD SUCCESSFUL.
