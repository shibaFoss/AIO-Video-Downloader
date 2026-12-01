package coreUtils.base;

import android.app.Application;
import android.content.Context;

public class BaseApplication extends Application {
	
	private static BaseApplication INSTANCE;
	
	public static BaseApplication getInstance() {
		return INSTANCE;
	}
	
	public static boolean isDebugBuild() {
		return false;
	}
}
