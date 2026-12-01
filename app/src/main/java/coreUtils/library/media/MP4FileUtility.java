package coreUtils.library.media;

import static java.util.Arrays.copyOf;

import com.coremedia.iso.boxes.Container;
import com.googlecode.mp4parser.FileDataSourceImpl;
import com.googlecode.mp4parser.authoring.Movie;
import com.googlecode.mp4parser.authoring.Track;
import com.googlecode.mp4parser.authoring.builder.DefaultMp4Builder;
import com.googlecode.mp4parser.authoring.container.mp4.MovieCreator;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

import coreUtils.library.process.LoggerUtils;

/**
 * Utility class for validating, optimizing, and manipulating MP4 files. This
 * class provides methods to check file validity, detect the location of the
 * "moov" (movie) atom, and move the moov atom to the beginning of the file
 * for fast start and streaming compatibility.
 *
 * <p>MP4 files are structured as a series of atoms (boxes). The moov atom
 * contains critical metadata including track information, duration, and seek
 * tables. For optimal playback and streaming, the moov atom should be placed
 * at the beginning of the file, enabling the player to start playback without
 * downloading the entire file.
 *
 * <p>This utility uses the MP4Parser library for building and rebuilding MP4
 * structures, and provides both basic and advanced validation methods.
 *
 * <p>Core features:
 * <ul>
 * <li>Basic validation via ftyp atom presence check.</li>
 * <li>Advanced validation via full movie structure parsing.</li>
 * <li>Detection of moov atom location in the file.</li>
 * <li>Optimization to move moov atom to the start.</li>
 * <li>Seek-ability verification for playback readiness.</li>
 * </ul>
 */
public final class MP4FileUtility {

  public static final String TMP_MOOV_OPTIMIZED_PREFIX = "moov_optimize_";
  public static final String TMP_MOOV_OPTIMIZED_SUFFIX = ".mp4";
  private static final LoggerUtils logger = LoggerUtils.from(MP4FileUtility.class);

  private MP4FileUtility() {}

  /**
   * Performs advanced validation of an MP4 file by building the complete movie
   * structure using MP4Parser. This method ensures that the file is a valid MP4
   * container with at least one track containing samples. This validation is more
   * thorough than the basic validation and is used after optimization to verify
   * the integrity of the rebuilt file.
   *
   * <p>The validation checks:
   * <ul>
   * <li>File exists and is at least 100 bytes in size.</li>
   * <li>The movie can be successfully built from the file.</li>
   * <li>The movie contains at least one track.</li>
   * <li>Each track contains at least one sample.</li>
   * </ul>
   *
   * @param file The MP4 file to validate. Must exist and be readable.
   * @return {@code true} if the file is a valid MP4 with tracks and samples,
   * {@code false} otherwise.
   * @see #isValidMp4File(File)
   */
  public static boolean isValidMp4FileAdvanced(File file) {
    if (!file.exists() || file.length() < 100) return false;

    try (FileDataSourceImpl dataSource =
             new FileDataSourceImpl(file.getAbsolutePath())) {
      Movie movie = MovieCreator.build(dataSource);
      if (movie.getTracks().isEmpty()) return false;
      for (Track track : movie.getTracks()) {
        if (track.getSamples().isEmpty()) return false;
      }
      return true;
    } catch (Exception error) {
      logger.error("Advanced MP4 validation failed", error);
      return false;
    }
  }

  /**
   * Performs basic validation of an MP4 file by checking for the presence of the
   * "ftyp" (file type) atom at the beginning of the file. The ftyp atom is the
   * first atom in all standard MP4 files and indicates the file's brand and
   * compatibility information.
   *
   * <p>This validation reads the first 12 bytes of the file, which contain the
   * ftyp atom's size (4 bytes), type ("ftyp"), and major brand (4 bytes). The
   * method returns true only if the type identifier matches "ftyp".
   *
   * @param file The MP4 file to validate. Must exist and be at least 12 bytes long.
   * @return {@code true} if the file starts with the "ftyp" atom,
   * {@code false} otherwise (file missing, too small, or invalid).
   */
  public static boolean isValidMp4File(File file) {
    if (!file.exists() || file.length() < 12) return false;
    try (FileInputStream fis = new FileInputStream(file)) {

      byte[] buffer = new byte[12];
      int bytesRead = fis.read(buffer);

      if (bytesRead < 12) return false;
      String signature = new String(buffer, 4, 4, StandardCharsets.US_ASCII);
      return "ftyp".equals(signature);
    } catch (Exception error) {
      logger.error("Error validating MP4 file", error);
      return false;
    }
  }

  /**
   * Optimizes an MP4 file by moving the "moov" (movie) atom to the beginning of
   * the file. This process, also known as "fast start" or "web optimization",
   * enables faster playback, seeking, and streaming by placing the metadata atom
   * at the start of the file where it can be read immediately without downloading
   * the entire file.
   *
   * <p>The method performs the following steps:
   * <ol>
   * <li>Validates the input file (exists, readable, valid MP4 format).</li>
   * <li>Checks sufficient disk space (twice the input file size).</li>
   * <li>Uses MP4Parser to rebuild the MP4 structure with DefaultMp4Builder.</li>
   * <li>Verifies the resulting file is valid.</li>
   * <li>Replaces the original file with the optimized version.</li>
   * </ol>
   *
   * <p>A temporary file is created during the process and cleaned up on success
   * or failure. The optimized file should be within 50% to 150% of the original
   * size; files outside this range indicate potential corruption and are rejected.
   *
   * @param inputFile  The original MP4 file to optimize.
   * @param outputFile The destination file for the optimized MP4.
   * @return {@code true} if the moov atom was successfully moved to the start,
   * {@code false} otherwise (file invalid, disk space insufficient, or
   * processing failed).
   * @see #isValidMp4File(File)
   * @see #isValidMp4FileAdvanced(File)
   */
  public static boolean moveMoovAtomToStart(File inputFile, File outputFile) {
    if (!inputFile.exists()) return false;
    if (inputFile.length() <= 0L) return false;
    if (!inputFile.canRead()) return false;

    File outputDir = outputFile.getParentFile();
    if (outputDir != null) {
      if (!outputDir.exists() && !outputDir.mkdirs()) return false;
      if (!outputDir.canWrite()) return false;
    }

    long requiredSpace = inputFile.length() * 2;
    File spaceDir = outputDir;
    if (spaceDir == null) spaceDir = inputFile.getParentFile();

    long availableSpace = 0L;
    if (spaceDir != null) availableSpace = spaceDir.getFreeSpace();
    if (availableSpace < requiredSpace) return false;
    if (!isValidMp4File(inputFile)) return false;

    File tempFile;
    try {
      String prefix = TMP_MOOV_OPTIMIZED_PREFIX + inputFile.getName();
      tempFile = File.createTempFile(prefix, TMP_MOOV_OPTIMIZED_SUFFIX, outputDir);
    } catch (Exception error) {
      logger.error("Temp file creation failed", error);
      return false;
    }

    try (FileDataSourceImpl dataSource =
             new FileDataSourceImpl(inputFile.getAbsolutePath())) {
      Movie movie = MovieCreator.build(dataSource);

      if (movie.getTracks().isEmpty()) {
        tempFile.delete();
        return false;
      }

      DefaultMp4Builder builder = new DefaultMp4Builder();
      Container container = builder.build(movie);

      try (FileOutputStream fos = new FileOutputStream(tempFile)) {
        container.writeContainer(fos.getChannel());
        fos.getChannel().force(true);
      }

      if (!isValidMp4File(tempFile)) {
        tempFile.delete();
        return false;
      }

      long inputSize = inputFile.length();
      long tempSize = tempFile.length();

      double sizeRatio = (double) tempSize / (double) inputSize;
      if (sizeRatio < 0.5 || sizeRatio > 1.5) {
        tempFile.delete();
        return false;
      }

      if (outputFile.exists() && !outputFile.delete()) {
        tempFile.delete();
        return false;
      }

      boolean renamed = tempFile.renameTo(outputFile);
      if (!renamed) {
        tempFile.delete();
        return false;
      }

      if (!isValidMp4FileAdvanced(outputFile)) {
        outputFile.delete();
        return false;
      }

      return true;
    } catch (Exception error) {
      logger.error("Error moving moov atom to start", error);

      try {
        if (tempFile.exists()) tempFile.delete();
      } catch (Exception ignored) {}

      try {
        if (outputFile.exists()) outputFile.delete();
      } catch (Exception ignored) {}

      return false;
    } finally {
      try {
        if (tempFile.exists()) tempFile.delete();
      } catch (Exception ignored) {}
    }
  }

  /**
   * Validates whether an MP4 file is seekable by checking that the "moov" atom
   * (movie metadata) is located near the beginning of the file and that the file
   * contains valid tracks and samples. A seekable MP4 file has its moov atom at
   * the start, enabling fast playback, seeking, and streaming.
   *
   * <p>This method performs a two-stage validation:
   * <ol>
   * <li>Reads the first 64KB of the file and checks if the moov atom is present
   *     within the first 1024 bytes using {@link #containsMoovAtomAtStart(byte[])}.</li>
   * <li>Uses MP4Parser's {@link MovieCreator} to build the movie structure and
   *     validates that tracks and samples are present.</li>
   * </ol>
   *
   * <p>This validation is useful before attempting to play or seek within an MP4
   * file, as files with moov at the end require full download before playback.
   *
   * @param file The MP4 file to validate. Must exist and be at least 100 bytes long.
   * @return {@code true} if the file is seekable (moov at start and valid tracks),
   * {@code false} otherwise (file missing, invalid, or moov at end).
   * @see #containsMoovAtomAtStart(byte[])
   */
  public static boolean isMp4Seekable(File file) {
    if (!file.exists() || file.length() < 100) return false;

    try (FileInputStream fis = new FileInputStream(file)) {
      byte[] buffer = new byte[64 * 1024];
      int bytesRead = fis.read(buffer);

      if (bytesRead <= 0) {
        logger.debug("Failed to read file: " + file.getAbsolutePath());
        return false;
      }

      byte[] content = bytesRead == buffer.length ? buffer : copyOf(buffer, bytesRead);
      if (!containsMoovAtomAtStart(content)) {
        logger.debug("'moov' atom not found near start: " + file.getName());
        return false;
      }
    } catch (Exception error) {
      logger.error("Error validating MP4 file", error);
      return false;
    }

    try (FileDataSourceImpl dataSource =
             new FileDataSourceImpl(file.getAbsolutePath())) {
      Movie movie = MovieCreator.build(dataSource);
      if (movie.getTracks().isEmpty()) {
        return false;
      }

      for (Track track : movie.getTracks()) {
        if (track.getSamples().isEmpty()) {
          return false;
        }
      }

      return true;
    } catch (Exception error) {
      logger.error("MP4Parser validation failed", error);
      return false;
    }
  }

  /**
   * Checks whether the "moov" (movie) atom is located near the beginning of an
   * MP4 file's data. The moov atom contains the file's metadata, including track
   * information, duration, and seek tables. For optimal streaming and fast start,
   * the moov atom should be positioned at the start of the file (within the first
   * 1024 bytes).
   *
   * <p>This method parses the atom structure of an MP4 file, reading each atom's
   * size and type. It traverses the atoms sequentially until it finds the "moov"
   * atom or reaches the end of the data. If the moov atom is found within the
   * first 1024 bytes, the method returns true.
   *
   * <p>MP4 files are structured as a series of atoms (boxes), each consisting of
   * a 4-byte size and a 4-byte type identifier. The moov atom is essential for
   * playback and should ideally be placed at the beginning for fast start.
   *
   * @param data The raw byte data of the MP4 file to check.
   * @return {@code true} if the moov atom is found within the first 1024 bytes
   * of the file, {@code false} otherwise or if the data is invalid.
   */
  public static boolean containsMoovAtomAtStart(byte[] data) {
    int index = 0;
    while (index + 8 <= data.length) {
      int size = ((data[index] & 0xFF) << 24)
          | ((data[index + 1] & 0xFF) << 16)
          | ((data[index + 2] & 0xFF) << 8)
          | (data[index + 3] & 0xFF);

      if (size <= 0) break;
      if (size < 8) break;
      if (index + size > data.length) break;
      String type = new String(data, index + 4, 4, StandardCharsets.US_ASCII);
      if ("moov".equals(type)) return index <= 1024;
      index += size;
    }

    return false;
  }
}