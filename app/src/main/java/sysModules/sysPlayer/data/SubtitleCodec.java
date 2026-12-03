package sysModules.sysPlayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;

import sysModules.sysPlayer.source.MediaSubtitle;

public final class SubtitleCodec {

  private static final char FIELD = '\u001F';
  private static final char RECORD = '\n';
  private static final char ESCAPE = '\u001E';

  private SubtitleCodec() {}

  @NonNull
  public static String encode(@Nullable List<MediaSubtitle> subtitles) {
    if (subtitles == null || subtitles.isEmpty()) return "";
    final StringBuilder builder = new StringBuilder();
    for (final MediaSubtitle subtitle : subtitles) {
      if (subtitle == null || subtitle.url().isEmpty()) continue;
      if (builder.length() > 0) builder.append(RECORD);
      builder.append(escape(subtitle.languageTag())).append(FIELD)
          .append(escape(subtitle.label())).append(FIELD)
          .append(escape(subtitle.mimeType())).append(FIELD)
          .append(escape(subtitle.url()));
    }
    return builder.toString();
  }

  @NonNull
  public static List<MediaSubtitle> decode(@Nullable String encoded) {
    if (encoded == null || encoded.isEmpty()) return new ArrayList<>();
    final List<MediaSubtitle> result = new ArrayList<>();
    for (final String record : splitRecords(encoded)) {
      if (record.isEmpty()) continue;
      final String[] parts = splitFields(record);
      if (parts.length < 4) continue;
      final String url = unescape(parts[3]);
      if (url.isEmpty()) continue;
      result.add(new MediaSubtitle(url, unescape(parts[0]), unescape(parts[1]),
          unescape(parts[2])));
    }
    return result;
  }

  @NonNull
  private static List<String> splitRecords(@NonNull String encoded) {
    final List<String> records = new ArrayList<>();
    final StringBuilder current = new StringBuilder();
    for (int i = 0; i < encoded.length(); i++) {
      final char c = encoded.charAt(i);
      if (c == ESCAPE && i + 1 < encoded.length()) {
        current.append(c).append(encoded.charAt(i + 1));
        i++;
        continue;
      }
      if (c == RECORD) {
        records.add(current.toString());
        current.setLength(0);
        continue;
      }
      current.append(c);
    }
    records.add(current.toString());
    return records;
  }

  @NonNull
  private static String[] splitFields(@NonNull String record) {
    final List<String> fields = new ArrayList<>();
    final StringBuilder current = new StringBuilder();
    for (int i = 0; i < record.length(); i++) {
      final char c = record.charAt(i);
      if (c == ESCAPE && i + 1 < record.length()) {
        current.append(c).append(record.charAt(i + 1));
        i++;
        continue;
      }
      if (c == FIELD) {
        fields.add(current.toString());
        current.setLength(0);
        continue;
      }
      current.append(c);
    }
    fields.add(current.toString());
    return fields.toArray(new String[0]);
  }

  @NonNull
  private static String escape(@Nullable String value) {
    if (value == null) return "";
    final StringBuilder builder = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      if (c == FIELD || c == RECORD) {
        builder.append(ESCAPE).append(c);
        continue;
      }
      builder.append(c);
    }
    return builder.toString();
  }

  @NonNull
  private static String unescape(@Nullable String value) {
    if (value == null) return "";
    final StringBuilder builder = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      if (c == ESCAPE && i + 1 < value.length()) {
        final char next = value.charAt(i + 1);
        if (next == FIELD || next == RECORD) {
          builder.append(next);
          i++;
          continue;
        }
      }
      builder.append(c);
    }
    return builder.toString();
  }
}
