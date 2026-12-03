package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Data container for playback information including available video streams
 * and subtitle tracks for a movie or episode. This class holds two lists:
 * {@link StreamItem} objects representing different video quality options,
 * and {@link SubtitleItem} objects representing available subtitle tracks.
 *
 * <p>The {@code streamList} contains video streams with varying resolutions,
 * formats, and bitrates. The {@code subTitleList} contains subtitle tracks
 * with different language codes and formats (SRT, VTT, etc.).
 *
 * <p>Both lists are initialized to empty ArrayLists to prevent null pointer
 * exceptions during iteration. The constructor and setters both sanitize
 * null inputs to empty lists, ensuring the lists are never null.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see StreamItem
 * @see SubtitleItem
 * @see #getStreamList()
 * @see #getSubTitleList()
 */
public class PlayInfo {
  private List<StreamItem> streamList = new ArrayList<>();
  private List<SubtitleItem> subTitleList = new ArrayList<>();

  public PlayInfo() {}

  public PlayInfo(List<StreamItem> streamList, List<SubtitleItem> subTitleList) {
    this.streamList = streamList != null ? streamList : new ArrayList<>();
    this.subTitleList = subTitleList != null ? subTitleList : new ArrayList<>();
  }

  public List<StreamItem> getStreamList() {
    return streamList;
  }

  public void setStreamList(List<StreamItem> streamList) {
    this.streamList = streamList != null ? streamList : new ArrayList<>();
  }

  public List<SubtitleItem> getSubTitleList() {
    return subTitleList;
  }

  public void setSubTitleList(List<SubtitleItem> subTitleList) {
    this.subTitleList = subTitleList != null ? subTitleList : new ArrayList<>();
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    PlayInfo playInfo = (PlayInfo) o;
    return Objects.equals(streamList, playInfo.streamList) &&
        Objects.equals(subTitleList, playInfo.subTitleList);
  }

  @Override
  public int hashCode() {
    return Objects.hash(streamList, subTitleList);
  }

  @NonNull
  @Override
  public String toString() {
    return "PlayInfo{" +
        "streamList=" + streamList +
        ", subTitleList=" + subTitleList +
        '}';
  }
}