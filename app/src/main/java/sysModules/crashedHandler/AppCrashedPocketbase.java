package sysModules.crashedHandler;

import androidx.annotation.NonNull;

import org.json.JSONException;
import org.json.JSONObject;

import coreUtils.library.process.LoggerUtils;
import dataRepo.dbManager.PocketBaseClient;

public final class AppCrashedPocketbase extends PocketBaseClient {

  private static final String COLLECTION_NAME = "appCrashes";
  private static final String FILED_DEVICE_ID = "deviceId";
  private static final String FIELD_ANDROID_VERSION = "androidVersion";
  private static final String FIELD_APP_VERSION = "appVersion";
  private static final String FIELD_USER_COUNTRY = "userCountry";
  private static final String FIELD_STACKTRACE = "stackStrace";
  private static final String FIELD_USER_MESSAGE = "userMessage";
  private static final String FIELD_CRASH_TIMESTAMP = "crashTimestamp";
  private static final String FIELD_DETAILED_INFO = "detailedInfo";
  private final LoggerUtils logger = LoggerUtils.from(getClass());

  @NonNull
  @Override
  protected String getCollectionName() {
    return COLLECTION_NAME;
  }

  public JSONObject sendCrashInfoToServer(AppCrashedInfo crashInfo) throws JSONException {
    JSONObject payload = new JSONObject();
    payload.put(FILED_DEVICE_ID, crashInfo.getDeviceId());
    payload.put(FIELD_ANDROID_VERSION, crashInfo.getAndroidVersion());
    payload.put(FIELD_APP_VERSION, crashInfo.getApplicationVersion());
    payload.put(FIELD_USER_COUNTRY, crashInfo.getUserCountry());
    payload.put(FIELD_STACKTRACE, crashInfo.getStackStraceInfo());
    payload.put(FIELD_USER_MESSAGE, crashInfo.getUserGivenMessage());
    payload.put(FIELD_CRASH_TIMESTAMP, crashInfo.getCrashTimestamp());
    payload.put(FIELD_DETAILED_INFO, crashInfo.getDetailedInfo());
    return post(payload);
  }
}
