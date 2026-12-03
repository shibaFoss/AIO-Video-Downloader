package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a video stream item available for playback.
 * This class contains the quality label, stream URL, file size, and
 * optional cookie string required for accessing the stream.
 *
 * <p>The {@code quality} field indicates the video resolution or quality
 * label (e.g., "1080p", "720p", "4K"). The {@code url} field holds the
 * streaming URL. The {@code size} field is the file size in human-readable
 * format, defaulting to "1.2 GB" if not provided. The {@code cookie} field
 * may contain authentication cookies required for secure stream access.
 *
 * <p>String fields are sanitized to default values if null to prevent
 * null pointer exceptions. Includes equals, hashCode, and toString
 * implementations for proper object handling and debugging.
 *
 * @see PlayInfo
 * @see #getQuality()
 * @see #getUrl()
 * @see #getSize()
 * @see #getCookie()
 */
public class StreamItem {
  private String quality;
  private String url;
  private String size = "1.2 GB";
  private String cookie = "";

  public StreamItem() {}

  public StreamItem(String quality, String url, String size, String cookie) {
    this.quality = quality;
    this.url = url;
    this.size = size != null ? size : "1.2 GB";
    this.cookie = cookie != null ? cookie : "";
  }

  public String getQuality() {
    return quality;
  }

  public void setQuality(String quality) {
    this.quality = quality;
  }

  public String getUrl() {
    return url;
  }

  public void setUrl(String url) {
    this.url = url;
  }

  public String getSize() {
    return size;
  }

  public void setSize(String size) {
    this.size = size != null ? size : "1.2 GB";
  }

  public String getCookie() {
    return cookie;
  }

  public void setCookie(String cookie) {
    this.cookie = cookie != null ? cookie : "";
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    StreamItem that = (StreamItem) o;
    return Objects.equals(quality, that.quality) &&
        Objects.equals(url, that.url) &&
        Objects.equals(size, that.size) &&
        Objects.equals(cookie, that.cookie);
  }

  @Override
  public int hashCode() {
    return Objects.hash(quality, url, size, cookie);
  }

  @NonNull
  @Override
  public String toString() {
    return "StreamItem{" +
        "quality='" + quality + '\'' +
        ", url='" + url + '\'' +
        ", size='" + size + '\'' +
        ", cookie='" + cookie + '\'' +
        '}';
  }
}