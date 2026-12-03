package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data model representing a television season with a list of episodes.
 * This class contains the season number and the list of episodes within
 * that season, providing complete season structure for TV series.
 *
 * <p>The {@code season} field indicates the season number (e.g., 1, 2, 3).
 * The {@code episodeList} contains {@link EpisodeInfo} objects for each
 * episode in the season, initialized to an empty ArrayList to prevent
 * null pointer exceptions during iteration. The constructor and setter
 * sanitize null inputs to empty lists.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see EpisodeInfo
 * @see MovieSubject
 * @see #getSeason()
 * @see #getEpisodeList()
 */
public class SeasonInfo {
  private int season;
  private List<EpisodeInfo> episodeList = new ArrayList<>();

  public SeasonInfo() {}

  public SeasonInfo(int season, List<EpisodeInfo> episodeList) {
    this.season = season;
    this.episodeList = episodeList != null ? episodeList : new ArrayList<>();
  }

  public int getSeason() {
    return season;
  }

  public void setSeason(int season) {
    this.season = season;
  }

  public List<EpisodeInfo> getEpisodeList() {
    return episodeList;
  }

  public void setEpisodeList(List<EpisodeInfo> episodeList) {
    this.episodeList = episodeList != null ? episodeList : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    SeasonInfo that = (SeasonInfo) o;
    return season == that.season &&
        Objects.equals(episodeList, that.episodeList);
  }

  @Override
  public int hashCode() {
    return Objects.hash(season, episodeList);
  }

  @NonNull
  @Override
  public String toString() {
    return "SeasonInfo{" +
        "season=" + season +
        ", episodeList=" + episodeList +
        '}';
  }
}
