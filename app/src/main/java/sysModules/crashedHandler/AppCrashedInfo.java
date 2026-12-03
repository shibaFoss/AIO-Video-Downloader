package sysModules.crashedHandler;

import java.io.Serializable;

import io.objectbox.annotation.Entity;
import io.objectbox.annotation.Id;

@Entity
public final class AppCrashedInfo implements Serializable {
  public static final long APP_CRASHED_OBJECT_BOX_ID = 1L;

  @Id(assignable = true)
  public long id = 0L;
  private String deviceId;
  private String androidVersion;
  private String userCountry;
  private String userGivenMessage;
  private String crashTimestamp;
  private String applicationVersion;
  private String stackStraceInfo;
  private String detailedInfo;

  public String getDeviceId() {
    return deviceId;
  }

  public void setDeviceId(String deviceId) {
    this.deviceId = deviceId;
  }

  public String getAndroidVersion() {
    return androidVersion;
  }

  public void setAndroidVersion(String androidVersion) {
    this.androidVersion = androidVersion;
  }

  public String getUserCountry() {
    return userCountry;
  }

  public void setUserCountry(String userCountry) {
    this.userCountry = userCountry;
  }

  public String getApplicationVersion() {
    return applicationVersion;
  }

  public void setApplicationVersion(String applicationVersion) {
    this.applicationVersion = applicationVersion;
  }

  public String getStackStraceInfo() {
    return stackStraceInfo;
  }

  public void setStackStraceInfo(String stackStraceInfo) {
    this.stackStraceInfo = stackStraceInfo;
  }

  public String getUserGivenMessage() {
    return userGivenMessage;
  }

  public void setUserGivenMessage(String userGivenMessage) {
    this.userGivenMessage = userGivenMessage;
  }

  public String getCrashTimestamp() {
    return crashTimestamp;
  }

  public void setCrashTimestamp(String crashTimestamp) {
    this.crashTimestamp = crashTimestamp;
  }

  public String getDetailedInfo() {
    return detailedInfo;
  }

  public void setDetailedInfo(String detailedInfo) {
    this.detailedInfo = detailedInfo;
  }
}
