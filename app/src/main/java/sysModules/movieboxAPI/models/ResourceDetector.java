package sysModules.movieboxAPI.models;

import androidx.annotation.NonNull;

import java.util.Objects;

/**
 * Data model representing a resource detector for streaming availability.
 * This class links a movie or TV show to a specific streaming platform or
 * resource where it can be watched, identified by a resource ID and name.
 *
 * <p>The {@code resourceId} uniquely identifies the streaming platform or
 * resource (e.g., "netflix", "prime", "hotstar"). The {@code name} provides
 * the human-readable display name of the platform (e.g., "Netflix",
 * "Amazon Prime Video", "Disney+ Hotstar").
 *
 * <p>Resource detectors are used to show where a movie or show is available
 * for streaming, allowing users to quickly find playback sources for content.
 *
 * <p>This class provides a default constructor for deserialization and a
 * parameterized constructor for convenience. It includes equals, hashCode,
 * and toString implementations for proper object handling and debugging.
 *
 * @see MovieSubject
 * @see #getResourceId()
 * @see #getName()
 */
public class ResourceDetector {
  private String resourceId;
  private String name;

  public ResourceDetector() {}

  public ResourceDetector(String resourceId, String name) {
    this.resourceId = resourceId;
    this.name = name;
  }

  public String getResourceId() {
    return resourceId;
  }

  public void setResourceId(String resourceId) {
    this.resourceId = resourceId;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    ResourceDetector that = (ResourceDetector) o;
    return Objects.equals(resourceId, that.resourceId) &&
        Objects.equals(name, that.name);
  }

  @Override
  public int hashCode() {
    return Objects.hash(resourceId, name);
  }

  @NonNull
  @Override
  public String toString() {
    return "ResourceDetector{" +
        "resourceId='" + resourceId + '\'' +
        ", name='" + name + '\'' +
        '}';
  }
}