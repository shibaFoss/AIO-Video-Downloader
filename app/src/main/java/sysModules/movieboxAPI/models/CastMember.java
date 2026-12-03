package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a cast member (actor or crew) associated with a movie
 * or TV show. This class contains the person's name, their role in the production,
 * and optionally an avatar image URL.
 *
 * <p>The {@code name} field holds the full name of the cast member. The
 * {@code role} field indicates their character name or crew position, defaulting
 * to an empty string if not provided. The {@code avatar} field contains a URL
 * to the cast member's profile image, defaulting to an empty string if not
 * available.
 *
 * <p>Both string fields are sanitized to empty strings if null to prevent
 * null pointer exceptions. The name field may be null if not provided during
 * construction. Includes equals, hashCode, and toString implementations for
 * proper object handling and debugging.
 *
 * @see #getName()
 * @see #getRole()
 * @see #getAvatar()
 */
public class CastMember {
  private String name;
  private String role = "";
  private String avatar = "";

  public CastMember() {}

  public CastMember(String name, String role, String avatar) {
    this.name = name;
    this.role = role != null ? role : "";
    this.avatar = avatar != null ? avatar : "";
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public String getRole() {
    return role;
  }

  public void setRole(String role) {
    this.role = role != null ? role : "";
  }

  public String getAvatar() {
    return avatar;
  }

  public void setAvatar(String avatar) {
    this.avatar = avatar != null ? avatar : "";
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    CastMember that = (CastMember) o;
    return Objects.equals(name, that.name) &&
        Objects.equals(role, that.role) &&
        Objects.equals(avatar, that.avatar);
  }

  @Override
  public int hashCode() {
    return Objects.hash(name, role, avatar);
  }

  @NonNull
  @Override
  public String toString() {
    return "CastMember{" +
        "name='" + name + '\'' +
        ", role='" + role + '\'' +
        ", avatar='" + avatar + '\'' +
        '}';
  }
}