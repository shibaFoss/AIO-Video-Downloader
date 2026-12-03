package sysModules.sysPlayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

public final class JsonMapper {

  private JsonMapper() {}

  @NonNull
  static String write(@NonNull Map<String, ?> values) {
    final StringBuilder builder = new StringBuilder();
    builder.append('{');
    boolean first = true;
    for (final Map.Entry<String, ?> entry : values.entrySet()) {
      if (entry.getKey() == null) continue;
      if (!first) builder.append(',');
      first = false;
      builder.append('"');
      escape(builder, entry.getKey());
      builder.append("\":");
      writeValue(builder, entry.getValue());
    }
    builder.append('}');
    return builder.toString();
  }

  @NonNull
  static Map<String, Object> read(@Nullable String json) {
    final Map<String, Object> result = new LinkedHashMap<>();
    if (json == null) return result;
    final String trimmed = json.trim();
    if (trimmed.isEmpty() || trimmed.charAt(0) != '{') return result;
    try {
      final Cursor cursor = new Cursor(trimmed);
      cursor.expect('{');
      if (cursor.peek() == '}') return result;
      while (true) {
        final String key = cursor.readString();
        cursor.expect(':');
        result.put(key, cursor.readValue());
        final char next = cursor.peek();
        if (next == ',') {
          cursor.next();
          continue;
        }
        break;
      }
      cursor.expect('}');
    } catch (RuntimeException ignored) {
      return new LinkedHashMap<>();
    }
    return result;
  }

  @NonNull
  static Map<String, String> readStrings(@Nullable Map<String, Object> source,
                                         @NonNull String key) {
    final Map<String, String> result = new LinkedHashMap<>();
    if (source == null) return result;
    final Object nested = source.get(key);
    if (!(nested instanceof Map)) return result;
    for (final Map.Entry<?, ?> entry : ((Map<?, ?>) nested).entrySet()) {
      if (entry.getKey() == null || entry.getValue() == null) continue;
      result.put(String.valueOf(entry.getKey()), String.valueOf(entry.getValue()));
    }
    return result;
  }

  @NonNull
  static String readString(@Nullable Map<String, Object> source,
                           @NonNull String key) {
    if (source == null) return "";
    final Object value = source.get(key);
    return value == null ? "" : String.valueOf(value);
  }

  private static void writeValue(@NonNull StringBuilder builder,
                                 @Nullable Object value) {
    if (value == null) {
      builder.append("null");
      return;
    }
    if (value instanceof Map) {
      builder.append('{');
      boolean first = true;
      for (final Map.Entry<?, ?> entry : ((Map<?, ?>) value).entrySet()) {
        if (entry.getKey() == null) continue;
        if (!first) builder.append(',');
        first = false;
        builder.append('"');
        escape(builder, String.valueOf(entry.getKey()));
        builder.append("\":");
        writeValue(builder, entry.getValue());
      }
      builder.append('}');
      return;
    }
    builder.append('"');
    escape(builder, String.valueOf(value));
    builder.append('"');
  }

  private static void escape(@NonNull StringBuilder builder,
                             @NonNull String value) {
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      switch (c) {
        case '"':
          builder.append("\\\"");
          break;
        case '\\':
          builder.append("\\\\");
          break;
        case '\n':
          builder.append("\\n");
          break;
        case '\r':
          builder.append("\\r");
          break;
        case '\t':
          builder.append("\\t");
          break;
        case '\b':
          builder.append("\\b");
          break;
        case '\f':
          builder.append("\\f");
          break;
        default:
          if (c < 0x20) {
            builder.append(String.format("\\u%04x", (int) c));
          } else {
            builder.append(c);
          }
          break;
      }
    }
  }

  private static final class Cursor {

    private final String source;
    private int index;

    Cursor(@NonNull String source) {
      this.source = source;
    }

    char peek() {
      if (index >= source.length()) return '\0';
      return source.charAt(index);
    }

    void next() {
      index++;
    }

    void expect(char expected) {
      if (peek() != expected) {
        throw new IllegalStateException(
            "Expected " + expected + " at " + index + " in " + source);
      }
      index++;
    }

    @NonNull
    String readString() {
      expect('"');
      final StringBuilder builder = new StringBuilder();
      while (index < source.length()) {
        final char c = source.charAt(index++);
        if (c == '"') return builder.toString();
        if (c != '\\') {
          builder.append(c);
          continue;
        }
        if (index >= source.length()) break;
        final char escaped = source.charAt(index++);
        switch (escaped) {
          case '"':
            builder.append('"');
            break;
          case '\\':
            builder.append('\\');
            break;
          case '/':
            builder.append('/');
            break;
          case 'n':
            builder.append('\n');
            break;
          case 'r':
            builder.append('\r');
            break;
          case 't':
            builder.append('\t');
            break;
          case 'b':
            builder.append('\b');
            break;
          case 'f':
            builder.append('\f');
            break;
          case 'u':
            builder.append(readUnicode());
            break;
          default:
            builder.append(escaped);
            break;
        }
      }
      throw new IllegalStateException("Unterminated string in " + source);
    }

    @NonNull
    Object readValue() {
      final char c = peek();
      if (c == '"') return readString();
      if (c == '{') {
        final Map<String, Object> nested = new LinkedHashMap<>();
        index++;
        if (peek() == '}') {
          index++;
          return nested;
        }
        while (true) {
          final String key = readString();
          expect(':');
          nested.put(key, readValue());
          if (peek() == ',') {
            index++;
            continue;
          }
          break;
        }
        expect('}');
        return nested;
      }
      if (c == 'n' && source.startsWith("null", index)) {
        index += 4;
        return "";
      }
      final int start = index;
      while (index < source.length() &&
          ",}] \t\r\n".indexOf(source.charAt(index)) < 0) {
        index++;
      }
      if (start == index) {
        throw new IllegalStateException("Empty value in " + source);
      }
      return source.substring(start, index);
    }

    private char readUnicode() {
      if (index + 4 > source.length()) {
        throw new IllegalStateException("Truncated escape in " + source);
      }
      final String hex = source.substring(index, index + 4);
      index += 4;
      try {
        return (char) Integer.parseInt(hex, 16);
      } catch (NumberFormatException failure) {
        throw new IllegalStateException("Bad escape in " + source, failure);
      }
    }
  }
}
