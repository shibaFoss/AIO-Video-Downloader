package coreUtils.library.views;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;

import androidx.annotation.ColorInt;
import androidx.annotation.ColorRes;
import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;

import coreUtils.library.process.LoggerUtils;

public final class ColorUtility {
	
	private static final LoggerUtils logger = LoggerUtils.from(ColorUtility.class);
	
	private ColorUtility() {}
	
	@ColorInt
	public static int getColor(@NonNull Context context, @ColorRes int colorResId) {
		logger.debug("getColor", "Getting color for resId: " + colorResId);
		return ContextCompat.getColor(context, colorResId);
	}
	
	@ColorInt
	public static int withAlpha(@ColorInt int color, int alpha) {
		return Color.argb(Math.max(0, Math.min(255, alpha)),
			Color.red(color), Color.green(color), Color.blue(color));
	}
	
	@ColorInt
	public static int darken(@ColorInt int color, float factor) {
		float f = Math.max(0f, Math.min(1f, 1f - factor));
		return Color.argb(Color.alpha(color),
			(int) (Color.red(color) * f),
			(int) (Color.green(color) * f),
			(int) (Color.blue(color) * f));
	}
	
	@ColorInt
	public static int lighten(@ColorInt int color, float factor) {
		float f = Math.max(0f, Math.min(1f, factor));
		int r = Color.red(color) + (int) ((255 - Color.red(color)) * f);
		int g = Color.green(color) + (int) ((255 - Color.green(color)) * f);
		int b = Color.blue(color) + (int) ((255 - Color.blue(color)) * f);
		return Color.argb(Color.alpha(color), r, g, b);
	}
	
	@NonNull
	public static ColorStateList stateList(@ColorInt int color) {
		return ColorStateList.valueOf(color);
	}
	
	@ColorInt
	public static int parse(@NonNull String colorString) {
		logger.debug("parse", "Parsing color string: " + colorString);
		return Color.parseColor(colorString);
	}
}
