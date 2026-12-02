package coreUtils.library.views;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

public final class DrawableUtility {
	
	private DrawableUtility() {}
	
	@Nullable
	public static Drawable getDrawable(@NonNull Context context,
	                                   @DrawableRes int resId) {
		return ContextCompat.getDrawable(context, resId);
	}
	
	@Nullable
	public static Drawable tinted(@NonNull Context context,
	                              @DrawableRes int resId,
                                @ColorInt int tintColor) {
		Drawable drawable = getDrawable(context, resId);
		return tinted(drawable, tintColor);
	}
	
	@Nullable
	public static Drawable tinted(@Nullable Drawable drawable,
	                              @ColorInt int tintColor) {
		if (drawable == null) return null;
		Drawable wrapped = DrawableCompat.wrap(drawable.mutate());
		DrawableCompat.setTintList(wrapped, ColorStateList.valueOf(tintColor));
		return wrapped;
	}
	
	public static void setBounds(@NonNull Drawable drawable,
	                             int width, int height) {
		drawable.setBounds(0, 0, width, height);
	}
	
	public static void intrinsicBounds(@NonNull Drawable drawable) {
		drawable.setBounds(0, 0, Math.max(0,
				drawable.getIntrinsicWidth()),
			Math.max(0, drawable.getIntrinsicHeight()));
	}
}
