package coreUtils.library.strings;

import static android.text.Html.FROM_HTML_MODE_COMPACT;
import static android.text.Html.fromHtml;

import android.content.Context;
import android.content.res.Resources;
import android.graphics.Rect;
import android.text.Html;
import android.text.Spanned;
import android.text.method.TransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import com.google.android.material.textfield.TextInputLayout;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.Random;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LocaleHelper;
import coreUtils.library.process.LoggerUtils;

/**
 * Utility class providing comprehensive string manipulation and helper methods.
 * This class offers a wide range of operations including string formatting,
 * capitalization, truncation, joining, reversal, character validation, and
 * resource access with localization support.
 *
 * <p>Core features include removing empty lines, formatting view counts,
 * converting HTML strings to Spanned, reading raw HTML files, counting character
 * occurrences, reversing strings, capitalizing first letters or whole words,
 * safe truncation with character validation, joining strings with delimiters,
 * removing duplicate slashes for path normalization, retrieving localized strings,
 * and generating random strings.
 *
 * <p>All methods are static and thread-safe. String operations are designed
 * to handle null inputs gracefully, returning null or appropriate default values.
 *
 * @see String
 * @see StringBuilder
 * @see LocaleHelper
 */
public final class StringHelper {

  private static final LoggerUtils logger = LoggerUtils.from(StringHelper.class);

  private StringHelper() {}

  /**
   * Removes duplicate consecutive slashes from a string. This method is useful
   * for normalizing file paths and URLs by replacing multiple consecutive
   * slashes with a single slash.
   *
   * <p>Example: "/path//to///file" → "/path/to/file"
   *
   * @param input The string to normalize. May be null.
   * @return The normalized string with no duplicate slashes, or null if input is null.
   */
  @Nullable
  public static String removeDuplicateSlashes(@Nullable String input) {
    if (input == null) return null;
    return input.replaceAll("/{2,}", "/");
  }

  /**
   * Retrieves a localized string from the application's resources using a
   * string resource ID. This method applies the user's saved language preference
   * via {@link LocaleHelper#applySavedLanguage(Context)} before retrieving the
   * string, ensuring the correct localized text is returned.
   *
   * @param resId The string resource ID.
   * @return The localized string text.
   * @see LocaleHelper#applySavedLanguage(Context)
   */
  @NonNull
  public static String getText(@StringRes int resId) {
    BaseApplication appContext = BaseApplication.getInstance();
    Context localizedContext = LocaleHelper.applySavedLanguage(appContext);
    return localizedContext.getString(resId);
  }

  /**
   * Retrieves a localized string with its placeholders filled in.
   *
   * <p>Same as {@link #getText(int)}, for a string that takes arguments.
   *
   * @param resId The string resource ID.
   * @param args  The values for the placeholders.
   * @return The localized string text.
   * @see LocaleHelper#applySavedLanguage(Context)
   */
  @NonNull
  public static String getText(@StringRes int resId, @NonNull Object... args) {
    BaseApplication appContext = BaseApplication.getInstance();
    Context localizedContext = LocaleHelper.applySavedLanguage(appContext);
    return localizedContext.getString(resId, args);
  }

  /**
   * Generates a random string of the specified length using the provided set of
   * characters. This method is useful for generating unique identifiers, tokens,
   * or temporary filenames.
   *
   * <p>Example: generateRandomString(8, "ABCDEF123456") → "A3F1B9C2"
   *
   * @param length     The desired length of the generated string.
   * @param characters The set of characters to use for generation.
   * @return A random string of the specified length.
   */
  @NonNull
  public static String generateRandomString(int length, @NonNull String characters) {
    StringBuilder builder = new StringBuilder(length);
    Random random = new Random();

    for (int i = 0; i < length; i++) {
      int index = random.nextInt(characters.length());
      builder.append(characters.charAt(index));
    }
    return builder.toString();
  }

  /**
   * Safely truncates a string to the specified maximum length while preserving
   * valid characters at the end. The method uses code point counting to handle
   * Unicode characters correctly, ensuring that surrogate pairs are not split.
   *
   * <p>After truncating to the maximum length, the method trims trailing
   * whitespace and removes any trailing characters that are not considered
   * valid (e.g., punctuation marks that should not appear at the end).
   *
   * @param input     The string to truncate. May be null.
   * @param maxLength The maximum number of code points to keep.
   * @return The truncated string, or null if input is null.
   * @see #isValidCharacter(char)
   */
  @Nullable
  public static String safeCutString(@Nullable String input, int maxLength) {
    if (input == null) return null;
    int codePointCount = input.codePointCount(0, input.length());
    if (codePointCount <= maxLength) return input;

    int endIndex = input.offsetByCodePoints(0, maxLength);
    String result = input.substring(0, endIndex);

    while (!result.isEmpty()) {
      char last = result.charAt(result.length() - 1);
      if (!Character.isWhitespace(last) && isValidCharacter(last)) break;
      result = result.substring(0, result.length() - 1);
    }

    return result;
  }

  /**
   * Checks whether a character is considered valid for inclusion in display
   * strings. Valid characters include letters, digits, underscores, hyphens,
   * dots, at symbols, spaces, and brackets.
   *
   * @param character The character to validate.
   * @return {@code true} if the character is valid, {@code false} otherwise.
   */
  public static boolean isValidCharacter(char character) {
    return Character.isLetterOrDigit(character)
        || character == '_'
        || character == '-'
        || character == '.'
        || character == '@'
        || character == ' '
        || character == '['
        || character == ']'
        || character == '('
        || character == ')';
  }

  /**
   * Joins multiple string elements into a single string separated by a
   * delimiter. This method is a simple alternative to {@link String#join(CharSequence, CharSequence...)}.
   *
   * <p>Example: join(", ", "a", "b", "c") → "a, b, c"
   *
   * @param delimiter The delimiter string to insert between elements.
   * @param elements  The string elements to join.
   * @return A joined string, or an empty string if no elements are provided.
   */
  @NonNull
  public static String joinStrings(@NonNull String delimiter, @NonNull String... elements) {
    if (elements.length == 0) return "";
    StringBuilder builder = new StringBuilder();
    for (int i = 0; i < elements.length; i++) {
      builder.append(elements[i]);
      if (i < elements.length - 1) builder.append(delimiter);
    }
    return builder.toString();
  }

  /**
   * Reverses the characters in a string. This method delegates to
   * {@link StringBuilder#reverse()} for efficient string reversal.
   *
   * <p>Example: "hello" → "olleh"
   *
   * @param input The string to reverse. May be null.
   * @return The reversed string, or null if the input is null.
   */
  @Nullable
  public static String reverseString(@Nullable String input) {
    if (input == null) return null;
    return new StringBuilder(input).reverse().toString();
  }

  /**
   * Capitalizes the first character of the input string. If the first character
   * is already uppercase, the original string is returned unchanged. If the
   * input is null or empty, null is returned.
   *
   * <p>Example: "hello" → "Hello", "World" → "World"
   *
   * @param input The string to capitalize. May be null.
   * @return The capitalized string, or null if input is null or empty.
   */
  @Nullable
  public static String capitalizeFirstLetter(@Nullable String input) {
    if (input == null || input.isEmpty()) return null;
    char first = input.charAt(0);
    if (Character.isUpperCase(first)) return input;
    return Character.toUpperCase(first)
        + input.substring(1);
  }

  /**
   * Capitalizes the first character of each word in a string, with words
   * separated by whitespace. This method trims leading and trailing whitespace
   * and splits the string by one or more spaces.
   *
   * <p>Example: "hello world" → "Hello World"
   *
   * @param input The string to capitalize word-by-word. May be null.
   * @return The capitalized string with each word starting with an uppercase
   * letter, or null if input is null or empty.
   */
  @Nullable
  public static String capitalizeWords(@Nullable String input) {
    if (input == null || input.trim().isEmpty()) return input;
    String[] words = input.trim().split("\\s+");
    StringBuilder builder = new StringBuilder();

    for (String word : words) {
      if (!word.isEmpty()) {
        char first = word.charAt(0);
        builder.append(Character.toUpperCase(first));
        if (word.length() > 1) {
          builder.append(word.substring(1));
        }
      }
      builder.append(" ");
    }

    return builder.toString().trim();
  }

  /**
   * Converts an HTML string to a Spanned object using compact conversion mode.
   * This method delegates to {@link Html#fromHtml(String, int)} with the
   * {@link Html#FROM_HTML_MODE_COMPACT} flag, which reduces line spacing for
   * a more compact layout.
   *
   * @param htmlString The HTML string to convert. Must not be null.
   * @return A {@link Spanned} object containing the rendered HTML content.
   * @see Html#fromHtml(String, int)
   */
  @NonNull
  public static Spanned fromHtmlStringToSpanned(@NonNull String htmlString) {
    return fromHtml(htmlString, FROM_HTML_MODE_COMPACT);
  }

  /**
   * Retrieves the content of a raw HTML file resource as a string. This method
   * delegates to {@link #convertRawHtmlFileToString(int)} for the actual file
   * reading logic.
   *
   * @param resId The resource ID of the raw HTML file (e.g., R.raw.document).
   * @return The HTML file content as a string.
   * @see #convertRawHtmlFileToString(int)
   */
  @NonNull
  public static String getHtmlString(int resId) {
    return convertRawHtmlFileToString(resId);
  }

  /**
   * Reads a raw resource file and returns its content as a single string.
   * The method uses a BufferedReader to read the file line by line and
   * concatenates each line without adding newline characters between them.
   *
   * <p>This method is typically used for loading HTML files stored in the
   * {@code res/raw/} directory.
   *
   * @param resourceId The resource ID of the raw file to read.
   * @return The file content as a string, or an empty string if an error occurs.
   * @see Resources#openRawResource(int)
   */
  @NonNull
  public static String convertRawHtmlFileToString(int resourceId) {
    StringBuilder builder = new StringBuilder();
    BaseApplication appContext = BaseApplication.globalInstance;
    Resources resources = appContext.getResources();
    try (
        InputStream inputStream = resources.openRawResource(resourceId);
        InputStreamReader inputStreamReader = new InputStreamReader(inputStream);
        BufferedReader reader = new BufferedReader(inputStreamReader)
    ) {
      String line;
      while ((line = reader.readLine()) != null) builder.append(line);
    } catch (Exception error) {
      logger.error("Error converting raw html file to string.", error);
    }

    return builder.toString();
  }

  /**
   * Counts the number of occurrences of a specific character in a string.
   * This method iterates through the input string and increments a counter
   * for each matching character.
   *
   * @param input     The string to search. May be null.
   * @param character The character to count. May be null.
   * @return The number of occurrences, or 0 if input or character is null.
   */
  public static int countOccurrences(@Nullable String input,
                                     @Nullable Character character) {
    if (input == null || character == null) return 0;
    int count = 0;
    for (int i = 0; i < input.length(); i++) {
      if (input.charAt(i) == character) count++;
    }

    return count;
  }

  /**
   * Removes all empty or whitespace-only lines from a multi-line string. The method
   * splits the input by newline characters, filters out lines that contain only
   * whitespace, and joins the remaining lines with newline separators.
   *
   * <p>The result is trimmed of leading and trailing whitespace.
   *
   * @param input The multi-line string to process. May be null.
   * @return The processed string with empty lines removed, or null if the input
   * is null or empty.
   */
  @Nullable
  public static String removeEmptyLines(@Nullable String input) {
    if (input == null || input.isEmpty()) return null;
    String[] lines = input.split("\n");
    StringBuilder builder = new StringBuilder();

    for (String line : lines) {
      if (!line.trim().isEmpty()) {
        builder.append(line).append("\n");
      }
    }

    return builder.toString().trim();
  }

  /**
   * Formats a numeric view count into a compact, human-readable string using
   * metric suffixes (K, M, B, T). The method rounds values based on magnitude
   * and uses one decimal place for values that are not whole numbers.
   *
   * <p>Examples:
   * <ul>
   * <li>999 → "999"</li>
   * <li>1000 → "1K"</li>
   * <li>1500 → "1.5K"</li>
   * <li>1,200,000 → "1.2M"</li>
   * </ul>
   *
   * @param count The view count to format.
   * @return A formatted string with the appropriate metric suffix.
   */
  @NonNull
  public static String formatViewCounts(long count) {
    if (count < 1000) return String.valueOf(count);
    String[] units = {"K", "M", "B", "T"};

    double value = count;
    int unitIndex = -1;

    while (value >= 1000 && unitIndex < units.length - 1) {
      value /= 1000;
      unitIndex++;
    }

    if (value % 1 == 0) return ((int) value) + units[unitIndex];
    Locale locale = Locale.getDefault();
    return String.format(locale, "%.1f%s", value, units[unitIndex]);
  }

  /**
   * Converts ASCII digits in the given value to the native digit set of the
   * supplied locale, leaving all other characters untouched. Supports Hindi,
   * Sanskrit, Bengali, Thai, Burmese, and Khmer numeral systems; any other
   * locale returns the input unchanged. Returns the original value if it is
   * {@code null}, empty, or the locale is {@code null}.
   *
   * @param value  The string whose digits should be localized.
   * @param locale The locale whose numeral system should be applied.
   * @return The value with digits replaced by the locale's native numerals, or
   * the original value if no conversion applies.
   */
  @NonNull
  public static String formatLocaleDigits(@NonNull String value,
                                          @NonNull Locale locale) {
    if (value == null || value.isEmpty() || locale == null) {
      return value;
    }

    String language = locale.getLanguage();
    String digits = switch (language) {
      case "hi", "sa", "ne" -> "०१२३४५६७८९";
      case "bn" -> "০১২৩৪৫৬৭৮৯";
      case "th" -> "๐๑๒๓๔๕๖๗๘๙";
      case "my" -> "၀၁၂၃၄၅၆၇၈၉";
      case "km" -> "០១២៣៤៥៦៧៨៩";
      case "zh" -> "〇一二三四五六七八九";
      default -> "0123456789";
    };

    if ("0123456789".equals(digits)) {
      return value;
    }

    StringBuilder result = new StringBuilder(value.length());
    for (char c : value.toCharArray()) {
      if (c >= '0' && c <= '9') {
        result.append(digits.charAt(c - '0'));
      } else {
        result.append(c);
      }
    }

    return result.toString();
  }

  @NonNull
  public static Locale locale(@NonNull Context context) {
    try {
      if (!context.getResources().getConfiguration().getLocales().isEmpty()) {
        return context.getResources().getConfiguration().getLocales().get(0);
      }
    } catch (Exception ignored) {
    }
    return Locale.getDefault();
  }

  /**
   * Resolves the active {@link Locale} from the given view's context. Delegates
   * to {@link #locale(Context)}, allowing callers that already hold a view to
   * skip extracting the context manually.
   *
   * @param view The view whose context supplies the configuration.
   * @return The primary locale from the view's context, never {@code null}.
   */
  @NonNull
  public static Locale locale(@NonNull View view) {
    return locale(view.getContext());
  }

  /**
   * Returns the given text with its digits converted to the locale's native
   * numeral system. Returns the input unchanged if it is {@code null} or empty.
   * The locale is resolved from the supplied context.
   *
   * @param context The context used to resolve the locale.
   * @param raw     The text whose digits should be localized.
   * @return The localized text, or the original value if no conversion applies.
   */
  @NonNull
  public static String text(@NonNull Context context,
                            @NonNull String raw) {
    if (raw == null || raw.isEmpty()) return raw;
    return formatLocaleDigits(raw, locale(context));
  }

  /**
   * Returns the given text with its digits converted to the locale's native
   * numeral system. Returns the input unchanged if it is {@code null} or empty.
   * The locale is resolved from the supplied view's context.
   *
   * @param view The view used to resolve the locale.
   * @param raw  The text whose digits should be localized.
   * @return The localized text, or the original value if no conversion applies.
   */
  @NonNull
  public static String text(@NonNull View view,
                            @NonNull String raw) {
    if (raw == null || raw.isEmpty()) return raw;
    return formatLocaleDigits(raw, locale(view));
  }

  /**
   * Returns the given character sequence with its digits converted to the
   * locale's native numeral system. Returns an empty string if the input is
   * {@code null} or has zero length. The locale is resolved from the supplied
   * context.
   *
   * @param context The context used to resolve the locale.
   * @param raw     The character sequence whose digits should be localized.
   * @return The localized text, or an empty string if the input is empty.
   */
  @NonNull
  public static String text(@NonNull Context context,
                            @NonNull CharSequence raw) {
    if (raw == null || raw.length() == 0) return "";
    return formatLocaleDigits(raw.toString(), locale(context));
  }

  /**
   * Returns a {@link CharSequence} with its digits localized to the view's
   * active locale, preserving any existing spans where possible. Only locales
   * whose numeral systems differ from ASCII digits — Hindi, Sanskrit, Nepali,
   * Bengali, Thai, Burmese, Khmer, and Chinese — trigger conversion; all other
   * locales return the input unchanged to avoid unnecessary allocation. When
   * conversion applies, the input is wrapped or reused as a
   * {@link android.text.SpannableStringBuilder} and its contents are replaced
   * in place with the localized digits.
   *
   * @param view The view used to resolve the locale.
   * @param raw  The character sequence whose digits should be localized.
   * @return The localized character sequence, or the original input if no
   * conversion applies or it is empty.
   */
  @NonNull
  public static CharSequence span(@NonNull View view,
                                  @NonNull CharSequence raw) {
    if (raw == null || raw.length() == 0) return raw == null ? "" : raw;
    Locale loc = locale(view);
    String language = loc.getLanguage();
    boolean converts;
    switch (language) {
      case "hi", "sa", "ne", "bn", "th", "my", "km", "zh" -> converts = true;
      default -> converts = false;
    }
    if (!converts) return raw;
    android.text.SpannableStringBuilder sb =
        raw instanceof android.text.SpannableStringBuilder
            ? (android.text.SpannableStringBuilder) raw
            : new android.text.SpannableStringBuilder(raw);
    sb.replace(0, sb.length(), formatLocaleDigits(sb.toString(), loc));
    return sb;
  }

  /**
   * Sets the given text on the target {@link TextView} after localizing its
   * digits to the view's active locale. No-op if the input is {@code null} or
   * empty, leaving any existing text untouched.
   *
   * @param textView The view to receive the localized text.
   * @param raw      The text whose digits should be localized.
   */
  public static void setText(@NonNull TextView textView,
                             @NonNull String raw) {
    if (raw == null || raw.isEmpty()) return;
    textView.setText(formatLocaleDigits(raw, locale(textView)));
  }

  /**
   * Configures the character counter of a {@link TextInputLayout} to render its
   * digits in the specified locale. This method installs a custom
   * {@link TransformationMethod} on the internal counter {@link TextView} that
   * automatically localizes the text (e.g., "0 / 500") whenever it is updated
   * by the Material components' library.
   *
   * @param inputLayout The text input layout whose counter should be localized.
   * @param locale      The locale whose numeral system should be applied.
   */
  public static void setupLocalizedCounter(@NonNull TextInputLayout inputLayout,
                                           @NonNull Locale locale) {
    TextView counterView = findCounterView(inputLayout);
    if (counterView != null) {
      counterView.setTransformationMethod(new TransformationMethod() {
        @Override
        public CharSequence getTransformation(CharSequence source, View view) {
          if (source == null) return null;
          return formatLocaleDigits(source.toString(), locale);
        }

        @Override
        public void onFocusChanged(View view, CharSequence sourceText,
                                   boolean focused, int direction,
                                   Rect previouslyFocusedRect) {
        }
      });
    }
  }

  /**
   * Recursively searches for the internal counter TextView within a ViewGroup.
   * It identifies the counter by its resource entry name "textinput_counter",
   * as this view does not have a public resource ID in the Material library.
   *
   * @param group The ViewGroup to search within.
   * @return The counter TextView if found, otherwise null.
   */
  @Nullable
  private static TextView findCounterView(@NonNull ViewGroup group) {
    int count = group.getChildCount();
    for (int i = 0; i < count; i++) {
      View child = group.getChildAt(i);
      if (child instanceof TextView && !(child instanceof EditText)) {
        if (child.getId() != View.NO_ID) {
          try {
            String entryName = group.getResources().getResourceEntryName(child.getId());
            if ("textinput_counter".equals(entryName)) {
              return (TextView) child;
            }
          } catch (Exception ignored) {
          }
        }
      } else if (child instanceof ViewGroup) {
        TextView found = findCounterView((ViewGroup) child);
        if (found != null) return found;
      }
    }
    return null;
  }
}
