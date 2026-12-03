package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Comprehensive data model representing a user's profile information.
 * This class contains all user account details including personal information,
 * VIP membership status, activity counts, and various user metrics.
 *
 * <p>The {@code username}, {@code nickname}, {@code avatar}, and {@code email}
 * fields hold the user's personal information. The {@code vip} field indicates
 * VIP membership status (0 = non-VIP, 1+ = VIP tier). The {@code userId} uniquely
 * identifies the user. {@code vipExpire} and {@code vipDaysLeft} track VIP
 * membership expiration and remaining days. {@code vipPoint} tracks loyalty points.
 * Activity counters include {@code wantToSeeCount}, {@code haveSeenCount}, and
 * {@code favoriteCount} for watchlist and engagement tracking.
 *
 * <p>All string fields are sanitized to empty strings if null to prevent
 * null pointer exceptions. Numeric fields default to 0. Includes equals,
 * hashCode, and toString implementations for proper object handling.
 *
 * @see AuthResponse
 * @see UserInfoResponse
 * @see #getUsername()
 * @see #getVip()
 * @see #getUserId()
 */
public class UserProfile {
  private String username = "";
  private String nickname = "";
  private String avatar = "";
  private String email = "";
  private int vip = 0;
  private String userId = "";
  private String vipExpire = "";
  private int vipDaysLeft = 0;
  private int vipPoint = 0;
  private int wantToSeeCount = 0;
  private int haveSeenCount = 0;
  private int favoriteCount = 0;

  public UserProfile() {}

  public UserProfile(String username, String nickname, String avatar, String email,
                     int vip, String userId, String vipExpire, int vipDaysLeft,
                     int vipPoint, int wantToSeeCount, int haveSeenCount, int favoriteCount) {
    this.username = username != null ? username : "";
    this.nickname = nickname != null ? nickname : "";
    this.avatar = avatar != null ? avatar : "";
    this.email = email != null ? email : "";
    this.vip = vip;
    this.userId = userId != null ? userId : "";
    this.vipExpire = vipExpire != null ? vipExpire : "";
    this.vipDaysLeft = vipDaysLeft;
    this.vipPoint = vipPoint;
    this.wantToSeeCount = wantToSeeCount;
    this.haveSeenCount = haveSeenCount;
    this.favoriteCount = favoriteCount;
  }

  public String getUsername() {
    return username;
  }

  public void setUsername(String username) {
    this.username = username != null ? username : "";
  }

  public String getNickname() {
    return nickname;
  }

  public void setNickname(String nickname) {
    this.nickname = nickname != null ? nickname : "";
  }

  public String getAvatar() {
    return avatar;
  }

  public void setAvatar(String avatar) {
    this.avatar = avatar != null ? avatar : "";
  }

  public String getEmail() {
    return email;
  }

  public void setEmail(String email) {
    this.email = email != null ? email : "";
  }

  public int getVip() {
    return vip;
  }

  public void setVip(int vip) {
    this.vip = vip;
  }

  public String getUserId() {
    return userId;
  }

  public void setUserId(String userId) {
    this.userId = userId != null ? userId : "";
  }

  public String getVipExpire() {
    return vipExpire;
  }

  public void setVipExpire(String vipExpire) {
    this.vipExpire = vipExpire != null ? vipExpire : "";
  }

  public int getVipDaysLeft() {
    return vipDaysLeft;
  }

  public void setVipDaysLeft(int vipDaysLeft) {
    this.vipDaysLeft = vipDaysLeft;
  }

  public int getVipPoint() {
    return vipPoint;
  }

  public void setVipPoint(int vipPoint) {
    this.vipPoint = vipPoint;
  }

  public int getWantToSeeCount() {
    return wantToSeeCount;
  }

  public void setWantToSeeCount(int wantToSeeCount) {
    this.wantToSeeCount = wantToSeeCount;
  }

  public int getHaveSeenCount() {
    return haveSeenCount;
  }

  public void setHaveSeenCount(int haveSeenCount) {
    this.haveSeenCount = haveSeenCount;
  }

  public int getFavoriteCount() {
    return favoriteCount;
  }

  public void setFavoriteCount(int favoriteCount) {
    this.favoriteCount = favoriteCount;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    UserProfile that = (UserProfile) o;
    return vip == that.vip &&
        vipDaysLeft == that.vipDaysLeft &&
        vipPoint == that.vipPoint &&
        wantToSeeCount == that.wantToSeeCount &&
        haveSeenCount == that.haveSeenCount &&
        favoriteCount == that.favoriteCount &&
        Objects.equals(username, that.username) &&
        Objects.equals(nickname, that.nickname) &&
        Objects.equals(avatar, that.avatar) &&
        Objects.equals(email, that.email) &&
        Objects.equals(userId, that.userId) &&
        Objects.equals(vipExpire, that.vipExpire);
  }

  @Override
  public int hashCode() {
    return Objects.hash(username, nickname, avatar, email, vip, userId, vipExpire,
        vipDaysLeft, vipPoint, wantToSeeCount, haveSeenCount, favoriteCount);
  }

  @NonNull
  @Override
  public String toString() {
    return "UserProfile{" +
        "username='" + username + '\'' +
        ", nickname='" + nickname + '\'' +
        ", avatar='" + avatar + '\'' +
        ", email='" + email + '\'' +
        ", vip=" + vip +
        ", userId='" + userId + '\'' +
        ", vipExpire='" + vipExpire + '\'' +
        ", vipDaysLeft=" + vipDaysLeft +
        ", vipPoint=" + vipPoint +
        ", wantToSeeCount=" + wantToSeeCount +
        ", haveSeenCount=" + haveSeenCount +
        ", favoriteCount=" + favoriteCount +
        '}';
  }
}