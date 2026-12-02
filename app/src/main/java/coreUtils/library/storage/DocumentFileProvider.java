package coreUtils.library.storage;

import android.content.Context;
import android.net.Uri;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.documentfile.provider.DocumentFile;

import java.io.File;

public final class DocumentFileProvider {

  private DocumentFileProvider() {}

  @NonNull
  public static DocumentFile fromFile(@NonNull File file) {
    return DocumentFile.fromFile(file);
  }

  @Nullable
  public static DocumentFile fromTreeUri(@NonNull Context context,
                                         @NonNull Uri uri) {
    return DocumentFile.fromTreeUri(context, uri);
  }

  @NonNull
  public static DocumentFile fromSingleUri(@NonNull Context context,
                                           @NonNull Uri uri) {
    return DocumentFile.fromSingleUri(context, uri);
  }

  @Nullable
  public static DocumentFile fromUri(@NonNull Context context,
                                     @NonNull Uri uri) {
    if (DocumentFile.fromTreeUri(context, uri) != null) {
	    return DocumentFile.fromTreeUri(context, uri);
    }
    
    return DocumentFile.fromSingleUri(context, uri);
  }
}
