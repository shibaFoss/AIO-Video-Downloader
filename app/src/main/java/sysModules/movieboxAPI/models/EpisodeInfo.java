package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing an episode within a season for TV series information.
 * This lightweight class contains the episode number, title, duration, and
 * promotional still image path. It is typically used in lists of episodes
 * within a season of a TV show.
 *
 * <p>The {@code episode} field indicates the episode number within the season.
 * The {@code title} is the episode name, defaulting to empty string if not
 * provided. The {@code duration} represents the episode length, and the
 * {@code stillPath} provides the URL to the episode's promotional still image.
 *
 * <p>All string fields are sanitized to empty strings if null to prevent
 * null pointer exceptions. Includes equals, hashCode, and toString
 * implementations for proper object handling and debugging.
 *
 * @see #getEpisode()
 * @see #getTitle()
 * @see #getDuration()
 * @see #getStillPath()
 */
public class EpisodeInfo {
  private int episode;
  private String title = "";
  private String duration = "";
  private String stillPath = "";

  public EpisodeInfo() {}

  public EpisodeInfo(int episode, String title, String duration, String stillPath) {
    this.episode = episode;
    this.title = title != null ? title : "";
    this.duration = duration != null ? duration : "";
    this.stillPath = stillPath != null ? stillPath : "";
  }

  public int getEpisode() {
    return episode;
  }

  public void setEpisode(int episode) {
    this.episode = episode;
  }

  public String getTitle() {
    return title;
  }

  public void setTitle(String title) {
    this.title = title != null ? title : "";
  }

  public String getDuration() {
    return duration;
  }

  public void setDuration(String duration) {
    this.duration = duration != null ? duration : "";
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
    EpisodeInfo that = (EpisodeInfo) o;
    return episode == that.episode &&
        Objects.equals(title, that.title) &&
        Objects.equals(duration, that.duration) &&
        Objects.equals(stillPath, that.stillPath);
  }

  @Override
  public int hashCode() {
    return Objects.hash(episode, title, duration, stillPath);
  }

  @NonNull
  @Override
  public String toString() {
    return "EpisodeInfo{" +
        "episode=" + episode +
        ", title='" + title + '\'' +
        ", duration='" + duration + '\'' +
        ", stillPath='" + stillPath + '\'' +
        '}';
  }
}