package coreUtils.library.networks;

import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;

public enum ConnectionType {
	WIFI,
	CELLULAR,
	ETHERNET,
	BLUETOOTH,
	VPN,
	NONE,
	UNKNOWN;
	
	@NonNull
	public static ConnectionType fromCapabilities(@NonNull NetworkCapabilities caps) {
		if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return WIFI;
		if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) return CELLULAR;
		if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) return ETHERNET;
		if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) return BLUETOOTH;
		if (caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) return VPN;
		return UNKNOWN;
	}
}
