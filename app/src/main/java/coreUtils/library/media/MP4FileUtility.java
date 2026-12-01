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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import coreUtils.library.process.LoggerUtils;

public final class MP4FileUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(MP4FileUtility.class);
	public static final String TMP_MOOV_OPTIMIZED_PREFIX = "moov_optimize_";
	public static final String TMP_MOOV_OPTIMIZED_SUFFIX = ".mp4";
	private static final int HEAD_SCAN_BYTES = 64 * 1024;
	
	private MP4FileUtility() {}
	
	public static boolean isValidMp4FileAdvanced(File file) {
		if (file == null || !file.isFile() || file.length() < 100) return false;
		
		try (FileDataSourceImpl dataSource =
			     new FileDataSourceImpl(file.getAbsolutePath())) {
			Movie movie = MovieCreator.build(dataSource);
			if (movie.getTracks().isEmpty()) {
				logger.debug("No tracks in " + file.getName());
				return false;
			}
			for (Track track : movie.getTracks()) {
				if (track.getSamples().isEmpty()) {
					logger.debug("Track without samples in " + file.getName());
					return false;
				}
			}
			return true;
		} catch (Exception error) {
			logger.debug("Advanced MP4 validation failed for " + file.getName()
				+ ": " + error);
			return false;
		}
	}
	
	public static boolean isValidMp4File(File file) {
		if (file == null || !file.isFile() || file.length() < 12) return false;
		byte[] head = readFileHead(file, 12);
		if (head == null || head.length < 12) return false;
		String signature = new String(head, 4, 4, StandardCharsets.US_ASCII);
		return "ftyp".equals(signature);
	}
	
	public static boolean moveMoovAtomToStart(File inputFile, File outputFile) {
		if (inputFile == null || outputFile == null) {
			logger.warning("moveMoovAtomToStart needs both files: input="
				+ inputFile + ", output=" + outputFile);
			return false;
		}
		if (!inputFile.isFile()) {
			logger.warning("Input is not a file: " + inputFile);
			return false;
		}
		if (inputFile.length() <= 0L) {
			logger.warning("Input file is empty: " + inputFile.getName());
			return false;
		}
		if (!inputFile.canRead()) {
			logger.warning("Input file is not readable: " + inputFile.getName());
			return false;
		}
		
		File outputDir = outputFile.getParentFile();
		if (outputDir == null) {
			logger.warning("Output file has no directory: " + outputFile);
			return false;
		}
		if (outputFile.isDirectory()) {
			logger.warning("Output path is a directory: " + outputFile);
			return false;
		}
		if (!outputDir.exists() && !outputDir.mkdirs()) {
			logger.warning("Cannot create output directory: " + outputDir);
			return false;
		}
		if (!outputDir.canWrite()) {
			logger.warning("Output directory is not writable: " + outputDir);
			return false;
		}
		
		long requiredSpace = inputFile.length() * 2;
		long availableSpace = outputDir.getFreeSpace();
		if (availableSpace < requiredSpace) {
			logger.warning("Not enough space in " + outputDir + ": need "
				+ requiredSpace + " bytes but only " + availableSpace + " are free");
			return false;
		}
		
		if (!isValidMp4File(inputFile)) {
			logger.debug("Input is not a valid MP4: " + inputFile.getName());
			return false;
		}
		
		File tempFile;
		try {
			tempFile = File.createTempFile(
				tempPrefix(inputFile), TMP_MOOV_OPTIMIZED_SUFFIX, outputDir);
		} catch (Exception error) {
			logger.error("Temp file creation failed", error);
			return false;
		}
		
		try (FileDataSourceImpl dataSource =
			     new FileDataSourceImpl(inputFile.getAbsolutePath())) {
			Movie movie = MovieCreator.build(dataSource);
			
			if (movie.getTracks().isEmpty()) {
				logger.warning("No tracks to rewrite in " + inputFile.getName());
				return false;
			}
			
			DefaultMp4Builder builder = new DefaultMp4Builder();
			Container container = builder.build(movie);
			
			try (FileOutputStream fos = new FileOutputStream(tempFile)) {
				container.writeContainer(fos.getChannel());
				fos.getChannel().force(true);
			}
			
			if (!isValidMp4File(tempFile)) {
				logger.warning("Rewritten file is not a valid MP4: " + tempFile.getName());
				return false;
			}
			
			long inputSize = inputFile.length();
			long tempSize = tempFile.length();
			double sizeRatio = (double) tempSize / (double) inputSize;
			if (sizeRatio < 0.5 || sizeRatio > 1.5) {
				logger.warning("Rewritten file has a suspicious size: " + tempSize
					+ " bytes for an input of " + inputSize + " bytes");
				return false;
			}
			
			if (!isValidMp4FileAdvanced(tempFile)) {
				logger.warning("Rewritten file failed validation: " + tempFile.getName());
				return false;
			}
			
			replaceFile(tempFile, outputFile);
			logger.info("moov moved to the start of " + outputFile.getName());
			return true;
		} catch (Exception error) {
			logger.error("Could not move moov atom to start for "
				+ inputFile.getName(), error);
			return false;
		} finally {
			try {
				if (tempFile.exists()) tempFile.delete();
			} catch (Exception ignored) {}
		}
	}
	
	public static boolean isMp4Seekable(File file) {
		if (file == null || !file.isFile() || file.length() < 100) return false;
		
		byte[] head = readFileHead(file, HEAD_SCAN_BYTES);
		if (head == null) return false;
		
		if (!hasMoovBeforeMdat(head)) {
			logger.debug("'moov' atom is not ahead of 'mdat' in " + file.getName());
			return false;
		}
		
		return isValidMp4FileAdvanced(file);
	}
	
	private static boolean hasMoovBeforeMdat(byte[] data) {
		int index = 0;
		while (index + 8 <= data.length) {
			long size = readUInt32(data, index);
			int headerSize = 8;
			if (size == 1) {
				if (index + 16 > data.length) break;
				size = readUInt64(data, index + 8);
				headerSize = 16;
			}
			if (size != 0 && size < headerSize) break;
			
			String type = new String(data, index + 4, 4, StandardCharsets.US_ASCII);
			if ("moov".equals(type)) return true;
			if ("mdat".equals(type)) return false;
			
			if (size == 0) break;
			if (index + size > data.length) break;
			index = (int) (index + size);
		}
		return false;
	}
	
	private static byte[] readFileHead(File file, int maxBytes) {
		int wanted = (int) Math.min(file.length(), maxBytes);
		try (FileInputStream fis = new FileInputStream(file)) {
			byte[] buffer = new byte[wanted];
			int total = 0;
			while (total < wanted) {
				int read = fis.read(buffer, total, wanted - total);
				if (read < 0) break;
				total += read;
			}
			return total == wanted ? buffer : copyOf(buffer, total);
		} catch (Exception error) {
			logger.warning("Could not read " + file.getName(), error);
			return null;
		}
	}
	
	private static void replaceFile(File source, File target) throws IOException {
		try {
			Files.move(source.toPath(), target.toPath(),
				StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (AtomicMoveNotSupportedException unsupported) {
			Files.move(source.toPath(), target.toPath(),
				StandardCopyOption.REPLACE_EXISTING);
		}
	}
	
	private static String tempPrefix(File inputFile) {
		String name = inputFile.getName();
		if (name.length() > 100) name = name.substring(0, 100);
		return TMP_MOOV_OPTIMIZED_PREFIX + name;
	}
	
	private static long readUInt32(byte[] data, int offset) {
		return ((data[offset] & 0xFFL) << 24)
			| ((data[offset + 1] & 0xFFL) << 16)
			| ((data[offset + 2] & 0xFFL) << 8)
			| (data[offset + 3] & 0xFFL);
	}
	
	private static long readUInt64(byte[] data, int offset) {
		return (readUInt32(data, offset) << 32) | readUInt32(data, offset + 4);
	}
}
