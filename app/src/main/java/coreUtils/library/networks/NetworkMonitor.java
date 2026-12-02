package coreUtils.library.networks;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;

import androidx.annotation.NonNull;

public final class NetworkMonitor {
	
	public interface Listener {
		void onAvailable(@NonNull ConnectionType type);
		
		void onLost();
		
		void onTypeChanged(@NonNull ConnectionType type);
	}
	
	@NonNull private final ConnectivityManager manager;
	@NonNull private final Listener listener;
	
	private final ConnectivityManager.NetworkCallback callback =
		new ConnectivityManager.NetworkCallback() {
			@Override
			public void onAvailable(@NonNull Network network) {
				listener.onAvailable(currentType());
			}
			
			@Override
			public void onLost(@NonNull Network network) {
				listener.onLost();
			}
			
			@Override
			public void onCapabilitiesChanged(@NonNull Network network,
			                                  @NonNull NetworkCapabilities caps) {
				listener.onTypeChanged(ConnectionType.fromCapabilities(caps));
			}
		};
	
	public NetworkMonitor(@NonNull Context context,
                        @NonNull Listener listener) {
		Context app = context.getApplicationContext();
		Context safe = app != null ? app : context;
		this.manager = (ConnectivityManager)
        safe.getSystemService(Context.CONNECTIVITY_SERVICE);
		this.listener = listener;
	}
	
	public void start() {
		NetworkRequest request = new NetworkRequest.Builder()
			.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
			.build();
		manager.registerNetworkCallback(request, callback);
	}
	
	public void stop() {
		try {
			manager.unregisterNetworkCallback(callback);
		} catch (IllegalArgumentException ignored) {
		}
	}
	
	@NonNull
	public ConnectionType currentType() {
		Network active = manager.getActiveNetwork();
		if (active == null) return ConnectionType.NONE;
		NetworkCapabilities caps = manager.getNetworkCapabilities(active);
		return caps == null ? ConnectionType.NONE : ConnectionType.fromCapabilities(caps);
	}
}
