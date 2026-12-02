package coreUtils.base;

import android.app.Application;

import com.tubeaio.BuildConfig;

import coreUtils.library.process.CrashLogWriter;

public class BaseApplication extends Application {
	private static BaseApplication INSTANCE;

	@Override
	public void onCreate() {
		super.onCreate();
		INSTANCE = this;
		CrashLogWriter.init(this);
	}

	
	public static BaseApplication getInstance() {
		return INSTANCE;
	}
	
	public static boolean isDebugBuild() {
		return BuildConfig.IS_DEBUG_MODE_ON;
	}
}
