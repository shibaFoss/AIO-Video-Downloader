package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a television episode within a season of a TV series.
 * This class contains episode metadata including unique identifier, title,
 * episode number, season number, duration, and a still image path.
 *
 * <p>The {@code episodeId} uniquely identifies the episode. The {@code title}
 * is the episode name. The {@code episodeNumber} and {@code seasonNumber}
 * indicate the episode's position within its season and the series overall.
 * The {@code duration} defaults to "45 min" if not provided, and the
 * {@code stillPath} provides the URL to the episode's promotional still image.
 *
 * <p>Both string fields are sanitized to default values if null. Includes
 * equals, hashCode, and toString implementations for proper object handling
 * and debugging.
 *
 * @see #getEpisodeId()
 * @see #getTitle()
 * @see #getEpisodeNumber()
 * @see #getSeasonNumber()
 */
public class Episode {
  private String episodeId;
  private String title;
  private int episodeNumber;
  private int seasonNumber;
  private String duration = "45 min";
  private String stillPath = "";

  public Episode() {}

  public Episode(String episodeId, String title, int episodeNumber, int seasonNumber,
                 String duration, String stillPath) {
    this.episodeId = episodeId;
    this.title = title;
    this.episodeNumber = episodeNumber;
    this.seasonNumber = seasonNumber;
    this.duration = duration != null ? duration : "45 min";
    this.stillPath = stillPath != null ? stillPath : "";
  }

  public String getEpisodeId() {
    return episodeId;
  }

  public void setEpisodeId(String episodeId) {
    this.episodeId = episodeId;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title;
  }

  public int getEpisodeNumber() {
    return episodeNumber;
  }

  public void setEpisodeNumber(int episodeNumber) {
    this.episodeNumber = episodeNumber;
  }

  public int getSeasonNumber() {
    return seasonNumber;
  }

  public void setSeasonNumber(int seasonNumber) {
    this.seasonNumber = seasonNumber;
  }

  public String getDuration() {
    return duration;
  }

  public void setDuration(String duration) {
    this.duration = duration != null ? duration : "45 min";
  }

  public String getStillPath() {
    return stillPath;
  }

  public void setStillPath(String stillPath) {
    this.stillPath = stillPath != null ? stillPath : "";
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    Episode episode = (Episode) o;
    return episodeNumber == episode.episodeNumber &&
        seasonNumber == episode.seasonNumber &&
        Objects.equals(episodeId, episode.episodeId) &&
        Objects.equals(title, episode.title) &&
        Objects.equals(duration, episode.duration) &&
        Objects.equals(stillPath, episode.stillPath);
  }

  @Override
  public int hashCode() {
    return Objects.hash(episodeId, title, episodeNumber, seasonNumber, duration, stillPath);
  }

  @NonNull
  @Override
  public String toString() {
    return "Episode{" +
        "episodeId='" + episodeId + '\'' +
        ", title='" + title + '\'' +
        ", episodeNumber=" + episodeNumber +
        ", seasonNumber=" + seasonNumber +
        ", duration='" + duration + '\'' +
        ", stillPath='" + stillPath + '\'' +
        '}';
  }
}
