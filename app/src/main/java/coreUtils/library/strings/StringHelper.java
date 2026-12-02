package coreUtils.library.strings;

import static android.text.Html.FROM_HTML_MODE_COMPACT;
import static android.text.Html.fromHtml;

import android.content.Context;
import android.content.res.Resources;
import android.text.Spanned;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Random;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LocaleHelper;
import coreUtils.library.process.LoggerUtils;

public final class StringHelper {
	
	private static final LoggerUtils logger = LoggerUtils.from(StringHelper.class);
	private static final Random SECURE_RANDOM = new SecureRandom();
	
	private StringHelper() {}
	
	@Nullable
	public static String removeDuplicateSlashes(@Nullable String input) {
		if (input == null) return null;
		return input.replaceAll("/{2,}", "/");
	}
	
	@NonNull
	public static String getText(@StringRes int resId) {
		BaseApplication appContext = BaseApplication.getInstance();
		if (appContext == null) return "";
		Context localizedContext = LocaleHelper.applySavedLanguage(appContext);
		return localizedContext.getString(resId);
	}
	
	@NonNull
	public static String getText(@StringRes int resId, @NonNull Object... args) {
		BaseApplication appContext = BaseApplication.getInstance();
		if (appContext == null) return "";
		Context localizedContext = LocaleHelper.applySavedLanguage(appContext);
		return localizedContext.getString(resId, args);
	}
	
	@NonNull
	public static String generateRandomString(int length, @NonNull String characters) {
		if (length <= 0) return "";
		if (characters == null || characters.isEmpty()) return "";
		StringBuilder builder = new StringBuilder(length);
		
		for (int i = 0; i < length; i++) {
			int index = SECURE_RANDOM.nextInt(characters.length());
			builder.append(characters.charAt(index));
		}
		return builder.toString();
	}
	
	@Nullable
	public static String safeCutString(@Nullable String input, int maxLength) {
		if (input == null) return null;
		if (maxLength < 0) return null;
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
	
	@NonNull
	public static String joinStrings(@NonNull String delimiter,
	                                 @NonNull String... elements) {
		if (elements.length == 0) return "";
		StringBuilder builder = new StringBuilder();
		for (int i = 0; i < elements.length; i++) {
			builder.append(elements[i]);
			if (i < elements.length - 1) builder.append(delimiter);
		}
		return builder.toString();
	}
	
	@Nullable
	public static String reverseString(@Nullable String input) {
		if (input == null) return null;
		int[] codePoints = input.codePoints().toArray();
		StringBuilder builder = new StringBuilder(input.length());
		for (int i = codePoints.length - 1; i >= 0; i--) {
			builder.appendCodePoint(codePoints[i]);
		}
		return builder.toString();
	}
	
	@Nullable
	public static String capitalizeFirstLetter(@Nullable String input) {
		if (input == null || input.isEmpty()) return null;
		int firstCodePoint = input.codePointAt(0);
		if (Character.isUpperCase(firstCodePoint)) return input;
		int firstLength = Character.charCount(firstCodePoint);
		return new String(Character.toChars(Character.toUpperCase(firstCodePoint)))
			+ input.substring(firstLength);
	}
	
	@Nullable
	public static String capitalizeWords(@Nullable String input) {
		if (input == null || input.trim().isEmpty()) return input;
		String[] words = input.trim().split("\\s+");
		StringBuilder builder = new StringBuilder();
		
		for (String word : words) {
			if (!word.isEmpty()) {
				int firstCodePoint = word.codePointAt(0);
				int firstLength = Character.charCount(firstCodePoint);
				builder.appendCodePoint(Character.toUpperCase(firstCodePoint));
				if (word.length() > firstLength) {
					builder.append(word.substring(firstLength));
				}
			}
			builder.append(" ");
		}
		
		return builder.toString().trim();
	}
	
	@NonNull
	public static Spanned fromHtmlStringToSpanned(@NonNull String htmlString) {
		return fromHtml(htmlString, FROM_HTML_MODE_COMPACT);
	}
	
	@NonNull
	public static String getHtmlString(int resId) {
		return convertRawHtmlFileToString(resId);
	}
	
	@NonNull
	public static String convertRawHtmlFileToString(int resourceId) {
		StringBuilder builder = new StringBuilder();
		BaseApplication appContext = BaseApplication.getInstance();
		Resources resources = appContext.getResources();
		try (
			InputStream inputStream = resources.openRawResource(resourceId);
			InputStreamReader inputStreamReader = new InputStreamReader(inputStream,
				StandardCharsets.UTF_8);
			BufferedReader reader = new BufferedReader(inputStreamReader)
		) {
			String line;
			while ((line = reader.readLine()) != null) builder.append(line);
		} catch (Exception error) {
			logger.error("Error converting raw html file to string.", error);
		}
		
		return builder.toString();
	}
	
	public static int countOccurrences(@Nullable String input,
	                                   @Nullable Character character) {
		if (input == null || character == null) return 0;
		int count = 0;
		for (int i = 0; i < input.length(); i++) {
			if (input.charAt(i) == character) count++;
		}
		
		return count;
	}
	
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
	
	@NonNull
	public static Locale locale(@NonNull View view) {
		return locale(view.getContext());
	}
	
	@NonNull
	public static String text(@NonNull Context context,
	                          @NonNull String raw) {
		if (raw == null || raw.isEmpty()) return raw;
		return formatLocaleDigits(raw, locale(context));
	}
	
	@NonNull
	public static String text(@NonNull View view,
	                          @NonNull String raw) {
		if (raw == null || raw.isEmpty()) return raw;
		return formatLocaleDigits(raw, locale(view));
	}
	
	@NonNull
	public static String text(@NonNull Context context,
	                          @NonNull CharSequence raw) {
		if (raw == null || raw.length() == 0) return "";
		return formatLocaleDigits(raw.toString(), locale(context));
	}
	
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
	
	public static void setText(@NonNull TextView textView,
	                           @NonNull String raw) {
		if (raw == null || raw.isEmpty()) return;
		textView.setText(formatLocaleDigits(raw, locale(textView)));
	}
}
