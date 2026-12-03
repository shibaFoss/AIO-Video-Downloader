package sysModules.sysPlayer.engine;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import androidx.media3.common.PlaybackException;

import coreUtils.library.process.LoggerUtils;
import sysModules.sysPlayer.source.SourceError;

public final class ErrorClassifier {

  private static final LoggerUtils logger = LoggerUtils.from(ErrorClassifier.class);

  private ErrorClassifier() {}

  @NonNull
  public static SourceError.Kind classify(int errorCode) {
    final SourceError.Kind kind = switch (errorCode) {
      case PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
          SourceError.Kind.AUTHORISATION;

      case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
           PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
           PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE,
           PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
           PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
           PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED ->
          SourceError.Kind.NOT_RESOLVABLE;

      case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
           PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
           PlaybackException.ERROR_CODE_DECODING_FAILED,
           PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
           PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES ->
          SourceError.Kind.UNSUPPORTED_FORMAT;
      default -> SourceError.Kind.TRANSIENT;
    };
    logger.info("Classified MediaPlayer error code " + errorCode + " as " + kind);
    return kind;
  }

  @NonNull
  public static SourceError toError(@NonNull Throwable failure) {
    final int status = httpStatusOf(failure);
    if (status > 0) {
      logger.info("Detected HTTP status " + status +
          " from failure: " + failure.getMessage());

      if (status == 401 || status == 403 || status == 410) {
        return SourceError.of(SourceError.Kind.EXPIRED_PAYLOAD, failure);
      }
      if (status >= 500) {
        return SourceError.of(SourceError.Kind.TRANSIENT, failure);
      }
      if (status == 404) {
        return SourceError.of(SourceError.Kind.NOT_RESOLVABLE, failure);
      }
    }

    if (failure instanceof PlaybackException playback) {
      final SourceError error = SourceError.of(classify(playback.errorCode), failure);
      logger.warning("Classified PlaybackException (code=" +
          playback.errorCode + "): " + failure.getMessage());
      return error;
    }

    logger.warning("Classified general failure as transient: " +
        failure.getClass().getSimpleName() + " - " + failure.getMessage());
    return SourceError.of(SourceError.Kind.TRANSIENT, failure);
  }

  static int httpStatusOf(@NonNull Throwable failure) {
    Throwable current = failure;
    int guard = 0;
    while (current != null && guard < 8) {
      final int status = statusIn(current.getMessage());
      if (status > 0) return status;
      current = current.getCause();
      guard++;
    }
    return 0;
  }

  private static int statusIn(@Nullable String message) {
    if (message == null) return 0;
    final int marker = message.indexOf("Response code: ");
    if (marker < 0) return 0;
    int index = marker + "Response code: ".length();
    int digits = 0;

    while (index < message.length() &&
        Character.isDigit(message.charAt(index))) {
      index++;
      digits++;
    }
    if (digits == 0) return 0;
    try {
      String substring = message.substring(marker +
          "Response code: ".length(), index);
      int status = Integer.parseInt(substring);
      logger.info("Parsed HTTP response code " + status + " from message");
      return status;

    } catch (NumberFormatException notANumber) {
      logger.error("Failed to parse HTTP status: " +
          notANumber.getMessage() + " in message: " + message);
      return 0;
    }
  }
}
