package coreUtils.library.text;

import android.text.Html;
import android.text.Spanned;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import coreUtils.library.process.LoggerUtils;

public final class HtmlSanitizer {

  private static final LoggerUtils logger = LoggerUtils.from(HtmlSanitizer.class);

  private HtmlSanitizer() {}

  @NonNull
  public static String stripTags(@Nullable String html) {
    logger.debug("stripTags", "Stripping HTML tags");
    if (html == null || html.isEmpty()) return "";
    Spanned spanned = Html.fromHtml(html, Html.FROM_HTML_MODE_COMPACT);
    return spanned.toString().trim();
  }

  @NonNull
  public static String escape(@Nullable String text) {
    logger.debug("escape", "Escaping HTML text");
    if (text == null) return "";
    return text
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&#39;");
  }
}
