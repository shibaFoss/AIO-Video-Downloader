package coreUtils.library.storage;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.File;

public final class FileNode {
	
	@NonNull
	private final File file;
	
	public FileNode(@NonNull File file) {this.file = file;}
	
	@NonNull
	public File file() {return file;}
	
	@NonNull
	public String name() {return file.getName();}
	
	@NonNull
	public String path() {return file.getAbsolutePath();}
	
	public boolean isDirectory() {return file.isDirectory();}
	
	public boolean isFile() {return file.isFile();}
	
	public boolean isHidden() {return file.isHidden();}
	
	public long size() {return file.isFile() ? file.length() : 0L;}
	
	public long lastModified() {return file.lastModified();}
	
	public boolean exists() {return file.exists();}
	
	public boolean canRead() {return file.canRead();}
	
	public boolean canWrite() {return file.canWrite();}
	
	@Nullable
	public String extension() {
    return FileStorageUtility.getFileExtension(file.getName()) == null ?
      "" : FileStorageUtility.getFileExtension(file.getName());}
}
