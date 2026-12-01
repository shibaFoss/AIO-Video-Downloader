package coreUtils.library.media;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.util.concurrent.atomic.AtomicReference;

import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;

public final class Vid2AudioConverter {

  private static final LoggerUtils logger = LoggerUtils.from(Vid2AudioConverter.class);
  private static final int MIN_BUFFER_BYTES = 1024 * 1024;
  private final Object extractionLock = new Object();
  private volatile ThreadTask<String, Integer> conversionTask;

  public void extractAudio(@Nullable LifecycleOwner owner,
                           @NonNull String inputFile,
                           @NonNull String outputFile,
                           @NonNull ConversionListener listener) {
    if (owner != null) {
      Lifecycle.State currentState = owner.getLifecycle().getCurrentState();
      if (currentState == Lifecycle.State.DESTROYED) {
        logger.warning("Not extracting: the lifecycle owner is already destroyed.");
        ThreadTask.executeOnMainThread(() ->
          listener.onFailure("The screen is gone; extraction was not started."));
        return;
      }
    }

    logger.debug("Starting audio extraction. Input: " +
      inputFile + ", Output: " + outputFile);

    ThreadTask<String, Integer> previous = conversionTask;
    if (previous != null) {
      logger.warning("Cancelling the in-flight extraction " +
        "before starting a new one.");
      previous.cancel();
    }

    AtomicReference<ThreadTask<String, Integer>> ownTask = new AtomicReference<>();
    ThreadTask<String, Integer> task = new ThreadTask.Builder<String, Integer>()
        .withLifecycle(owner)
        .withBackgroundTask(
            callback -> performExtraction(ownTask, inputFile, outputFile, callback))
        .withProgressTask(listener::onProgress)
        .withResultTask(listener::onSuccess)
        .withErrorTask(error -> {
          String message = describe(error);
          logger.error("Audio extraction failed: " + message, error);
          listener.onFailure(message);
        })
        .build();

    ownTask.set(task);
    conversionTask = task;
    task.start();
  }

  private String performExtraction(AtomicReference<ThreadTask<String, Integer>> ownTask,
                                   String inputFile, String outputFile,
                                   ThreadTask.ProgressCallback<Integer> callback) {
    synchronized (extractionLock) {
      MediaExtractor extractor = new MediaExtractor();
      MediaMuxer muxer = null;
      FileOutputStream fos = null;
      boolean outputOpened = false;
      boolean success = false;

      try {
        File sourceFile = new File(inputFile);
        File destFile = new File(outputFile);

        if (!sourceFile.exists()) {
          throw new RuntimeException("Source file does not exist: " + inputFile);
        }
        
        if (sourceFile.getCanonicalFile().equals(destFile.getCanonicalFile())) {
          throw new RuntimeException(
            "Input and output must be different files: " + inputFile
          );
        }

        throwIfCancelled(ownTask);

        extractor.setDataSource(inputFile);

        int audioTrackIndex = -1;
        MediaFormat format = null;

        int trackCount = extractor.getTrackCount();
        for (int i = 0; i < trackCount; i++) {
          MediaFormat trackFormat = extractor.getTrackFormat(i);
          String trackMime = trackFormat.getString(MediaFormat.KEY_MIME);
          if (trackMime != null && trackMime.startsWith("audio/")) {
            audioTrackIndex = i;
            format = trackFormat;
            extractor.selectTrack(i);
            logger.debug("Selected audio track #" + i + " with MIME: " + trackMime);
            break;
          }
        }

        if (audioTrackIndex == -1 || format == null) {
          throw new RuntimeException("No audio track found in: " + inputFile);
        }

        String mime = format.getString(MediaFormat.KEY_MIME);
        boolean isMp3 = "audio/mpeg".equals(mime);
        int newTrackIndex = -1;

        if (isMp3) {
          logger.debug("Detected MP3. Using raw extraction.");
          fos = new FileOutputStream(outputFile);
          outputOpened = true;
        } else {
          int muxerFormat;
          if ("audio/aac".equals(mime) || "audio/mp4a-latm".equals(mime)) {
            muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4;
          } else if ("audio/opus".equals(mime) || "audio/vorbis".equals(mime)) {
            muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM;
          } else {
            throw new RuntimeException(
              "Unsupported audio MIME type for extraction: " + mime
            );
          }

          muxer = new MediaMuxer(outputFile, muxerFormat);
          outputOpened = true;
          newTrackIndex = muxer.addTrack(format);
          muxer.start();
          logger.debug("Muxing started. Output format: " + muxerFormat);
        }
        
        String keyMaxInputSize = MediaFormat.KEY_MAX_INPUT_SIZE;
        int reportedMax = format.getInteger(keyMaxInputSize, MIN_BUFFER_BYTES);
        ByteBuffer buffer = ByteBuffer.allocate(Math.max(reportedMax, MIN_BUFFER_BYTES));
        MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();

        long durationUs = format.getLong(MediaFormat.KEY_DURATION, 0);
        int lastReportedProgress = -1;

        while (true) {
          throwIfCancelled(ownTask);

          buffer.clear();
          int sampleSize = extractor.readSampleData(buffer, 0);
          if (sampleSize < 0) {
            logger.debug("Reached end of stream.");
            break;
          }
          if (sampleSize > buffer.capacity()) {
            throw new RuntimeException("Sample of " + sampleSize
                + " bytes does not fit the read buffer of " + buffer.capacity() + " bytes");
          }

          int sampleFlags = extractor.getSampleFlags();
          if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_ENCRYPTED) != 0) {
            throw new RuntimeException(
                "Protected (DRM) content cannot be extracted: " + mime);
          }

          if (isMp3) {
            fos.write(buffer.array(), 0, sampleSize);
          } else {
            bufferInfo.offset = 0;
            bufferInfo.size = sampleSize;
            bufferInfo.presentationTimeUs = extractor.getSampleTime();
            bufferInfo.flags = 0;
            if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
              bufferInfo.flags |= MediaCodec.BUFFER_FLAG_KEY_FRAME;
            }
            if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
              bufferInfo.flags |= MediaCodec.BUFFER_FLAG_PARTIAL_FRAME;
            }

            muxer.writeSampleData(newTrackIndex, buffer, bufferInfo);
          }

          int progress = progressAt(extractor.getSampleTime(), durationUs);
          if (progress != lastReportedProgress) {
            callback.onProgress(progress);
            lastReportedProgress = progress;
          }

          if (!extractor.advance()) {
            logger.debug("Extractor reported end of stream.");
            break;
          }
        }

        if (muxer != null) {
          muxer.stop();
        }

        if (new File(outputFile).length() == 0) {
          throw new RuntimeException("No audio data was extracted from: " + inputFile);
        }

        if (lastReportedProgress != 100) {
          callback.onProgress(100);
        }

        logger.debug("Extraction successful. File saved: " + outputFile);
        success = true;
        return outputFile;

      } catch (Exception error) {
        throw wrap(error);
      } finally {
        releaseQuietly(extractor);
        releaseQuietly(muxer);
        closeQuietly(fos);
        if (!success && outputOpened) {
          deleteQuietly(outputFile);
        }
      }
    }
  }

  public void cancel() {
    ThreadTask<String, Integer> task = conversionTask;
    if (task != null) {
      task.cancel();
    }
  }

  private static void throwIfCancelled(AtomicReference<ThreadTask<String, Integer>> ownTask) {
    ThreadTask<String, Integer> task = ownTask.get();
    if (task != null && task.isCancelled()) {
      logger.warning("Extraction cancelled by user or lifecycle.");
      throw new RuntimeException("Audio extraction cancelled");
    }
  }

  private static int progressAt(long sampleTimeUs, long durationUs) {
    if (durationUs <= 0 || sampleTimeUs < 0) return 0;
    long progress = (sampleTimeUs * 100) / durationUs;
    if (progress <= 0) return 0;
    return progress >= 100 ? 100 : (int) progress;
  }

  private static RuntimeException wrap(@NonNull Throwable error) {
    String message = error.getMessage();
    if (error instanceof RuntimeException && message != null && !message.isEmpty()) {
      return (RuntimeException) error;
    }
    return new RuntimeException(describe(error), error);
  }

  private static String describe(@NonNull Throwable error) {
    String message = error.getMessage();
    return message == null || message.isEmpty()
        ? error.getClass().getSimpleName()
        : message;
  }

  private static void releaseQuietly(@Nullable MediaExtractor extractor) {
    if (extractor == null) return;
    try {
      extractor.release();
    } catch (Exception error) {
      logger.warning("MediaExtractor release failed", error);
    }
  }

  private static void releaseQuietly(@Nullable MediaMuxer muxer) {
    if (muxer == null) return;
    try {
      muxer.release();
    } catch (Exception error) {
      logger.warning("MediaMuxer release failed", error);
    }
  }

  private static void closeQuietly(@Nullable FileOutputStream fos) {
    if (fos == null) return;
    try {
      fos.close();
    } catch (Exception error) {
      logger.warning("Closing the output failed", error);
    }
  }

  private static void deleteQuietly(@NonNull String path) {
    try {
      File file = new File(path);
      if (!file.exists()) return;
      if (file.delete()) {
        logger.debug("Deleted partial output: " + path);
      } else {
        logger.warning("Could not delete partial output: " + path);
      }
    } catch (Exception error) {
      logger.warning("Could not delete partial output: " + path, error);
    }
  }

  public interface ConversionListener {
    void onProgress(int progress);
    void onSuccess(String outputFile);
    void onFailure(String errorMessage);
  }
}
