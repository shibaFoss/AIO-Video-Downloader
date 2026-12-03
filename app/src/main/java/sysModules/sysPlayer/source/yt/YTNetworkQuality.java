package sysModules.sysPlayer.source.yt;

import static android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED;
import static android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED;
import static android.net.NetworkCapabilities.TRANSPORT_CELLULAR;
import static android.net.NetworkCapabilities.TRANSPORT_ETHERNET;
import static android.net.NetworkCapabilities.TRANSPORT_VPN;
import static android.net.NetworkCapabilities.TRANSPORT_WIFI;
import static android.net.NetworkCapabilities.TRANSPORT_WIFI_AWARE;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

public final class YTNetworkQuality {

  private YTNetworkQuality() {}

  public static int ceilingFor(@NonNull Context context) {
    String sysCode = Context.CONNECTIVITY_SERVICE;
    Object systemService = context.getSystemService(sysCode);
    final ConnectivityManager manager = (ConnectivityManager) systemService;

    if (manager == null) return 0;
    final Network network = manager.getActiveNetwork();

    if (network == null) return 0;
    final NetworkCapabilities capabilities =
        manager.getNetworkCapabilities(network);
    if (capabilities == null) return 0;

    if (!capabilities.hasTransport(TRANSPORT_VPN))
      return ceilingFor(capabilities);

    return ceilingBeneathVpn(manager, capabilities);
  }

  public static int ceilingFor(@Nullable NetworkCapabilities capabilities) {
    if (capabilities == null) return 0;
    return ceilingFor(capabilities.hasTransport(TRANSPORT_ETHERNET),
        capabilities.hasTransport(TRANSPORT_WIFI)
            || capabilities.hasTransport(TRANSPORT_WIFI_AWARE),
        capabilities.hasTransport(TRANSPORT_CELLULAR),
        !capabilities.hasCapability(NET_CAPABILITY_NOT_METERED),
        capabilities.hasCapability(NET_CAPABILITY_VALIDATED));
  }

  public static int ceilingFor(boolean ethernet, boolean wifi, boolean cellular,
                               boolean metered, boolean validated) {
    if (!validated) return YTQualityPolicy.CEILING_MOBILE_DATA;
    if (ethernet || wifi) return YTQualityPolicy.CEILING_UNMETERED;
    if (cellular) {
      return metered
          ? YTQualityPolicy.CEILING_METERED
          : YTQualityPolicy.CEILING_MOBILE_DATA;
    }
    return 0;
  }

  private static int ceilingBeneathVpn(@NonNull ConnectivityManager manager,
                                       @NonNull NetworkCapabilities vpn) {
    int best = 0;
    for (final Network candidate : manager.getAllNetworks()) {
      final NetworkCapabilities other = manager.getNetworkCapabilities(candidate);
      if (other == null || other.hasTransport(TRANSPORT_VPN)) continue;
      if (!other.hasCapability(NET_CAPABILITY_VALIDATED)) continue;
      if (other.equals(vpn)) continue;
      final int ceiling = ceilingFor(other);
      if (ceiling > best) best = ceiling;
    }
    return best;
  }
}
