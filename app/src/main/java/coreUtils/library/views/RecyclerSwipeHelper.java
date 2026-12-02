package coreUtils.library.views;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.ItemTouchHelper;
import androidx.recyclerview.widget.RecyclerView;

public final class RecyclerSwipeHelper {
	
	public interface SwipeCallback {
		void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction);
	}
	
	private RecyclerSwipeHelper() {}
	
	@NonNull
	public static ItemTouchHelper swipe(@NonNull SwipeCallback callback
    , int directions) {
		return new ItemTouchHelper(new ItemTouchHelper.SimpleCallback(0, directions) {
			@Override
			public boolean onMove(@NonNull RecyclerView recyclerView,
                            @NonNull RecyclerView.ViewHolder viewHolder,
                            @NonNull RecyclerView.ViewHolder target) {
				return false;
			}
			
			@Override
			public void onSwiped(@NonNull RecyclerView.ViewHolder viewHolder, int direction) {
				callback.onSwiped(viewHolder, direction);
			}
		});
	}
	
	@NonNull
	public static ItemTouchHelper attach(@NonNull RecyclerView recyclerView,
	                                     @NonNull SwipeCallback callback, int directions) {
		ItemTouchHelper helper = swipe(callback, directions);
		helper.attachToRecyclerView(recyclerView);
		return helper;
	}
}
