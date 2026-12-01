Verified: 2026-12-01 — read from disk.
If this contradicts the code, the code wins. Fix this file.

# Source tree

## Shape

Single Gradle module `:app`. Kotlin DSL. Everything currently lives under one package root:

```
app/src/main/java/
├── coreUtils/
│   ├── base/                    BaseApplication
│   └── library/
│       ├── media/               MP4FileUtility, Vid2AudioConverter
│       ├── networks/            HttpClientProvider, NetworkUtils, URLDomains, URLUtility
│       ├── process/             LoggerUtils, ThreadTask, StringHelper callers, helpers
│       ├── storage/             FileExtensions, FileStorageUtility, MediaStoreUtils
│       ├── strings/             ClipboardHelper, StringHelper
│       └── views/
│           ├── customs/         AspectRatioImageView, MediaProgressSeekBar, and 8 more
│           └── listeners/       EditTextListener, SeekBarListener
```

**51 Java files, 0 Kotlin files** as of 2026-12-01. The one `.kt` stub that briefly existed
(`coreUtils/library/MP4FileUtility.kt`) was replaced by `coreUtils/library/media/MP4FileUtility.java`.

The sibling project's other three top-level packages — `dataRepo`, `sysModules`,
`userInterface` — **are not here yet**. `DownloaderUtils.java` already imports from `dataRepo`,
which is one of the current build failures.

**There are no `Activity`, `AppCompatActivity` or `BaseActivity` subclasses.** The manifest
declares `<application>` with **zero** components: no activities, services, receivers or
providers.

## Resources

| Directory | State |
|---|---|
| `res/layout/` | **One file**: `activity_about_us.xml`. It has no Activity class and no manifest entry. |
| `res/values/` | `app_colors`, `app_attrs`, `app_strings`, `app_strings_v1`, `app_dimens`, `app_stylesheets`, `app_texts_sizes`, `app_themes` |
| `res/values-night/` | `app_colors` only |
| `res/drawable*` | 30 files across base + `-night` + 5 density buckets |
| `res/anim/` | 18 transition animations |
| `res/raw/` | 14 Lottie `.lottie` files, 2 sounds, `moviebox_local_server.html` |
| `res/font/`, `res/mipmap*/`, `res/xml/` | populated |

### Resource facts worth knowing

- **`app_dimens.xml` holds 5,001 `<dimen>` entries**, all named `_0` … `_5000`. Never write a
  bare `dp` — reference `@dimen/_N`. `activity_about_us.xml` already does.
- `app_texts_sizes.xml` defines the text-size ramp (`smallest_text_size` → `extra_large_text_size`)
  and the font-weight integers (`light_font_weight` 300 … `bold_font_weight` 800).
- `app_strings.xml` has **3** strings; `app_strings_v1.xml` has **58**. They are not yet merged.
- `app_attrs.xml` declares one styleable: `MediaProgressSeekBar`.
- `app_stylesheets.xml` holds **14** styles: `style_dialog.*`, `style_dialog_window*`,
  `style_text_button*`, `style_app_ui_textview`. **There is no `style.card`, `style.button.*`
  or `style.text.*`** — the sibling's styleguide §8 does not apply here yet.
- `app_themes.xml` defines only `style.application` and `style.application.transparent`.

## Manifest

`android:name="coreUtils.base.BaseApplication"` — note the **unqualified** package; the
namespace `com.tubeaio` is not used for the application class.

Other notable attributes: `supportsRtl="false"`, `usesCleartextTraffic="true"`,
`largeHeap="true"`, `enableOnBackInvokedCallback="true"`, `extractNativeLibs="true"`.

22 permissions are declared, including `MANAGE_EXTERNAL_STORAGE`, `REQUEST_INSTALL_PACKAGES`,
`FOREGROUND_SERVICE_MEDIA_PLAYBACK` and `WAKE_LOCK`.

## Entry point

`coreUtils.base.BaseApplication` is currently an empty `Application` subclass — just
`extends Application {}`. The sibling's carefully ordered `onCreate` chain does not exist here.
