package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.io.IOException;
import java.util.Objects;

import com.nextgen.R;

/**
 * The taxonomy of failures a source can produce.
 *
 * <p>The distinction that matters is between a failure that will fail again the same way
 * and a failure that a fresh attempt might get past. A signed link that has expired and a
 * host that is briefly unreachable look identical to a player, and treating them the same
 * either retries forever or gives up too early.
 */
public final class SourceError {

  public enum Kind {
    /** The source cannot be resolved at all: no such item, no provider, no playable stream. */
    NOT_RESOLVABLE,
    /** The source resolved but carries nothing playable. */
    EMPTY,
    /** A previously resolved payload is no longer valid, typically a signed link that expired. */
    EXPIRED_PAYLOAD,
    /** The provider refused the request. */
    AUTHORISATION,
    /** The device cannot decode the media: a codec or a container it does not have. */
    UNSUPPORTED_FORMAT,
    /** A network or server hiccup that a retry might get past. */
    TRANSIENT
  }

  @NonNull private final Kind kind;
  @Nullable private final Throwable cause;

  private SourceError(@NonNull Kind kind, @Nullable Throwable cause) {
    this.kind = kind;
    this.cause = cause;
  }

  @NonNull
  public static SourceError of(@NonNull Kind kind) {
    return new SourceError(kind, null);
  }

  @NonNull
  public static SourceError of(@NonNull Kind kind, @Nullable Throwable cause) {
    return new SourceError(kind, cause);
  }

  /**
   * The kind of failure a lookup failed with.
   *
   * <p>A network that is not there is worth another attempt. A video that does not
   * exist is not, and trying again only wastes the network and the user's time.
   */
  @NonNull
  public static SourceError ofLookupFailure(@NonNull Throwable failure) {
    return of(isNetworkFailure(failure) ? Kind.TRANSIENT : Kind.NOT_RESOLVABLE, failure);
  }

  /**
   * Whether a failure is a network one, somewhere in its causes.
   */
  private static boolean isNetworkFailure(@Nullable Throwable failure) {
    Throwable current = failure;
    int guard = 0;
    while (current != null && guard < 8) {
      if (current instanceof IOException) return true;
      current = current.getCause();
      guard++;
    }
    return false;
  }

  @NonNull
  public Kind kind() {
    return kind;
  }

  @Nullable
  public Throwable cause() {
    return cause;
  }

  /**
   * Whether the payload has to be thrown away and rebuilt before trying again.
   *
   * <p>A signed link that has expired is worth asking for once more, because the
   * new link is a different one. A refusal is not: the same request with the
   * same rights is refused the same way.
   */
  public boolean needsReresolve() {
    return kind == Kind.EXPIRED_PAYLOAD;
  }

  /**
   * Whether trying the very same thing again could work.
   *
   * <p>Only a hiccup qualifies. A link that has gone, a request that was
   * refused, and a codec the device does not have will all fail exactly the
   * same way the next time, so trying again only wastes the user's time and the
   * network.
   */
  public boolean isRetryable() {
    return kind == Kind.TRANSIENT;
  }

  /**
   * The message that says what went wrong.
   *
   * <p>The module knows which failure it is and which words fit it. The caller
   * shows the message. This is the string resource and not the text, so that the
   * caller can show it in the viewer's own language.
   */
  @StringRes
  public int reasonRes() {
    switch (kind) {
      case UNSUPPORTED_FORMAT:
        return R.string.player_error_unsupported_format;
      case EXPIRED_PAYLOAD:
        return R.string.player_error_expired;
      case AUTHORISATION:
        return R.string.player_error_denied;
      case TRANSIENT:
        return R.string.player_error_network;
      case EMPTY:
        return R.string.player_error_empty;
      case NOT_RESOLVABLE:
      default:
        return R.string.player_error_not_found;
    }
  }

  /**
   * Whether the failure is about the media itself rather than about getting to it.
   *
   * <p>This is the difference between "there is no such item" and "this item
   * cannot be played on this device". A caller that shows the reason needs to
   * tell them apart.
   */
  public boolean isAboutTheMedia() {
    return kind == Kind.UNSUPPORTED_FORMAT || kind == Kind.EMPTY;
  }

  @NonNull
  public String message() {
    if (cause == null) return kind.name();
    final String detail = cause.getMessage();
    return detail == null || detail.trim().isEmpty()
        ? kind.name()
        : kind.name() + ": " + detail.trim();
  }

  @Override
  public boolean equals(Object other) {
    if (this == other) return true;
    if (!(other instanceof SourceError error)) return false;
    return kind == error.kind;
  }

  @Override
  public int hashCode() {
    return Objects.hash(kind);
  }

  @NonNull
  @Override
  public String toString() {
    return "SourceError(" + message() + ")";
  }
}
