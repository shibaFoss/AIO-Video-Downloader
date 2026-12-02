package coreUtils.library.storage;

import androidx.annotation.NonNull;

import java.io.File;

public final class FilePermissions {
	
	private FilePermissions() {}
	
	public static boolean isReadable(@NonNull File file) {
		return file.exists() && file.canRead();
	}
	
	public static boolean isWritable(@NonNull File file) {
		return file.exists() && file.canWrite();
	}
	
	public static boolean isExecutable(@NonNull File file) {
		return file.exists() && file.canExecute();
	}
	
	public static boolean isReadWritable(@NonNull File file) {
		return isReadable (file) && isWritable(file);
	}
	
	public static boolean setReadable(@NonNull File file, boolean readable) {
		return file.setReadable(readable);
	}
	
	public static boolean setWritable(@NonNull File file, boolean writable) {
		return file.setWritable(writable);
	}
	
	public static boolean setExecutable(@NonNull File file, boolean executable) {
		return file.setExecutable(executable);
	}
}
