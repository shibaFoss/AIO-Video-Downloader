package sysModules.sysPlayer.data;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.tubeaio.R;

import java.util.List;

import coreUtils.library.strings.StringHelper;
import sysModules.sysPlayer.source.MediaSourceType;

public final class MediaRows {

  @NonNull
  public static final String UNTITLED_PREFIX =
      StringHelper.getText(R.string.label_unknown_playlist);

  private MediaRows() {}

  public static int normalizeOrdinals(@NonNull List<PlayerTrackRow> rows) {
    int changed = 0;
    for (int index = 0; index < rows.size(); index++) {
      final PlayerTrackRow row = rows.get(index);
      if (row == null) continue;
      if (row.ordinal != index) {
        row.ordinal = index;
        changed++;
      }
    }
    return changed;
  }

  public static boolean isPlayable(@Nullable PlayerTrackRow row) {
    if (row == null) return false;
    if (row.missing) return false;
    final MediaSourceType type = MediaSourceType.fromStored(row.type);
    if (type == null) return false;
    if (!type.isLocal()) return true;
    return row.trackId != null && !row.trackId.trim().isEmpty();
  }

  @NonNull
  public static String defaultQueueName(int existingCount) {
    return UNTITLED_PREFIX + (existingCount + 1);
  }

  public static boolean isDuplicateName(@Nullable String candidate,
                                        @Nullable String existing,
                                        boolean caseInsensitive) {
    if (candidate == null || existing == null) return false;
    final String left = candidate.trim();
    final String right = existing.trim();
    if (left.isEmpty() || right.isEmpty()) return false;
    return caseInsensitive
        ? left.equalsIgnoreCase(right)
        : left.equals(right);
  }
}
