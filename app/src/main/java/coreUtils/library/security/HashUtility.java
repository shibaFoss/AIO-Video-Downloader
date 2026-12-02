package coreUtils.library.security;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import coreUtils.library.encoding.HexUtility;
import coreUtils.library.process.LoggerUtils;

public final class HashUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(HashUtility.class);
	private static final int BUFFER = 8192;
	
	private HashUtility() {}
	
	@NonNull
	public static byte[] digest(@NonNull String algorithm,
	                            @NonNull byte[] data) {
		logger.debug("digest", "Computing digest for algorithm: " + algorithm);
		try {
			return MessageDigest.getInstance(algorithm).digest(data);
		} catch (NoSuchAlgorithmException e) {
			logger.error("No such algorithm: " + algorithm, e);
			throw new IllegalStateException(e);
		}
	}
	
	@NonNull
	public static String sha256(@NonNull byte[] data) {
		return HexUtility.toHex(digest("SHA-256", data));
	}
	
	@NonNull
	public static String sha256(@NonNull String text) {
		return sha256(text.getBytes(StandardCharsets.UTF_8));
	}
	
	@Nullable
	public static String sha256(@NonNull File file) {
		logger.debug("sha256", "Computing SHA-256 for file: " + file.getAbsolutePath());
		try (InputStream in = new FileInputStream(file)) {
			return sha256(in);
		} catch (IOException e) {
			logger.error("Failed to compute SHA-256 for file", e);
			return null;
		}
	}
	
	@NonNull
	public static String sha256(@NonNull InputStream in) throws IOException {
		logger.debug("sha256", "Computing SHA-256 from stream");
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			byte[] buffer = new byte[BUFFER];
			int read;
			while ((read = in.read(buffer)) != -1) {
				digest.update(buffer, 0, read);
			}
			return HexUtility.toHex(digest.digest());
		} catch (NoSuchAlgorithmException e) {
			logger.error("SHA-256 algorithm not found", e);
			throw new IllegalStateException(e);
		}
	}
	
	@NonNull
	public static String md5(@NonNull byte[] data) {
		return HexUtility.toHex(digest("MD5", data));
	}
	
	public static boolean filesEqual(@NonNull File firstFile,
	                                 @NonNull File secondFile) {
		logger.debug("filesEqual", "Comparing files: " +
      firstFile.getName() + " and " + secondFile.getName());
		if (firstFile.length() != secondFile.length()) return false;
		String ha = sha256(firstFile);
		String hb = sha256(secondFile);
		return ha != null && ha.equals(hb);
	}
}
