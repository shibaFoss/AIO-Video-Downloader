package coreUtils.library.process;

import static android.content.Intent.ACTION_SEND;
import static android.content.Intent.ACTION_VIEW;
import static android.content.Intent.EXTRA_STREAM;
import static android.content.Intent.EXTRA_TEXT;
import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;
import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.webkit.MimeTypeMap;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.FileProvider;
import androidx.documentfile.provider.DocumentFile;

import com.tubeaio.R;

import java.io.File;

import coreUtils.base.BaseActivity;
import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

public final class ShareDispatcher {
	private static final LoggerUtils logger = LoggerUtils.from(DeviceInfoUtils.class);
	
	private ShareDispatcher() {}
	
	@NonNull
	private static String getMimeType(@NonNull Context context,
	                                  @NonNull Uri uri,
	                                  @Nullable File file) {
		String mimeType = context.getContentResolver().getType(uri);
		if (mimeType != null) return mimeType;
		if (file != null) {
			String extension = FileStorageUtility.getFileExtension(file.getName());
			if (extension != null && !extension.isEmpty()) {
				MimeTypeMap mimeTypeMap = MimeTypeMap.getSingleton();
				String detectedType = mimeTypeMap.getMimeTypeFromExtension(extension);
				if (detectedType != null) return detectedType;
			}
		}
		
		return "*/*";
	}
	
	public static void shareUrl(@NonNull Context context,
	                            @NonNull String fileURL) {
		shareUrl(context, fileURL, "Share");
	}
	
	public static void shareUrl(@NonNull Context context,
	                            @NonNull String fileURL,
	                            @Nullable String title) {
		if (fileURL == null || fileURL.trim().isEmpty()) return;
		Intent intent = new Intent(ACTION_SEND);
		intent.setType("text/plain");
		intent.putExtra(EXTRA_TEXT, fileURL);
		context.startActivity(Intent.createChooser(intent, title));
	}
	
	public static void shareDocumentFile(@NonNull Context context,
	                                     @NonNull DocumentFile documentFile) {
		shareDocumentFile(context, documentFile, "Share");
	}
	
	public static void shareDocumentFile(@NonNull Context context,
	                                     @NonNull DocumentFile documentFile,
	                                     @Nullable String title) {
		Intent intent = new Intent(ACTION_SEND);
		boolean isTypeKnown = documentFile.getType() != null;
		intent.setType(isTypeKnown ? documentFile.getType() : "application/octet-stream");
		
		intent.putExtra(EXTRA_STREAM, documentFile.getUri());
		intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);
		context.startActivity(Intent.createChooser(intent, title));
	}
	
	public static void shareMediaFile(@NonNull Context context,
	                                  @NonNull File file) {
		shareMediaFile(context, file, null);
	}
	
	public static void shareMediaFile(@NonNull Context context,
	                                  @NonNull File file,
	                                  @Nullable String title) {
		try {
			String authority = context.getPackageName() + ".provider";
			Uri fileUri = FileProvider.getUriForFile(context, authority, file);
			
			Intent intent = new Intent(ACTION_SEND);
			intent.setType(getMimeType(context, fileUri, file));
			intent.putExtra(EXTRA_STREAM, fileUri);
			intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);
			
			String chooserTitle = title != null
				? title
				: StringHelper.getText(R.string.sharing_media_file);
			
			context.startActivity(Intent.createChooser(intent, chooserTitle));
			
		} catch (Exception error) {
			logger.error("Error sharing media file", error);
		}
	}
	
	public static void openFile(@NonNull Context context,
	                            @NonNull File file) {
		try {
			String authority = context.getPackageName() + ".provider";
			Uri fileUri = FileProvider.getUriForFile(context, authority, file);
			String mimeType = getMimeType(context, fileUri, file);
			
			Intent intent = new Intent(ACTION_VIEW);
			
			intent.setDataAndType(fileUri, mimeType);
			intent.addFlags(FLAG_GRANT_READ_URI_PERMISSION);
			
			if (!(context instanceof BaseActivity<?>)) {
				intent.addFlags(FLAG_ACTIVITY_NEW_TASK);
			}
			
			context.startActivity(intent);
		} catch (ActivityNotFoundException error) {
			logger.error("Activity not found to open file", error);
		}
	}
	
	public static void shareText(@NonNull Context context,
	                             @NonNull String text) {
		shareText(context, text, "Share");
	}
	
	public static void shareText(@NonNull Context context,
	                             @NonNull String text,
	                             @Nullable String title) {
		if (text == null || text.trim().isEmpty()) return;
		Intent intent = new Intent(ACTION_SEND);
		intent.setType("text/plain");
		intent.putExtra(EXTRA_TEXT, text);
		context.startActivity(Intent.createChooser(intent, title));
	}
}
