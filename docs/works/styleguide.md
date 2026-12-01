# Android XML UI Design & Theming Styleguide

Common design and architectural standards for XML layouts in TubeAIO NextGen (KT).

> **Provenance.** Ported from `00_tubeaio_nextgen/docs/works/styleguide.md` on 2026-12-01 and
> **annotated against this repo**. The original was synthesized from four reference screens
> (**About**, **App Crashed**, **Feedback**, **Language**) — only **About** exists here
> (`activity_about_us.xml`, with no Activity class yet).
>
> Sections marked **NOT APPLICABLE YET** describe a style sheet that has not been ported.
> Every `style.card` / `style.button.*` / `style.text.*` style and every `style_color_*`
> color they reference is **absent from this repo** (verified against `app_stylesheets.xml`
> and `app_colors.xml`), and Material Components is not a dependency. Do not treat these
> sections as a live rule, and do not add the dependency just to satisfy them — see
> `docs/memory/facts/traps.md` trap 2.
>
> **Applicable now: §1 (with a caveat), §2, §4 (sizes and weights only), §6, and §7 items
> 1, 2, 6, 7.**

---

## 1. RTL & Localization Support (Mandatory)

Left/Right attributes are strictly prohibited in favor of Start/End directional attributes.

| Legacy Attribute (Forbidden) | Modern RTL-Friendly Attribute (Required) |
| :--- | :--- |
| `android:layout_marginLeft` | `android:layout_marginStart` |
| `android:layout_marginRight` | `android:layout_marginEnd` |
| `android:paddingLeft` | `android:paddingStart` |
| `android:paddingRight` | `android:paddingEnd` |
| `android:gravity="left"` | `android:gravity="start"` |
| `android:gravity="right"` | `android:gravity="end"` |
| `android:layout_alignParentLeft` | `android:layout_alignParentStart` |
| `android:layout_alignParentRight` | `android:layout_alignParentEnd` |
| `android:layout_toLeftOf` | `android:layout_toStartOf` |
| `android:layout_toRightOf` | `android:layout_toEndOf` |
| `android:drawableLeft` | `android:drawableStart` |
| `android:drawableRight` | `android:drawableEnd` |

> **Caveat in this repo:** `AndroidManifest.xml` sets `android:supportsRtl="false"`, so
> mirroring is switched off app-wide. The rule still applies — `start`/`end` is correct
> regardless, and the attribute set is what keeps a future RTL toggle cheap. But do not
> promise RTL *mirroring* works today; it does not.

---

## 2. Dimension Resources (`@dimen/_*`) — **APPLIES**

All spacing, padding, margins and component sizing must reference project dimension
resources instead of hardcoded `dp`.

- **Examples**: `@dimen/_2`, `_5`, `_8`, `_10`, `_15`, `_20`, `_45`, `_50`, `_70`.
- **Exceptions**: none — even hairline dividers use `@dimen/_1`. Preview-only `tools:`
  attributes are not runtime values and are exempt.

Verified here: `app_dimens.xml` holds **5,001** entries named `_0` … `_5000`, and
`activity_about_us.xml` already complies (`_2, _5, _10, _40, _45, _50, _70, _120`).

---

## 3. Cards, Containers & Corner Radii

> **NOT APPLICABLE YET.** `style.card`, `style.input`, `style.button.filled`,
> `style.button.outlined`, `@color/style_color_card`, `@color/style_color_card_stroke`,
> `@color/style_color_input_background` and `@color/bg_edittext_stroke`
> **do not exist in this repo**, and `MaterialCardView` / `TextInputLayout` /
> `MaterialButton` are not available (Material Components is not a dependency).
>
> `@dimen/default_radius` **does** exist — it lives in `app_stylesheets.xml`
> (`@dimen/_10`), not in `app_dimens.xml`, which is where the rest of the dimension ramp
> lives. It is already used by every `ic_rd_*` drawable.
>
> The attribute lists below are what those styles *would* contain once the sheet is ported:

- **Cards (`MaterialCardView`, `style="@style/style.card"`)**:
  ```xml
  app:cardBackgroundColor="@color/style_color_card"
  app:cardCornerRadius="@dimen/default_radius"
  app:strokeColor="@color/style_color_card_stroke"
  app:strokeWidth="@dimen/_1"
  ```
- **Inputs (`TextInputLayout`, `style="@style/style.input"`)**:
  ```xml
  app:boxBackgroundColor="@color/style_color_input_background"
  app:boxCornerRadiusBottomEnd="@dimen/default_radius"
  app:boxCornerRadiusBottomStart="@dimen/default_radius"
  app:boxCornerRadiusTopEnd="@dimen/default_radius"
  app:boxCornerRadiusTopStart="@dimen/default_radius"
  app:boxStrokeColor="@color/bg_edittext_stroke"
  ```
- **Buttons (`MaterialButton`, `style="@style/style.button.*"`)**:
  ```xml
  app:cornerRadius="@dimen/default_radius"
  ```

---

## 4. Typography & Font Weights — **PARTIALLY APPLIES**

**Applies:** the text-size ramp and the font-weight integers are present and are the rule.
**Does not apply:** the role → `style.text.*` mapping and the three `style_color_text_*`
colors, which do not exist here yet.

### Text Sizes — applies

Defined in `app/src/main/res/values/app_texts_sizes.xml`:

- **Action Bar Titles**: `@dimen/actionbar_text_size`
- **Section / Sub Headings**: `@dimen/sub_heading_text_size` or `@dimen/normal_text_size_v2`
- **Body / Normal Text**: `@dimen/normal_text_size` or `@dimen/normal_text_size_v2`
- **Captions / Hints**: `@dimen/small_text_size` or `@dimen/message_text_size`

### Font Weights — applies

From `app_texts_sizes.xml`. Use these integers, never a font family:

- **Regular**: `android:textFontWeight="@integer/regular_font_weight"` (400)
- **Medium**: `@integer/medium_font_weight` (500)
- **Semi-Bold**: `@integer/semi_bold_font_weight` (600)
- **Bold**: `@integer/bold_font_weight` (800)

There is also `@integer/light_font_weight` (300).

### Text Colors — does not apply yet

`@color/style_color_text_primary`, `style_color_text_secondary` and `style_color_text_hint`
are absent from `app_colors.xml`. Use the colors that exist in `app_colors.xml` /
`app_colors.xml` (night) until the sheet is ported.

---

## 5. Dividers

> **NOT APPLICABLE YET.** `style.divider` and `@color/style_color_divider` do not exist.
> Until they do, a divider is a `<View>` with `android:layout_height="@dimen/_1"` and a
> background colour from `app_colors.xml`.

Would be:

```xml
<View style="@style/style.divider" />
```

containing `layout_width=match_parent`, `layout_height=@dimen/_1`,
`background=@color/style_color_divider`.

---

## 6. Clickable Items & Interactive Icons Rule — **APPLIES**

- **No redundant button backgrounds.** Clickable interactive items (icon buttons, overview
  triggers, info buttons) must **not** carry hardcoded backgrounds like
  `android:background="@drawable/bg_button_negative"` unless a design token requires it.
  Interactive states should rely on touch feedback or standard touch targets.
- **Touch target and padding.** Clickable views need proper touch padding
  (`android:padding="@dimen/_6"` or similar) while respecting layout bounds.

`bg_button_negative.xml` does exist in this repo — it is the trap this rule warns about.

---

## 7. XML Evaluation Checklist

When auditing any layout XML:

1. [ ] Zero occurrences of `Left` or `Right` attributes (`marginLeft`, `paddingRight`,
      `gravity="left"`, …). **Applies.**
2. [ ] All margins and paddings reference `@dimen/_*`. **Applies.**
3. [ ] Cards and inputs use `style.card` / `style.input`. **Blocked — §3 not applicable.**
4. [ ] TextViews use `MaterialTextView` with a `style.text.*` role, or a standard text size
      and integer `textFontWeight`. **Partial — size and weight apply; the roles do not
      exist.**
5. [ ] Icon tinting uses `@color/style_color_text_*`. **Blocked — those colours do not
      exist.**
6. [ ] Action bar headers and back buttons follow standard sizing (`@dimen/_45` height,
      `@dimen/_50` width, `@dimen/_8` content padding). **Applies.**
7. [ ] Clickable non-button items do not carry unwanted backgrounds such as
      `bg_button_negative`. **Applies.**
8. [ ] Recurring clusters come from the style sheet (§8) rather than inline copies.
      **Blocked — §8 not applicable.**

---

## 8. The Activity Style Sheet

> **NOT APPLICABLE YET — the entire sheet is absent.**
>
> Verified 2026-12-01: `app_stylesheets.xml` contains **14** styles, all of the
> `style_dialog.*`, `style_dialog_window*`, `style_text_button*` and `style_app_ui_textview`
> families. `app_themes.xml` contains only `style.application` and
> `style.application.transparent`. There is **no** `THE ACTIVITY STYLE SHEET` block, and
> none of the styles below exist.
>
> Also note this repo keeps styles in **`app_stylesheets.xml`**, not `app_themes.xml` as the
> original says.

Would be, once ported (in `app/src/main/res/values/app_themes.xml`):

| Style | Role | Applied to |
|:---|:---|:---|
| `style.actionbar.title` | Bar title: `actionbar_text_size`, bold, primary, one line, start gravity | Title in every `*_p0` bar |
| `style.actionbar.back` | Back button: primary tint, `_8` content padding, `importantForAccessibility=no` | Back `ShapeableImageView` |
| `style.divider` | 1dp hairline; provides its own width/height | `<View>` under each bar |
| `style.button.filled` | Primary filled button | Primary actions |
| `style.button.outlined` | Secondary outlined button | Secondary actions |
| `style.card` | `MaterialCardView` surface: card colour, `default_radius`, 1dp stroke | Cards |
| `style.input` | Outlined `TextInputLayout` box | Inputs |
| `style.text.section_heading` | `normal_text_size_v2` + semi-bold + primary | Card headings |
| `style.text.body` | `normal_text_size` + regular + primary | Data values, edit rows |
| `style.text.body_secondary` | `body` in secondary colour | Row titles |
| `style.text.message` | `body` at `message_text_size` | Tagline, agreement text |
| `style.text.message_secondary` | `message` in secondary colour | Labels |
| `style.text.caption` | `message_secondary` at `small_text_size` | Footers, captions |
| `style.text.hint` | `message` in hint colour | Field hints |

Text-style inheritance: `style.text.body` → `body_secondary` / `message` →
`message_secondary` → `caption`; `message` → `hint`.

### Writing styles in `values/` — applies when any style is written

- **Library attributes are unqualified.** Write `<item name="backgroundTint">…`, never
  `name="app:backgroundTint"`. The resource merger does not carry the `res-auto` namespace
  into the merged `values.xml`, so an `app:`-prefixed item fails at link time with
  `style attribute 'app:attr/…' not found`. Framework attributes keep the `android:` prefix
  (`android:textColor`).
- **Dotted names imply their parent.** `style.card` implies a parent style named `style`,
  `style.text.body` one named `style.text`; AAPT2 fails the build when that implied name does
  not exist. Every parentless dotted style therefore declares an explicit
  `parent="android:Widget"` (a near-empty framework style). Styles with a real parent
  declare it explicitly.

### Scope notes

- **Two root archetypes are both legitimate**: *anchored* (root `RelativeLayout`, About) and
  *scroll + fixed footer* (root `LinearLayout` → `ScrollView` with `layout_weight="1"` →
  footer include).
- **The stylized dialog/toast family is excluded** from this sheet. In this repo
  `style_dialog_window`, `style_dialog.message`, `style_text_button*` and their relatives in
  `app_stylesheets.xml` run on their own styles.
- **Reference screen:** only `activity_about_us.xml` exists here. The original's notes about
  App Crashed, Feedback and Language describe screens not yet ported.
