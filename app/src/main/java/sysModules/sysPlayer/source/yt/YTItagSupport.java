package sysModules.sysPlayer.source.yt;

import androidx.annotation.Nullable;

import java.util.Set;

final class YTItagSupport {

  private static final Set<Integer> SUPPORTED_ITAGS = Set.of(
      17, 36, 18, 34, 35, 59, 78, 22, 37, 38, 43, 44, 45, 46, 171,
      172, 139, 140, 141, 249, 250, 251, 160, 133, 134, 135, 212,
      136, 298, 137, 299, 266, 278, 242, 243, 244, 245, 246, 247,
      248, 271, 272, 302, 303, 308, 313, 315);

  private YTItagSupport() {}

  static boolean isSupported(@Nullable Integer itagId) {
    return itagId == null || SUPPORTED_ITAGS.contains(itagId);
  }
}
