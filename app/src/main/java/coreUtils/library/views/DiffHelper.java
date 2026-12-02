package coreUtils.library.views;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;

import java.util.function.BiPredicate;

public final class DiffHelper {
	
	private DiffHelper() {}
	
	@NonNull
	public static <T> DiffUtil.ItemCallback<T> itemCallback(
		@NonNull BiPredicate<T, T> areItemsTheSame,
		@NonNull BiPredicate<T, T> areContentsTheSame) {
		return new DiffUtil.ItemCallback<>() {
			@Override
			public boolean areItemsTheSame(@NonNull T oldItem, @NonNull T newItem) {
				return areItemsTheSame.test(oldItem, newItem);
			}
			
			@Override
			public boolean areContentsTheSame(@NonNull T oldItem, @NonNull T newItem) {
				return areContentsTheSame.test(oldItem, newItem);
			}
		};
	}
	
	@NonNull
	public static <T> DiffUtil.ItemCallback<T> referenceCallback() {
		return itemCallback((a, b) -> a == b, Object::equals);
	}
}
