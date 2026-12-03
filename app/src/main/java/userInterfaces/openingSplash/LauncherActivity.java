package userInterfaces.openingSplash;

import android.content.Intent;
import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.nextgen.R;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.DeviceInfoUtils;
import coreUtils.library.process.VersionInfo;
import dataRepo.appConfigs.AppConfigs;
import dataRepo.appConfigs.AppConfigsRepo;
import dataRepo.dbManager.ObjectBoxHelper;
import dataRepo.userDetails.AppUserRepo;
import io.objectbox.Box;
import sysModules.crashedHandler.AppCrashedInfo;
import userInterface.appCrashed.AppCrashedActivity;

public class LauncherActivity extends AppCompatActivity {
	
	@SuppressWarnings({"MismatchedReadAndWriteOfArray", "DataFlowIssue"})
	private static void makeAppCrash() {
		String[] all = new String[10];
		String string = all[11];
	}
	
	@SuppressWarnings("deprecation")
	@Override
	public void onCreate(@Nullable Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		AppConfigs appConfig = AppConfigsRepo.getConfig();
		if (appConfig.hasAppCrashedRecently) {
			appConfig.hasAppCrashedRecently = false;
			appConfig.save();
			
			Box<AppCrashedInfo> crashedInfoBox = ObjectBoxHelper.getAppCrashedInfoBox();
			long boxId = AppCrashedInfo.APP_CRASHED_OBJECT_BOX_ID;
			AppCrashedInfo crashedInfo = crashedInfoBox.get(boxId);
			
			Intent intent = new Intent(this, AppCrashedActivity.class);
			intent.putExtra(AppCrashedActivity.CRASHED_INFO_INTENT_KEY, crashedInfo);
			intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
			overridePendingTransition(R.anim.anim_fade_enter, R.anim.anim_fade_exit);
			startActivity(intent);
			finish();
		} else {
			Intent intent = new Intent(this, OpeningActivity.class);
			intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
			overridePendingTransition(R.anim.anim_fade_enter, R.anim.anim_fade_exit);
			startActivity(intent);
			finish();
		}
	}
	
	@SuppressWarnings("deprecation")
	private boolean debugTestLaunch() {
		AppCrashedInfo crashedInfo = new AppCrashedInfo();
		BaseApplication appContext = BaseApplication.globalInstance;
		crashedInfo.setDeviceId(AppUserRepo.getUser().userDeviceId);
		crashedInfo.setUserCountry(AppUserRepo.getUser().countryCode);
		crashedInfo.setApplicationVersion(VersionInfo.getVersionName(appContext));
		crashedInfo.setDetailedInfo(DeviceInfoUtils.getDeviceInformation());
		
		Intent intent = new Intent(this, userInterface.appUpdater.AppUpdaterActivity.class);
		intent.putExtra(AppCrashedActivity.CRASHED_INFO_INTENT_KEY, crashedInfo);
		intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
		overridePendingTransition(R.anim.anim_fade_enter, R.anim.anim_fade_exit);
		startActivity(intent);
		finish();
		return true;
	}
}
