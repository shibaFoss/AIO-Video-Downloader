package coreUtils.library.views;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewbinding.ViewBinding;

public final class ViewBindingUtils {
	
	private ViewBindingUtils() {}
	
	public interface Inflater<VB extends ViewBinding> {
		@NonNull
		VB inflate(@NonNull LayoutInflater inflater,
		           @Nullable ViewGroup parent,
		           boolean attachToParent);
	}
	
	@NonNull
	public static <VB extends ViewBinding> VB
	inflate(@NonNull LayoutInflater inflater,
	        @NonNull Inflater<VB> inflaterFn,
	        @Nullable ViewGroup parent,
	        boolean attachToParent) {
		return inflaterFn.inflate(inflater, parent, attachToParent);
	}
	
	@Nullable
	public static <T extends View> T findViewById(@NonNull View root, int id) {
		return root.findViewById(id);
	}
}
