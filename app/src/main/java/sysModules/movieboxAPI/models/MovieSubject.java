package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Comprehensive data model representing a movie or TV show subject with full
 * metadata. This class contains all information about a content item including
 * basic details, ratings, genres, cast, dubs, seasons (for TV shows), and
 * resource detectors for streaming availability.
 *
 * <p>The {@code id} uniquely identifies the subject. The {@code name} is the
 * title of the movie or show. The {@code poster} is the URL to the main poster
 * image. Additional fields include description, rating (default "8.5"), year
 * (default "2026"), genres list, TV show flag, total seasons, duration, cast
 * list, dubs list (defaults to English and Hindi), season list, and resource
 * detectors for streaming sources.
 *
 * <p>All list fields are initialized to empty ArrayLists and sanitized to
 * empty lists if null to prevent null pointer exceptions during iteration.
 * String fields are sanitized to default values if null. Includes equals,
 * hashCode, and toString implementations for proper object handling.
 *
 * @see CastMember
 * @see SeasonInfo
 * @see ResourceDetector
 * @see #getId()
 * @see #getName()
 * @see #isTvShow()
 * @see #getSeasonList()
 */
public class MovieSubject {
  private String id;
  private String name;
  private String poster;
  private String description = "";
  private String rating = "8.5";
  private String year = "2026";
  private List<String> genres = new ArrayList<>();
  private boolean isTvShow = false;
  private int totalSeasons = 1;
  private String duration = "120 min";
  private List<CastMember> cast = new ArrayList<>();
  private List<String> dubs = new ArrayList<>(Arrays.asList("English", "Hindi"));
  private List<SeasonInfo> seasonList = new ArrayList<>();
  private List<ResourceDetector> resourceDetectors = new ArrayList<>();

  public MovieSubject() {}

  public MovieSubject(String id, String name, String poster, String description,
                      String rating, String year, List<String> genres, boolean isTvShow,
                      int totalSeasons, String duration, List<CastMember> cast,
                      List<String> dubs, List<SeasonInfo> seasonList,
                      List<ResourceDetector> resourceDetectors) {
    this.id = id;
    this.name = name;
    this.poster = poster;
    this.description = description != null ? description : "";
    this.rating = rating != null ? rating : "8.5";
    this.year = year != null ? year : "2026";
    this.genres = genres != null ? genres : new ArrayList<>();
    this.isTvShow = isTvShow;
    this.totalSeasons = totalSeasons;
    this.duration = duration != null ? duration : "120 min";
    this.cast = cast != null ? cast : new ArrayList<>();
    this.dubs = dubs != null ? dubs : new ArrayList<>(Arrays.asList("English", "Hindi"));
    this.seasonList = seasonList != null ? seasonList : new ArrayList<>();
    this.resourceDetectors = resourceDetectors != null ? resourceDetectors : new ArrayList<>();
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getPoster() {
    return poster;
  }

  public void setPoster(String poster) {
    this.poster = poster;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description != null ? description : "";
  }

  public String getRating() {
    return rating;
  }

  public void setRating(String rating) {
    this.rating = rating != null ? rating : "8.5";
  }

  public String getYear() {
    return year;
  }

  public void setYear(String year) {
    this.year = year != null ? year : "2026";
  }

  public List<String> getGenres() {
    return genres;
  }

  public void setGenres(List<String> genres) {
    this.genres = genres != null ? genres : new ArrayList<>();
  }

  public boolean isTvShow() {
    return isTvShow;
  }

  public void setTvShow(boolean tvShow) {
    isTvShow = tvShow;
  }

  public int getTotalSeasons() {
    return totalSeasons;
  }

  public void setTotalSeasons(int totalSeasons) {
    this.totalSeasons = totalSeasons;
  }

  public String getDuration() {
    return duration;
  }

  public void setDuration(String duration) {
    this.duration = duration != null ? duration : "120 min";
  }

  public List<CastMember> getCast() {
    return cast;
  }

  public void setCast(List<CastMember> cast) {
    this.cast = cast != null ? cast : new ArrayList<>();
  }

  public List<String> getDubs() {
    return dubs;
  }

  public void setDubs(List<String> dubs) {
    this.dubs = dubs != null ? dubs : new ArrayList<>(Arrays.asList("English", "Hindi"));
  }

  public List<SeasonInfo> getSeasonList() {
    return seasonList;
  }

  public void setSeasonList(List<SeasonInfo> seasonList) {
    this.seasonList = seasonList != null ? seasonList : new ArrayList<>();
  }

  public List<ResourceDetector> getResourceDetectors() {
    return resourceDetectors;
  }

  public void setResourceDetectors(List<ResourceDetector> resourceDetectors) {
    this.resourceDetectors = resourceDetectors != null ? resourceDetectors : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    MovieSubject that = (MovieSubject) o;
    return isTvShow == that.isTvShow &&
        totalSeasons == that.totalSeasons &&
        Objects.equals(id, that.id) &&
        Objects.equals(name, that.name) &&
        Objects.equals(poster, that.poster) &&
        Objects.equals(description, that.description) &&
        Objects.equals(rating, that.rating) &&
        Objects.equals(year, that.year) &&
        Objects.equals(genres, that.genres) &&
        Objects.equals(duration, that.duration) &&
        Objects.equals(cast, that.cast) &&
        Objects.equals(dubs, that.dubs) &&
        Objects.equals(seasonList, that.seasonList) &&
        Objects.equals(resourceDetectors, that.resourceDetectors);
  }

  @Override
  public int hashCode() {
    return Objects.hash(id, name, poster, description, rating, year, genres,
        isTvShow, totalSeasons, duration, cast, dubs, seasonList,
        resourceDetectors);
  }

  @NonNull
  @Override
  public String toString() {
    return "MovieSubject{" +
        "id='" + id + '\'' +
        ", name='" + name + '\'' +
        ", poster='" + poster + '\'' +
        ", description='" + description + '\'' +
        ", rating='" + rating + '\'' +
        ", year='" + year + '\'' +
        ", genres=" + genres +
        ", isTvShow=" + isTvShow +
        ", totalSeasons=" + totalSeasons +
        ", duration='" + duration + '\'' +
        ", cast=" + cast +
        ", dubs=" + dubs +
        ", seasonList=" + seasonList +
        ", resourceDetectors=" + resourceDetectors +
        '}';
  }
}