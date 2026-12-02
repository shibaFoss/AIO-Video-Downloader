package coreUtils.library.networks;

import android.content.Context;
import android.net.Network;
import android.net.NetworkCapabilities;

import androidx.annotation.NonNull;

public final class ConnectivityManager {
	
	@NonNull
	private final android.net.ConnectivityManager manager;
	
	public ConnectivityManager(@NonNull Context context) {
		Context app = context.getApplicationContext();
		Context safe = app != null ? app : context;
		this.manager = (android.net.ConnectivityManager)
			safe.getSystemService(Context.CONNECTIVITY_SERVICE);
	}
	
	public boolean isConnected() {
		Network active = manager.getActiveNetwork();
		if (active == null) return false;
		NetworkCapabilities caps = manager.getNetworkCapabilities(active);
		return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
			&& caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
	}
	
	@NonNull
	public ConnectionType connectionType() {
		Network active = manager.getActiveNetwork();
		if (active == null) return ConnectionType.NONE;
		NetworkCapabilities caps = manager.getNetworkCapabilities(active);
		if (caps == null) return ConnectionType.NONE;
		return ConnectionType.fromCapabilities(caps);
	}
	
	public boolean isOnWifi() {return connectionType() == ConnectionType.WIFI;}
	
	public boolean isOnCellular() {return connectionType() == ConnectionType.CELLULAR;}
}
