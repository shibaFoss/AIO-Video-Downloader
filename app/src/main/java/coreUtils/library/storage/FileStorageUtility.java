package coreUtils.library.storage;

import static android.content.Intent.ACTION_VIEW;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

import android.app.Activity;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Environment;
import android.os.StatFs;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.documentfile.provider.DocumentFile;

import com.tubeaio.R;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import coreUtils.base.BaseApplication;
import coreUtils.library.networks.URLUtility;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.strings.StringHelper;

public final class FileStorageUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(FileStorageUtility.class);
	private static final long ONE_KB = 1024;
	private static final long ONE_MB = ONE_KB * 1024;
	private static final long ONE_GB = ONE_MB * 1024;
	
	private FileStorageUtility() {}
	
	@Nullable
	public static File getInternalDataFolder() {
		BaseApplication app = BaseApplication.getInstance();
		return app == null ? null : app.getFilesDir();
	}
	
	public static File getPublicDownloadFolder() {
		String directoryDownloads = Environment.DIRECTORY_DOWNLOADS;
		return Environment.getExternalStoragePublicDirectory(directoryDownloads);
	}
	
	public static void openAllFilesAccessSettings(Context context) {
		try {
			Intent intent;
			intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
			intent.setData(Uri.parse("package:" + context.getPackageName()));
			intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			context.startActivity(intent);
			
		} catch (Exception error) {
			logger.error("Error opening all files access settings", error);
			try {
				Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
				intent.setData(Uri.parse("package:" + context.getPackageName()));
				intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
				context.startActivity(intent);
			} catch (Exception exception) {
				logger.error("Error opening application details settings", exception);
			}
		}
	}
	
	public static void openApkFile(Context context, File apkFile) {
		try {
			String authority = context.getPackageName() + ".provider";
			Uri apkUri = FileProvider.getUriForFile(context, authority, apkFile);
			Intent intent = new Intent(ACTION_VIEW);
			intent.setDataAndType(apkUri, "application/vnd.android.package-archive");
			intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION | FLAG_ACTIVITY_NEW_TASK);
			context.startActivity(intent);
		} catch (Exception error) {
			logger.error("Error opening APK file", error);
		}
	}
	
	public static boolean hasFullFileSystemAccess(Context context) {
		return Environment.isExternalStorageManager();
	}
	
	public static void addToMediaStore(File file,
	                                   MediaScanCallback mediaScanCallback) {
		try {
			if (file == null || !file.exists()) return;
			MediaScannerConnection.scanFile(
				BaseApplication.getInstance(),
				new String[]{file.getAbsolutePath()},
				null,
				(path, uri) -> {
					if (mediaScanCallback != null) {
						try {
							mediaScanCallback.onCompleted(path, uri);
						} catch (RuntimeException error) {
							logger.error("Error in media scan callback", error);
						}
					}
				}
			);
		} catch (Exception error) {
			logger.error("Error adding file to media store", error);
		}
	}
	
	@Nullable
	public static String parseHeaderFileName(@Nullable String contentDisposition) {
		try {
			if (contentDisposition == null || contentDisposition.isEmpty()) return null;
			Pattern pattern = Pattern.compile(
				"(?i)filename\\*=[^']*'[^']*'([^;\\r\\n]+)|filename=[\"']?([^\";\\r\\n]+)");
			Matcher matcher = pattern.matcher(contentDisposition);
			if (matcher.find()) {
				String name = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
				if (name == null) return null;
				name = name.trim();
				if (name.isEmpty()) return null;
				String sanitized = sanitizeFileNameNormal(decodeURLFileName(name));
				return sanitized.isEmpty() ? null : sanitized;
			} else {
				return null;
			}
		} catch (Exception error) {
			logger.error("Error extracting file name from content disposition", error);
			return null;
		}
	}
	
	public static String decodeURLFileName(String encodedString) {
		try {
			return URLUtility.decodeURL(encodedString);
		} catch (Exception error) {
			logger.error("Error decoding URL file name", error);
			return encodedString;
		}
	}
	
	@Nullable
	public static String getFileNameFromUri(Context context, Uri uri) {
		try {
			String fileName = null;
			if ("content".equals(uri.getScheme())) {
				Cursor cursor = context.getContentResolver()
					.query(uri, null, null, null, null);
				
				if (cursor != null) {
					try {
						if (cursor.moveToFirst()) {
							String displayName = OpenableColumns.DISPLAY_NAME;
							int nameIndex = cursor.getColumnIndex(displayName);
							if (nameIndex != -1) fileName = cursor.getString(nameIndex);
						}
					} finally {
						cursor.close();
					}
				}
			} else if ("file".equals(uri.getScheme())) {
				String path = uri.getPath();
				if (path != null) {
					fileName = new File(path).getName();
				}
			}
			
			return fileName;
			
		} catch (Exception error) {
			logger.error("Error getting file name from URI", error);
			return null;
		}
	}
	
	@Nullable
	public static File getFileFromUri(Uri uri) {
		try {
			if (uri == null || !"file".equals(uri.getScheme())) return null;
			String filePath = uri.getPath();
			if (filePath != null) {
				return new File(filePath);
			} else {
				return null;
			}
		} catch (Exception error) {
			logger.error("Error getting file from URI", error);
			return null;
		}
	}
	
	public static boolean saveStringToInternalStorage(String fileName,
	                                                  String fileContent) {
		Context context = BaseApplication.getInstance();
		try (FileOutputStream outputStream =
			     context.openFileOutput(fileName, Context.MODE_PRIVATE)) {
			outputStream.write(fileContent.getBytes(StandardCharsets.UTF_8));
			return true;
		} catch (Exception error) {
			logger.error("Error saving string to internal storage", error);
			return false;
		}
	}
	
	public static boolean saveStringToInternalStorage(File targetFile,
	                                                  String fileContent) {
		try (FileOutputStream outputStream = new FileOutputStream(targetFile)) {
			outputStream.write(fileContent.getBytes(StandardCharsets.UTF_8));
			return true;
		} catch (Exception error) {
			logger.error("Error saving string to internal storage", error);
			return false;
		}
	}
	
	@Nullable
	public static String readStringFromInternalStorage(String fileName) {
		Context context = BaseApplication.getInstance();
		
		try (FileInputStream inputStream = context.openFileInput(fileName);
		     ByteArrayOutputStream result = new ByteArrayOutputStream()) {
			
			byte[] buffer = new byte[4096];
			int length;
			
			while ((length = inputStream.read(buffer)) != -1) {
				result.write(buffer, 0, length);
			}
			
			String charsetName = String.valueOf(StandardCharsets.UTF_8.name());
			return result.toString(charsetName);
			
		} catch (Exception error) {
			logger.error("Error reading string from internal storage", error);
			return null;
		}
	}
	
	public static String sanitizeFileNameExtreme(@Nullable String fileName) {
		if (fileName == null) return "";
		return fileName
			.replaceAll("[^a-zA-Z0-9()@\\[\\]_.-]", "_")
			.replace(" ", "_")
			.replace("___", "_")
			.replace("__", "_");
	}
	
	public static String sanitizeFileNameNormal(@Nullable String fileName) {
		if (fileName == null) return "";
		return fileName
			.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}\\x00-\\x1F\\x7F]", "_")
			.replaceAll("\\.+$", "")
			.trim()
			.replaceAll("_+", "_")
			.replace(" ", "_")
			.replace("___", "_")
			.replace("__", "_");
	}
	
	public static boolean isInstallPackagesAllowed(@NonNull Context context) {
		return context.getPackageManager().canRequestPackageInstalls();
	}
	
	public static void requestForInstallPackages(@NonNull Activity activity) {
		try {
			Uri packageUri = Uri.parse("package:" + activity.getPackageName());
			Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, packageUri);
			activity.startActivity(intent);
		} catch (Exception error) {
			logger.error("Error requesting install packages", error);
		}
	}
	
	public static boolean isAllFilesAccessAllowed() {
		Context applicationContext = BaseApplication.getInstance();
		return FileStorageUtility.hasFullFileSystemAccess(applicationContext);
	}
	
	public static void requestForAllFilesAccess(@NonNull Activity activity) {
		try {
			Intent intent = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
			intent.addCategory("android.intent.category.DEFAULT");
			intent.setData(Uri.parse(String.format("package:%s", activity.getPackageName())));
			activity.startActivity(intent);
		} catch (Exception error) {
			logger.error("Error requesting all file access: ", error);
			Intent intent = new Intent();
			intent.setAction(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION);
			activity.startActivity(intent);
		}
	}
	
	public static boolean isFileNameValid(String fileName) {
		try {
			File directory = getInternalDataFolder();
			File tempFile = new File(directory, fileName);
			boolean isNewlyCreated = tempFile.createNewFile();
			
			if (isNewlyCreated) {
				return tempFile.delete();
			} else {
				return false;
			}
		} catch (Exception error) {
			logger.error("Error checking file name validity", error);
			return false;
		}
	}
	
	public static boolean isWritableFile(@NonNull DocumentFile file) {
		return file.canWrite();
	}
	
	public static boolean hasWriteAccess(@Nullable DocumentFile folder) {
		if (folder == null) return false;
		try {
			DocumentFile tempFile = folder.createFile("text/plain", "temp_check_file.txt");
			if (tempFile != null) {
				OutputStream stream = BaseApplication.getInstance()
					.getContentResolver()
					.openOutputStream(tempFile.getUri());
				if (stream != null) {
					try (stream) {
						byte[] bytes = "test".getBytes(StandardCharsets.UTF_8);
						stream.write(bytes);
						stream.flush();
					}
				}
				tempFile.delete();
				return true;
			} else {
				return false;
			}
		} catch (Exception error) {
			logger.error("Error checking write access", error);
			return false;
		}
	}
	
	public static boolean writeEmptyFile(Context context,
	                                     DocumentFile file,
	                                     long fileSize) {
		try {
			ContentResolver resolver = context.getContentResolver();
			OutputStream outputStream = resolver.openOutputStream(file.getUri());
			
			if (outputStream != null) {
				try {
					byte[] chunk = new byte[8192];
					long remaining = Math.max(0L, fileSize);
					while (remaining > 0) {
						int toWrite = (int) Math.min(chunk.length, remaining);
						outputStream.write(chunk, 0, toWrite);
						remaining -= toWrite;
					}
					outputStream.flush();
				} finally {
					outputStream.close();
				}
			}
			
			return true;
		} catch (Exception error) {
			logger.error("Error writing empty file", error);
			return false;
		}
	}
	
	public static String generateUniqueFileName(DocumentFile fileDirectory,
	                                            String originalFileName) {
		String sanitizedFileName = sanitizeFileNameExtreme(
			originalFileName == null ? "" : originalFileName);
		int index = 1;
		
		Pattern pattern = Pattern.compile("^(\\d+)_");
		while (fileDirectory != null && fileDirectory.findFile(sanitizedFileName) != null) {
			Matcher matcher = pattern.matcher(sanitizedFileName);
			if (matcher.find()) {
				int currentIndex;
				try {
					currentIndex = Integer.parseInt(Objects.requireNonNull(matcher.group(1)));
				} catch (NumberFormatException error) {
					currentIndex = index;
				}
				sanitizedFileName = sanitizedFileName.replaceFirst("^(\\d+)_", "");
				index = currentIndex + 1;
			}
			
			sanitizedFileName = index + "_" + sanitizedFileName;
			index++;
		}
		
		return sanitizedFileName;
	}
	
	@Nullable
	public static File findFileStartingWith(File internalDir,
	                                        String namePrefix) {
		try {
			File[] files = internalDir.listFiles();
			if (files != null) {
				for (File file : files) {
					boolean matchesPrefix = file.getName().startsWith(namePrefix);
					if (file.isFile() && matchesPrefix) return file;
				}
			}
		} catch (Exception error) {
			logger.error("Error finding file starting with", error);
			return null;
		}
		return null;
	}
	
	@Nullable
	public static DocumentFile makeDirectory(@Nullable DocumentFile parentFolder,
	                                         String folderName) {
		if (parentFolder == null) return null;
		try {
			return parentFolder.createDirectory(folderName);
		} catch (Exception error) {
			logger.error("Error making directory", error);
			return null;
		}
	}
	
	@Nullable
	public static String getMimeType(String fileName) {
		try {
			String extension = getFileExtension(fileName);
			if (extension != null) {
				extension = extension.toLowerCase(Locale.ROOT);
				
				String mimeType = MimeTypeMap.getSingleton()
					.getMimeTypeFromExtension(extension);
				
				if (mimeType != null) return mimeType;
				Uri uri = Uri.parse("content://" + extension);
				return BaseApplication.getInstance()
					.getContentResolver()
					.getType(uri);
			} else {
				return null;
			}
			
		} catch (Exception error) {
			logger.error("Error getting mime type", error);
			return null;
		}
	}
	
	@Nullable
	public static String getFileExtension(String fileName) {
		if (fileName == null || fileName.isEmpty()) return null;
		int lastDotIndex = fileName.lastIndexOf('.');
		if (lastDotIndex == -1 ||
			lastDotIndex == fileName.length() - 1) return null;
		
		String extension = fileName.substring(lastDotIndex + 1);
		return extension.isEmpty() ? null : extension;
	}
	
	public static boolean isFileType(@Nullable DocumentFile file,
	                                 String[] extensions) {
		if (file == null || file.getName() == null) return false;
		return endsWithExtension(file.getName(), extensions);
	}
	
	public static boolean isAudio(DocumentFile file) {
		return isFileType(file, FileExtensions.MUSIC_EXTENSIONS);
	}
	
	public static boolean isArchive(DocumentFile file) {
		return isFileType(file, FileExtensions.ARCHIVE_EXTENSIONS);
	}
	
	public static boolean isProgram(DocumentFile file) {
		return isFileType(file, FileExtensions.PROGRAM_EXTENSIONS);
	}
	
	public static boolean isVideo(DocumentFile file) {
		return isFileType(file, FileExtensions.VIDEO_EXTENSIONS);
	}
	
	public static boolean isDocument(DocumentFile file) {
		return isFileType(file, FileExtensions.DOCUMENT_EXTENSIONS);
	}
	
	public static boolean isImage(DocumentFile file) {
		return isFileType(file, FileExtensions.IMAGE_EXTENSIONS);
	}
	
	public static String getFileType(DocumentFile file) {
		return getFileType(file != null ? file.getName() : null);
	}
	
	public static String getFileType(@Nullable String fileName) {
		if (isAudioByName(fileName)) return StringHelper.getText(R.string.label_sounds);
		if (isArchiveByName(fileName)) return StringHelper.getText(R.string.label_archives);
		if (isProgramByName(fileName)) return StringHelper.getText(R.string.label_programs);
		if (isVideoByName(fileName)) return StringHelper.getText(R.string.label_videos);
		if (isDocumentByName(fileName)) return StringHelper.getText(R.string.label_documents);
		if (isImageByName(fileName)) return StringHelper.getText(R.string.label_images);
		return StringHelper.getText(R.string.label_others);
	}
	
	public static boolean endsWithExtension(@Nullable String fileName,
	                                        String[] extensions) {
		if (fileName == null) return false;
		String lowerName = fileName.toLowerCase(Locale.ROOT);
		for (String extension : extensions) {
			String lowerCase = extension.toLowerCase(Locale.ROOT);
			if (lowerName.endsWith("." + lowerCase)) return true;
		}
		return false;
	}
	
	public static boolean isAudioByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.MUSIC_EXTENSIONS);
	}
	
	public static boolean isArchiveByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.ARCHIVE_EXTENSIONS);
	}
	
	public static boolean isProgramByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.PROGRAM_EXTENSIONS);
	}
	
	public static boolean isVideoByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.VIDEO_EXTENSIONS);
	}
	
	public static boolean isDocumentByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.DOCUMENT_EXTENSIONS);
	}
	
	public static boolean isImageByName(@Nullable String name) {
		return endsWithExtension(name, FileExtensions.IMAGE_EXTENSIONS);
	}
	
	public static String getFileNameWithoutExtension(String fileName) {
		try {
			int dotIndex = fileName.lastIndexOf('.');
			if (dotIndex > 0) return fileName.substring(0, dotIndex);
			return fileName;
		} catch (Exception error) {
			logger.error("Error getting file name without extension", error);
			return fileName;
		}
	}
	
	@Nullable
	public static String getFileSha256(File file) {
		try {
			MessageDigest digest = MessageDigest.getInstance("SHA-256");
			try (FileInputStream input = new FileInputStream(file)) {
				byte[] buffer = new byte[8192];
				int bytesRead;
				
				while ((bytesRead = input.read(buffer)) != -1) {
					digest.update(buffer, 0, bytesRead);
				}
			}
			
			byte[] hashBytes = digest.digest();
			StringBuilder hexString = new StringBuilder();
			
			for (byte b : hashBytes) {
				hexString.append(String.format(Locale.ROOT, "%02x", b & 0xFF));
			}
			
			return hexString.toString();
		} catch (Exception error) {
			logger.error("Error getting file sha256", error);
			return null;
		}
	}
	
	public static long getTotalStorageSpace() {
		File path = Environment.getDataDirectory();
		StatFs stat = new StatFs(path.getPath());
		long blockSize = stat.getBlockSizeLong();
		long totalBlocks = stat.getBlockCountLong();
		return totalBlocks * blockSize;
	}
	
	public static long getFreeStorageSpace() {
		File path = Environment.getDataDirectory();
		StatFs stat = new StatFs(path.getPath());
		long blockSize = stat.getBlockSizeLong();
		long availableBlocks = stat.getAvailableBlocksLong();
		return availableBlocks * blockSize;
	}
	
	public static float getFreeStoragePercentage() {
		long totalSpace = getTotalStorageSpace();
		if (totalSpace <= 0) return 0f;
		long freeSpace = getFreeStorageSpace();
		return ((float) freeSpace / totalSpace) * 100;
	}
	
	public static long getTotalExternalStorageSpace() {
		String externalStorageState = Environment.getExternalStorageState();
		if (externalStorageState.equals(Environment.MEDIA_MOUNTED)) {
			File path = Environment.getExternalStorageDirectory();
			StatFs stat = new StatFs(path.getPath());
			long blockSize = stat.getBlockSizeLong();
			long totalBlocks = stat.getBlockCountLong();
			return totalBlocks * blockSize;
		} else {
			return 0L;
		}
	}
	
	public static long getFreeExternalStorageSpace() {
		String externalStorageState = Environment.getExternalStorageState();
		if (externalStorageState.equals(Environment.MEDIA_MOUNTED)) {
			File path = Environment.getExternalStorageDirectory();
			StatFs stat = new StatFs(path.getPath());
			long blockSize = stat.getBlockSizeLong();
			long availableBlocks = stat.getAvailableBlocksLong();
			return availableBlocks * blockSize;
		} else {
			return 0L;
		}
	}
	
	public static float getFreeExternalStoragePercentage() {
		long totalSpace = getTotalExternalStorageSpace();
		if (totalSpace > 0) {
			long freeSpace = getFreeExternalStorageSpace();
			return ((float) freeSpace / totalSpace) * 100;
		} else {
			return 0f;
		}
	}
	
	public static String humanReadableSizeOf(long fileSize) {
		if (fileSize < 0) {
			String errorMessage = "File size cannot be negative: ";
			throw new IllegalArgumentException(errorMessage + fileSize);
		}
		return humanReadableSizeOf((double) fileSize);
	}
	
	public static String humanReadableSizeOf(double size) {
		if (size < 0) {
			String errorMessage = "File size cannot be negative: ";
			throw new IllegalArgumentException(errorMessage + size);
		}
		
		DecimalFormat df = new DecimalFormat("##.##",
			DecimalFormatSymbols.getInstance(Locale.US));
		if (size >= ONE_GB) {
			return formatUnit(size / ONE_GB, "GB", df);
		} else if (size >= ONE_MB) {
			return formatUnit(size / ONE_MB, "MB", df);
		} else if (size >= ONE_KB) {
			return formatUnit(size / ONE_KB, "KB", df);
		} else {
			return formatUnit(size, "B", df);
		}
	}
	
	public static String toMegabytesString(double size) {
		if (size < 0) {
			String errorMessage = "File size cannot be negative: ";
			throw new IllegalArgumentException(errorMessage + size);
		}
		
		double sizeInMb = size / (1024.0 * 1024.0);
		DecimalFormat df = new DecimalFormat("##.##",
			DecimalFormatSymbols.getInstance(Locale.US));
		return df.format(sizeInMb) + " MB";
	}
	
	private static String formatUnit(double value,
	                                 String unit,
	                                 DecimalFormat df) {
		return df.format(value) + " " + unit;
	}
	
	public interface MediaScanCallback {
		void onCompleted(String path, Uri uri);
	}
}
