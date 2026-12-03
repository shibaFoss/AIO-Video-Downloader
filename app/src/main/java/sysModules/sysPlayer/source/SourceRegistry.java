package sysModules.sysPlayer.source;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import sysModules.sysPlayer.director.PlayMode;

/**
 * The sources the player knows about, and the one place a source is looked up.
 *
 * <p>Nothing anywhere asks what kind of item it is dealing with. A source is found
 * through its type and asked to do its job.
 */
public final class SourceRegistry implements SourceResolver {

  @NonNull private final Map<MediaSourceType, SourceFactory> factories =
      new EnumMap<>(MediaSourceType.class);

  /**
   * Adds a source. A source of a type that is already registered replaces it.
   */
  public void register(@NonNull SourceFactory factory) {
    factories.put(factory.type(), factory);
  }

  @Nullable
  public SourceFactory factory(@NonNull MediaSourceType type) {
    return factories.get(type);
  }

  @NonNull
  public Set<Capability> capabilitiesOf(@NonNull MediaSourceType type) {
    final SourceFactory factory = factories.get(type);
    return factory == null ? Set.of() : factory.capabilities();
  }

  @NonNull
  public Options optionsOf(@NonNull Descriptor descriptor, @NonNull Overrides overrides) {
    final SourceFactory factory = factories.get(descriptor.type());
    if (factory == null) return Options.empty();
    return factory.options(descriptor, overrides);
  }

  @NonNull
  public List<String> audioLanguagesOf(@NonNull Descriptor descriptor) {
    final SourceFactory factory = factories.get(descriptor.type());
    if (factory == null) return List.of();
    return factory.audioLanguages(descriptor);
  }

  /**
   * The kinds of item this registry can resolve.
   */
  @NonNull
  public Set<MediaSourceType> types() {
    return Set.copyOf(factories.keySet());
  }

  @Override
  public void resolve(@NonNull Context context,
                      @NonNull Descriptor descriptor,
                      @NonNull Overrides overrides,
                      @NonNull PlayMode playMode,
                      @NonNull QualityContext quality,
                      @NonNull Callback callback) {
    final SourceFactory factory = factories.get(descriptor.type());
    if (factory == null) {
      callback.onFailed(SourceError.of(SourceError.Kind.NOT_RESOLVABLE));
      return;
    }
    factory.materialize(context, descriptor, overrides, playMode, quality, callback);
  }

  @Override
  public void artworkOf(@NonNull Context context,
                        @NonNull Descriptor descriptor,
                        @NonNull SourceFactory.ArtworkCallback callback) {
    final SourceFactory factory = factories.get(descriptor.type());
    if (factory == null) {
      callback.onArtwork(null);
      return;
    }
    factory.artwork(context, descriptor, callback);
  }

  @Override
  public void invalidate(@NonNull Descriptor descriptor) {
    final SourceFactory factory = factories.get(descriptor.type());
    if (factory != null) factory.invalidate(descriptor);
  }
}
