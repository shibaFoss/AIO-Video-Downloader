package coreUtils.library.media;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LifecycleOwner;

import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;

import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;

/**
 * Converter for extracting audio tracks from video files and saving them as
 * standalone audio files. This class uses Android's MediaExtractor and MediaMuxer
 * APIs to extract the first audio track found in an input media file.
 *
 * <p>The conversion process runs asynchronously via {@link ThreadTask} with
 * lifecycle awareness for automatic cancellation. Progress is reported through
 * a {@link ConversionListener} callback, and the operation can be canceled by
 * the user. Supported output formats include MP3 (raw extraction), AAC/MP4A in
 * MP4 container, and Opus/Vorbis in WebM container.
 *
 * <p>Usage example:
 * <pre>
 * Vid2AudioConverter converter = new Vid2AudioConverter();
 * converter.extractAudio(this, "/path/to/video.mp4", "/path/to/audio.mp3",
 *     new ConversionListener() {
 *         public void onProgress(Integer progress) { updateProgress(progress); }
 *         public void onSuccess(String path) { showSuccess(path); }
 *         public void onFailure(String error) { showError(error); }
 *     });
 * </pre>
 *
 * @see #extractAudio(LifecycleOwner, String, String, ConversionListener)
 * @see ConversionListener
 * @see MediaExtractor
 * @see MediaMuxer
 */
public final class Vid2AudioConverter {

  private final LoggerUtils logger = LoggerUtils.from(getClass());
  private ThreadTask<String, Integer> conversionTask;

  /**
   * Starts an asynchronous audio extraction process. This method initiates a background
   * task to extract the first audio track from the input media file and save it as a
   * standalone audio file. Progress, success, and failure events are reported via the
   * provided {@link ConversionListener} callback.
   *
   * <p>The extraction runs on a background thread via {@link ThreadTask}. The task is
   * automatically bound to the provided {@link LifecycleOwner} for cancellation on
   * lifecycle events. Progress is reported through the callback as the extraction
   * proceeds, and any errors are logged and reported to the listener.
   *
   * @param owner      The LifecycleOwner for automatic task cancellation (maybe null).
   * @param inputFile  The path to the source media file containing the audio track.
   * @param outputFile The path where the extracted audio file will be saved.
   * @param listener   Callback for progress updates, success, and failure events.
   * @see #performExtraction(String, String, ThreadTask.ProgressCallback)
   * @see ConversionListener
   */
  public void extractAudio(@Nullable LifecycleOwner owner,
                           @NonNull String inputFile,
                           @NonNull String outputFile,
                           @NonNull ConversionListener listener) {

    logger.debug("Starting audio extraction. Input: " + inputFile + ", Output: " + outputFile);
    conversionTask = new ThreadTask.Builder<String, Integer>()
        .withLifecycle(owner)
        .withBackgroundTask(callback -> performExtraction(inputFile, outputFile, callback))
        .withProgressTask(listener::onProgress)
        .withResultTask(listener::onSuccess)
        .withErrorTask(error -> {
          logger.error("Audio extraction failed: " + error.getMessage(), error);
          listener.onFailure(error.getMessage());
        })
        .build();

    conversionTask.start();
  }

  /**
   * Extracts the audio track from a media file and saves it as a standalone audio file.
   * This method uses Android's MediaExtractor and MediaMuxer APIs to extract the first
   * audio track found in the input file. It supports various audio formats including
   * MP3 (raw extraction), AAC, MP4A, Opus, and Vorbis, with progress reporting through
   * the callback and cancellation support via the conversionTask flag.
   *
   * <p>Supported output formats: MP3 as raw MP3 file, AAC/MP4A in MP4 container,
   * and Opus/Vorbis in WebM container. The extraction process verifies source file
   * existence, scans for the first audio track, determines output format based on
   * the audio MIME type, reads samples in 4MB chunks, reports progress as percentage
   * of bytes processed, and cleans up partial files on error or cancellation.
   *
   * @param inputFile  the path to the source media file containing audio track
   * @param outputFile the path where the extracted audio file will be saved
   * @param callback   callback for reporting extraction progress (0-100%)
   * @return the output file path on successful extraction
   * @throws RuntimeException if source file missing, no audio track found,
   *                          unsupported audio format, or extraction is canceled
   */
  private String performExtraction(String inputFile, String outputFile,
                                   ThreadTask.ProgressCallback<Integer> callback) {
    MediaExtractor extractor = new MediaExtractor();
    MediaMuxer muxer = null;
    FileOutputStream fos = null;

    try {
      File sourceFile = new File(inputFile);
      if (!sourceFile.exists()) {
        throw new RuntimeException("Source file does not exist: " + inputFile);
      }

      extractor.setDataSource(inputFile);

      int audioTrackIndex = -1;
      MediaFormat format = null;

      int trackCount = extractor.getTrackCount();
      for (int i = 0; i < trackCount; i++) {
        MediaFormat trackFormat = extractor.getTrackFormat(i);
        String mime = trackFormat.getString(MediaFormat.KEY_MIME);
        if (mime != null && mime.startsWith("audio/")) {
          audioTrackIndex = i;
          format = trackFormat;
          extractor.selectTrack(i);
          logger.debug("Selected audio track #" + i + " with MIME: " + mime);
          break;
        }
      }

      if (audioTrackIndex == -1) {
        throw new RuntimeException("No audio track found in: " + inputFile);
      }

      String mime = format.getString(MediaFormat.KEY_MIME);
      boolean isMp3 = "audio/mpeg".equals(mime);
      int newTrackIndex = -1;

      if (isMp3) {
        logger.debug("Detected MP3. Using raw extraction.");
        fos = new FileOutputStream(outputFile);
      } else {
        int muxerFormat;
        if ("audio/aac".equals(mime) || "audio/mp4a-latm".equals(mime)) {
          muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4;
        } else if ("audio/opus".equals(mime) || "audio/vorbis".equals(mime)) {
          muxerFormat = MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM;
        } else {
          throw new RuntimeException("Unsupported audio MIME type for extraction: " + mime);
        }

        muxer = new MediaMuxer(outputFile, muxerFormat);
        newTrackIndex = muxer.addTrack(format);
        muxer.start();
        logger.debug("Muxing started. Output format: " + muxerFormat);
      }

      ByteBuffer buffer = ByteBuffer.allocate(4 * 1024 * 1024);
      MediaCodec.BufferInfo bufferInfo = new MediaCodec.BufferInfo();

      long totalSize = sourceFile.length();
      long processedSize = 0;
      int lastReportedProgress = -1;

      while (true) {
        if (conversionTask != null && conversionTask.isCancelled()) {
          logger.warning("Extraction cancelled by user or lifecycle.");
          throw new RuntimeException("Audio extraction cancelled");
        }

        buffer.clear();
        int sampleSize = extractor.readSampleData(buffer, 0);
        if (sampleSize < 0) {
          logger.debug("Reached end of stream.");
          break;
        }

        if (isMp3) {
          byte[] chunk = new byte[sampleSize];
          buffer.get(chunk);
          fos.write(chunk);
        } else {
          bufferInfo.offset = 0;
          bufferInfo.size = sampleSize;
          bufferInfo.presentationTimeUs = extractor.getSampleTime();

          int sampleFlags = extractor.getSampleFlags();
          bufferInfo.flags = 0;
          if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
            bufferInfo.flags |= MediaCodec.BUFFER_FLAG_KEY_FRAME;
          }
          if ((sampleFlags & MediaExtractor.SAMPLE_FLAG_PARTIAL_FRAME) != 0) {
            bufferInfo.flags |= MediaCodec.BUFFER_FLAG_PARTIAL_FRAME;
          }

          muxer.writeSampleData(newTrackIndex, buffer, bufferInfo);
        }

        extractor.advance();
        processedSize += sampleSize;
        int progress = (int) ((processedSize * 100) / totalSize);

        if (progress != lastReportedProgress) {
          callback.onProgress(progress);
          lastReportedProgress = progress;
        }
      }

      if (muxer != null) {
        muxer.stop();
      }

      logger.debug("Extraction successful. File saved: " + outputFile);
      return outputFile;

    } catch (Exception error) {
      File partialFile = new File(outputFile);
      if (partialFile.exists()) {
        partialFile.delete();
      }
      throw new RuntimeException(error);
    } finally {
      extractor.release();
      if (muxer != null) {
        muxer.release();
      }
      if (fos != null) {
        try {
          fos.close();
        } catch (Exception ignore) {}
      }
    }
  }

  /**
   * Cancels the ongoing MP4 conversion task if one is currently running.
   * <p>
   * This method safely stops the background conversion process by cancelling
   * the ThreadTask. It is typically called when the user navigates away from
   * the conversion screen or when a new conversion is requested before the
   * previous one completes.
   * </p>
   */
  public void cancel() {
    if (conversionTask != null) {
      conversionTask.cancel();
    }
  }

  /**
   * Callback interface for monitoring MP4 file conversion progress and completion.
   * <p>
   * Implement this interface to receive real-time updates during the MP4
   * fast-start conversion process. Methods are called at various stages including
   * progress updates, successful completion with the output file path, and error
   * conditions with descriptive messages.
   * </p>
   */
  public interface ConversionListener {

    /**
     * Called periodically during conversion to report current progress.
     * <p>
     * This method is invoked as the conversion process advances, allowing
     * UI components to update progress indicators such as progress bars
     * or percentage text views.
     * </p>
     *
     * @param progress the conversion completion percentage (0-100)
     */
    void onProgress(int progress);

    /**
     * Called when the MP4 conversion has completed successfully.
     * <p>
     * This method provides the path to the optimized output file, which
     * has been fully validated and is ready for playback or further processing.
     * </p>
     *
     * @param outputFile the absolute path to the successfully converted MP4 file
     */
    void onSuccess(String outputFile);

    /**
     * Called when an error occurs during the conversion process.
     * <p>
     * This method provides a human-readable error description explaining
     * why the conversion failed, such as insufficient disk space, invalid
     * input file, or I/O errors during processing.
     * </p>
     *
     * @param errorMessage a descriptive error message explaining the failure cause
     */
    void onFailure(String errorMessage);
  }
}
