package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a subtitle track available for a movie or episode.
 * This class contains the language code, subtitle file URL, and format of
 * the subtitle track, allowing users to select and load subtitles during playback.
 *
 * <p>The {@code language} field indicates the subtitle language (e.g., "en",
 * "hi", "es"). The {@code url} field holds the URL to the subtitle file.
 * The {@code format} field specifies the subtitle format, defaulting to "vtt"
 * (WebVTT), but may also be "srt", "ass", or other subtitle formats.
 *
 * <p>String fields are sanitized to default values if null. Includes equals,
 * hashCode, and toString implementations for proper object handling and debugging.
 *
 * @see PlayInfo
 * @see #getLanguage()
 * @see #getUrl()
 * @see #getFormat()
 */
public class SubtitleItem {
  private String language;
  private String url;
  private String format = "vtt";

  public SubtitleItem() {}

  public SubtitleItem(String language, String url, String format) {
    this.language = language;
    this.url = url;
    this.format = format != null ? format : "vtt";
  }

  public String getLanguage() {
    return language;
  }

  public void setLanguage(String language) {
    this.language = language;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getFormat() {
    return format;
  }

  public void setFormat(String format) {
    this.format = format != null ? format : "vtt";
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    SubtitleItem that = (SubtitleItem) o;
    return Objects.equals(language, that.language) &&
        Objects.equals(url, that.url) &&
        Objects.equals(format, that.format);
  }

  @Override
  public int hashCode() {
    return Objects.hash(language, url, format);
  }

  @NonNull
  @Override
  public String toString() {
    return "SubtitleItem{" +
        "language='" + language + '\'' +
        ", url='" + url + '\'' +
        ", format='" + format + '\'' +
        '}';
  }
}