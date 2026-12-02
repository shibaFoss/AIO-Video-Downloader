Verified: 2026-12-01 — read from disk.
If this contradicts the code, the code wins. Fix this file.

# Source tree

## Shape

Single Gradle module `:app`. Kotlin DSL. Package names are unqualified — there is no
`com.tubeaio.` prefix anywhere in `app/src/main/java`.

```
app/src/main/java/
├── coreUtils/                 53 files
│   ├── base/                  BaseActivity<VB>, BaseFragment<VB>, BaseApplication,
│   │                           OnBackPressListener, RequiredPermissions
│   └── library/
│       ├── collections/       CollectionUtility
│       ├── concurrent/        Debounce, Memoize, RateLimiter, Throttle
│       ├── encoding/          Base64Utility, HexUtility, UrlEncoding
│       ├── io/                IoUtility, StreamUtility, AtomicFileUtility
│       ├── math/              NumberUtility, UnitConverter
│       ├── media/             MP4FileUtility, Vid2AudioConverter, MediaMetadataUtility, MimeTypeUtility
│       ├── networks/          HttpClientProvider, NetworkUtils, URLDomains, URLUtility
│       ├── process/           26 files: LoggerUtils, ThreadTask, LogSanitizer,
│       │                      CrashLogWriter, FragNavigator, ResourceProvider,
│       │                      SystemServiceProvider, FeatureFlags, BuildInfo,
│       │                      DependencyContainer, ServiceLocator, helpers
│       ├── security/          HashUtility, KeystoreUtility, SecureRandomUtility
│       ├── storage/           20 files: FileExtensions, FileStorageUtility, MediaStoreUtils,
│       │                      PreferencesStore, SecurePreferences, file-manager utils
│       ├── strings/           ClipboardHelper, StringHelper
│       ├── text/              TextUtility, HtmlSanitizer
│       ├── time/              TimeUtility
│       ├── uri/               UriUtility
│       └── views/             7 top-level files + customs/ (8) + listeners/ (2)
├── dataRepo/                  0 files — empty downloads/ and userDetails/ dirs only
└── userInterfaces/            1 file  — aboutUs/AboutUsActivity.java
```

**54 Java files, 0 Kotlin files** as of 2026-12-01.

- `views/` top level (24): `ActivityAnimator`, `CircularLoadingDialog`, `MessageDialogBuilder`,
  `PopupMenuBuilder`, `StylizedDialogBuilder`, `TextViewsUtils`, `ViewsUtility`, `ViewBinding`,
  `SafeViewModel`, `SavedState`, `SimpleListAdapter`, `DiffUtil`, `ItemTouchHelper`,
  `SimpleOnItemClick`, `UiState`, `LoadingState`, `EmptyState`, `ErrorState`, `Paging`,
  `SearchViewHelper`, `Theme`, `ColorUtility`, `DrawableUtility`, `IconUtility`.
- `views/customs/`: `AutoFitGridLayoutManager`, `CarouselImageView`, `GridLayoutSpacing`,
  `GridSpacingDecoration`, `MediaProgressSeekBar`, `NonSwappableViewPager`,
  `StylizedToastView`, `VerticalProgressBar`.
- `views/listeners/`: `EditTextListener`, `SeekBarListener`.
- `dataRepo/` exists only as **empty directories** (git does not track them) — a placeholder
  for the sibling's package. Nothing references `dataRepo.` from Java.
- The sibling's `sysModules` package is still absent.

## Screens: one activity, no manifest entry

`userInterfaces/aboutUs/AboutUsActivity extends BaseActivity<ActivityAboutUsBinding>` — the
first real screen. It uses ViewBinding (`com.tubeaio.databinding.ActivityAboutUsBinding`)
and calls `coreUtils.library.views.ActivityAnimator`.

**The manifest declares `<application>` with zero components** — no `<activity>`,
`<service>`, `<receiver>` or `<provider>` — so `AboutUsActivity` cannot be launched yet.
Registered components: **0 as of 2026-12-01**.

`BaseActivity<VB>` / `BaseFragment<VB>` **do exist** here (`coreUtils.base`), with the
sibling's shape: abstract `inflateBinding(...)`, `binding` field, `onLoadedLayout()`,
`onBackButtonPress()`, `shouldLockOrientation()`. `BaseFragment` implements
`OnBackPressListener`. `FragNavigator` lives in `coreUtils.library.process`.

## Resources

| Directory | State (2026-12-01) |
|---|---|
| `res/layout/` | **5 files**: `activity_about_us`, `dialog_normal_message`, `dialog_static_loading`, `dialog_stylized_window`, `layout_stylized_toast` |
| `res/values/` | `app_attrs`, `app_colors`, `app_dimens`, `app_strings`, `app_strings_v1`, `app_stylesheets`, `app_texts_sizes`, `app_themes` |
| `res/values-night/` | `app_colors` only |
| `res/drawable*` | **59 files**: 23 base + 7 × 5 density buckets + `drawable-night/bg_activity_gradient.xml` |
| `res/anim/` | **17** transition animations |
| `res/raw/` | **17**: 14 `.lottie`, 2 sounds, `moviebox_local_server.html` |
| `res/font/` | 15 files |
| `res/mipmap*/` | 1 file each across anydpi-v26 + 5 densities |
| `res/xml/` | `file_paths.xml` |

### Resource facts worth knowing

- **`app_dimens.xml` holds 5,001 `<dimen>` entries**, all named `_0` … `_5000`. Never write a
  bare `dp` — reference `@dimen/_N`. `activity_about_us.xml` already does.
- `app_texts_sizes.xml` defines the text-size ramp (`smallest_text_size` → `extra_large_text_size`)
  and the font-weight integers (`light_font_weight` 300 … `bold_font_weight` 800).
- `app_strings.xml` has **12** strings; `app_strings_v1.xml` has **58**. They are not yet
  merged — check both before adding one.
- `app_attrs.xml` declares one styleable: `MediaProgressSeekBar`.
- `app_stylesheets.xml` holds **14** styles: `style_dialog.*`, `style_dialog_window*`,
  `style_text_button*`, `style_app_ui_textview`. **There is no `style.card`, `style.button.*`
  or `style.text.*`** — the sibling's styleguide §8 does not apply here yet.
- `app_themes.xml` defines only `style.application` and `style.application.transparent`.
- **`default_radius` lives in `app_stylesheets.xml`, not `app_dimens.xml`** — it is
  `@dimen/_10`. Easy to miss: it is a `<dimen>` inside a file named for styles, and
  `app_dimens.xml` does not contain it.
- **`ic_rd_*` is the rounded-rectangle drawable family.** One file per colour, named
  `ic_rd_<color>` with the `color_` prefix stripped (`color_primary` → `ic_rd_primary.xml`).
  Every file is the same shape — rectangle, `@dimen/default_radius` corners, one solid
  `@color/…`. A `_v2` suffix means it is the pressed-state partner of the base file
  (`ic_rd_secondary_v2` = `color_secondary_variant`, driven by `bg_button_secondary.xml`).
  19 exist as of 2026-12-01. Because they reference `@color/…`, they follow the day/night
  palette automatically — **no `drawable-night/` copies are needed.**

## Manifest

`android:name="coreUtils.base.BaseApplication"` — note the **unqualified** package; the
namespace `com.tubeaio` is not used for the application class.

Other notable attributes: `supportsRtl="false"`, `usesCleartextTraffic="true"`,
`largeHeap="true"`, `enableOnBackInvokedCallback="true"`, `extractNativeLibs="true"`.

22 permissions are declared, including `MANAGE_EXTERNAL_STORAGE`, `REQUEST_INSTALL_PACKAGES`,
`FOREGROUND_SERVICE_MEDIA_PLAYBACK` and `WAKE_LOCK`.

## Entry point

`coreUtils.base.BaseApplication` is **not** an empty subclass any more, but it is still
mostly a stub:

- `INSTANCE` is a `private static` field; **`onCreate()` assigns `INSTANCE = this`**
  (`getInstance()` returns `null` only before `onCreate`). 
- `isDebugBuild()` returns **`BuildConfig.IS_DEBUG_MODE_ON`** (no longer hardcoded `false`). 
- `onCreate()` calls `super.onCreate()`, then `INSTANCE = this`, then **`CrashLogWriter.init(this)`**;
  no other init chain. `LoggerUtils` reads `isDebugBuild()`.
