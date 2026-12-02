package coreUtils.library.views;

import static androidx.core.content.ContextCompat.getColor;

import android.app.Activity;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.MediaMetadataRetriever;
import android.view.DisplayCutout;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.animation.AlphaAnimation;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.view.inputmethod.InputMethodManager;
import android.widget.AdapterView;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.bumptech.glide.Glide;
import com.tubeaio.R;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.function.Consumer;

import coreUtils.base.BaseApplication;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.ThreadTask;
import coreUtils.library.storage.FileStorageUtility;
import coreUtils.library.strings.StringHelper;

public final class ViewsUtility {
	private static final LoggerUtils logger = LoggerUtils.from(ViewsUtility.class);
	
	private ViewsUtility() {}
	
	@Nullable
	private static BaseApplication getBaseApplication() {
		return BaseApplication.getInstance();
	}
	
	public static void hideView(View targetView) {
		hideView(targetView, View.GONE, false, 500);
	}
	
	public static void hideView(View targetView,
	                            boolean shouldAnimate,
	                            long animTimeout) {
		hideView(targetView, View.GONE, shouldAnimate, animTimeout);
	}
	
	public static void showView(View targetView) {
		showView(targetView, false, 500);
	}
	
	public static void hideView(View targetView,
	                            int visibility,
	                            boolean shouldAnimate,
	                            long animTimeout) {
		if (targetView == null) return;
		if (targetView.getVisibility() != View.VISIBLE) return;
		
		targetView.animate().cancel();
		if (shouldAnimate) {
			targetView.animate()
				.alpha(0f)
				.setDuration(animTimeout)
				.withEndAction(() -> {
					targetView.setVisibility(visibility);
					targetView.setAlpha(1f);
				})
				.start();
		} else {
			targetView.setVisibility(visibility);
		}
	}
	
	public static void showView(View targetView, boolean shouldAnimate,
	                            long animTimeout) {
		if (targetView == null) return;
		if (targetView.getVisibility() == View.VISIBLE) return;
		targetView.animate().cancel();
		
		if (shouldAnimate) {
			targetView.setAlpha(0f);
			targetView.setVisibility(View.VISIBLE);
			
			targetView.animate()
				.alpha(1f)
				.setDuration(animTimeout)
				.start();
		} else {
			targetView.setVisibility(View.VISIBLE);
		}
	}
	
	public static void unbindDrawables(@Nullable View view) {
		try {
			if (view == null) {
				return;
			}
			
			Drawable background = view.getBackground();
			if (background != null) {
				background.setCallback(null);
			}
			
			if (view instanceof ImageView) {
				((ImageView) view).setImageBitmap(null);
			} else if (view instanceof ViewGroup viewGroup) {
				
				for (int index = 0; index < viewGroup.getChildCount(); index++) {
					unbindDrawables(viewGroup.getChildAt(index));
				}
				
				if (!(viewGroup instanceof AdapterView)) {
					viewGroup.removeAllViews();
				}
			}
		} catch (Exception error) {
			logger.error(error);
		}
	}
	
	public static void setViewOnClickListener(@Nullable View.OnClickListener listener,
	                                          @Nullable Activity activity,
	                                          @IdRes int... ids) {
		if (activity == null || ids == null) return;
		for (int id : ids) {
			View view = activity.findViewById(id);
			if (view != null) {
				view.setOnClickListener(listener);
			}
		}
	}
	
	public static void setViewOnClickListener(@Nullable View.OnClickListener listener,
	                                          @Nullable View layout,
	                                          @IdRes int... ids) {
		if (layout == null || ids == null) return;
		for (int id : ids) {
			View view = layout.findViewById(id);
			if (view != null) {
				view.setOnClickListener(listener);
			}
		}
	}
	
	public static void animateInfiniteRotation(@Nullable Activity activity,
	                                           @Nullable View view) {
		if (activity == null || view == null) return;
		Animation animation = AnimationUtils.loadAnimation(
			activity, R.anim.anim_rotate_clockwise);
		view.startAnimation(animation);
	}
	
	public static void showOnScreenKeyboard(@Nullable Activity activity,
	                                        @Nullable View focusedView) {
		if (activity == null || focusedView == null) return;
		focusedView.requestFocus();
		focusedView.post(() -> {
			WindowInsetsController controller =
				focusedView.getWindowInsetsController();
			if (controller != null) controller.show(WindowInsets.Type.ime());
		});
	}
	
	public static void hideOnScreenKeyboard(
		@Nullable Activity activity,
		@Nullable View focusedView) {
		if (activity == null || focusedView == null) return;
		
		InputMethodManager inputMethodManager =
			(InputMethodManager) activity.getSystemService(
				Context.INPUT_METHOD_SERVICE
			);
		
		if (inputMethodManager != null) {
			inputMethodManager.hideSoftInputFromWindow(
				focusedView.getWindowToken(),
				0
			);
		}
	}
	
	private static boolean isLatin(@Nullable Character.UnicodeScript script) {
		return script == Character.UnicodeScript.LATIN;
	}
	
	public static void tintDrawableWithPrimaryColor(@Nullable Drawable targetDrawable) {
		if (targetDrawable == null) return;
		BaseApplication app = getBaseApplication();
		if (app == null) return;
		int tintColor = getColor(app, R.color.color_primary);
		DrawableCompat.setTint(targetDrawable, tintColor);
	}
	
	public static void tintDrawableWithSecondaryColor(@Nullable Drawable targetDrawable) {
		if (targetDrawable == null) return;
		BaseApplication app = getBaseApplication();
		if (app == null) return;
		int tintColor = getColor(app, R.color.color_secondary);
		DrawableCompat.setTint(targetDrawable, tintColor);
	}
	
	public static void tintDrawableWithProvidedColor(@Nullable Drawable targetDrawable,
	                                                 int colorResId) {
		if (targetDrawable == null) return;
		BaseApplication app = getBaseApplication();
		if (app == null) return;
		int tintColor = getColor(app, colorResId);
		DrawableCompat.setTint(targetDrawable, tintColor);
	}
	
	public static boolean isOnScreenKeyboardVisible(@Nullable Activity activity) {
		if (activity == null) return false;
		
		View rootView = activity.findViewById(android.R.id.content);
		if (rootView == null) return false;
		
		Rect rect = new Rect();
		rootView.getWindowVisibleDisplayFrame(rect);
		
		int screenHeight = rootView.getRootView().getHeight();
		int keypadHeight = screenHeight - rect.bottom;
		
		return keypadHeight > 100;
	}
	
	public static void toggleViewVisibility(View targetView,
	                                        boolean shouldAnimate,
	                                        long animTimeout) {
		if (targetView == null) return;
		if (shouldAnimate) {
			if (targetView.getVisibility() == View.VISIBLE) {
				
				targetView.animate()
					.alpha(0f)
					.setDuration(animTimeout)
					.withEndAction(() ->
						targetView.setVisibility(View.GONE)
					)
					.start();
				
			} else {
				
				targetView.setAlpha(0f);
				targetView.setVisibility(View.VISIBLE);
				
				targetView.animate()
					.alpha(1f)
					.setDuration(animTimeout)
					.start();
			}
			
		} else {
			targetView.setVisibility(
				targetView.getVisibility() == View.VISIBLE
					? View.GONE
					: View.VISIBLE
			);
		}
	}
	
	public static void toggleViewVisibility(View targetView) {
		toggleViewVisibility(targetView, false, 300);
	}
	
	public static void toggleViewVisibility(View targetView,
	                                        boolean shouldAnimate) {
		toggleViewVisibility(targetView, shouldAnimate, 300);
	}
	
	public static int getTopCutoutHeight(@Nullable Activity activity) {
		if (activity == null) return 0;
		
		WindowInsets windowInsets = activity.getWindow()
			.getDecorView()
			.getRootWindowInsets();
		
		if (windowInsets == null ||
			windowInsets.getDisplayCutout() == null) {
			return 0;
		}
		
		return windowInsets.getDisplayCutout().getSafeInsetTop();
	}
	
	public static void setTopMarginWithCutout(@Nullable View view,
	                                          @Nullable Activity activity) {
		if (view == null || activity == null) return;
		
		ViewGroup.LayoutParams params = view.getLayoutParams();
		if (!(params instanceof ViewGroup.MarginLayoutParams layoutParams)) return;
		
		layoutParams.topMargin = getTopCutoutHeight(activity);
		view.setLayoutParams(layoutParams);
	}
	
	public static int[] measureViewSize(View view) {
		if (view == null) return new int[]{0, 0};
		
		view.measure(
			View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
			View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
		);
		
		return new int[]{
			view.getMeasuredWidth(),
			view.getMeasuredHeight()
		};
	}
	
	public static void animateViewVisibility(
		View targetView, int visibility, int duration
	) {
		if (targetView == null) return;
		
		float alpha = visibility == View.VISIBLE ? 1f : 0f;
		
		targetView.animate()
			.alpha(alpha)
			.setDuration(duration)
			.withStartAction(() -> {
				if (visibility == View.VISIBLE) {
					targetView.setVisibility(View.VISIBLE);
				}
			})
			.withEndAction(() -> {
				if (visibility != View.VISIBLE) {
					targetView.setVisibility(visibility);
				}
			})
			.start();
	}
	
	public static void animateFadInOutAnim(@Nullable View targetView) {
		if (targetView == null) return;
		Animation current = targetView.getAnimation();
		if (current != null && !current.hasEnded()) return;
		
		AlphaAnimation anim = new AlphaAnimation(0f, 1f);
		anim.setDuration(500);
		anim.setRepeatCount(Animation.INFINITE);
		anim.setRepeatMode(Animation.REVERSE);
		
		targetView.startAnimation(anim);
	}
	
	public static void closeAnyAnimation(@Nullable View view) {
		if (view != null) {
			view.clearAnimation();
		}
	}
	
	public static void fadeOutView(
		@Nullable View view, long duration,
		@Nullable Runnable onAnimationEnd) {
		if (view == null) return;
		
		AlphaAnimation fadeOut = new AlphaAnimation(1.0f, 0.0f);
		fadeOut.setDuration(duration);
		fadeOut.setFillAfter(true);
		
		fadeOut.setAnimationListener(new Animation.AnimationListener() {
			@Override
			public void onAnimationStart(Animation animation) {}
			
			@Override
			public void onAnimationEnd(Animation animation) {
				if (onAnimationEnd != null) {
					try {
						onAnimationEnd.run();
					} catch (RuntimeException error) {
						logger.error("Error in animation end callback", error);
					}
				}
			}
			
			@Override
			public void onAnimationRepeat(Animation animation) {}
		});
		
		view.startAnimation(fadeOut);
	}
	
	public static void fadeOutView(@Nullable View view,
	                               @Nullable Runnable onAnimationEnd) {
		fadeOutView(view, 300L, onAnimationEnd);
	}
	
	public static void fadeOutView(@Nullable View view) {
		fadeOutView(view, 300L, null);
	}
	
	public static void loadThumbnailFromUrl(@NonNull String thumbnailUrl,
	                                        @NonNull ImageView targetImageView,
	                                        @Nullable Integer placeHolderDrawableId,
	                                        @Nullable OnDoneListener onDoneListener) {
		if (thumbnailUrl.isEmpty()) return;
		ThreadTask.executeInBackground(() -> {
			InputStream input = null;
			HttpURLConnection connection = null;
			
			try {
				URL url = new URL(thumbnailUrl);
				connection = (HttpURLConnection) url.openConnection();
				connection.setDoInput(true);
				connection.setConnectTimeout(5000);
				connection.setReadTimeout(5000);
				connection.connect();
				input = connection.getInputStream();
				
				Bitmap bitmap = BitmapFactory.decodeStream(input);
				if (bitmap == null) return;
				
				boolean isPortrait = bitmap.getHeight() > bitmap.getWidth();
				
				Bitmap rotatedBitmap = isPortrait
					? rotateBitmap(bitmap, 90f)
					: bitmap;
				
				ThreadTask.executeOnMainThread(() ->
					targetImageView.post(() -> {
							Glide.with(targetImageView.getContext())
								.load(rotatedBitmap)
								.into(targetImageView);
							if (onDoneListener != null) {
								onDoneListener.onDone();
							}
						}
					)
				);
			} catch (Exception error) {
				logger.error(error);
				ThreadTask.executeOnMainThread(() ->
					targetImageView.post(() -> {
						if (placeHolderDrawableId != null) {
							targetImageView.setImageResource(placeHolderDrawableId);
						}
						
						if (onDoneListener != null) {
							onDoneListener.onDone();
						}
					}));
			} finally {
				try {
					if (input != null) {
						input.close();
					}
				} catch (Exception error) {
					logger.error(error);
				}
				
				if (connection != null) {
					connection.disconnect();
				}
			}
		});
	}
	
	public static Bitmap rotateBitmap(@NonNull Bitmap bitmap, float angle) {
		if (bitmap.isRecycled()) return bitmap;
		
		Matrix matrix = new Matrix();
		matrix.postRotate(angle);
		
		Bitmap rotatedBitmap = Bitmap.createBitmap(bitmap, 0, 0,
			bitmap.getWidth(), bitmap.getHeight(), matrix, true);
		
		if (rotatedBitmap != bitmap &&
			!bitmap.isRecycled()) {
			bitmap.recycle();
		}
		
		return rotatedBitmap;
	}
	
	@Nullable
	public static Bitmap getThumbnailFromFile(@NonNull File targetFile,
	                                          @Nullable String fallbackThumbUrl,
	                                          int requiredThumbWidth) {
		if (!targetFile.exists() || !targetFile.isFile()) return null;
		try {
			if (FileStorageUtility.isAudioByName(targetFile.getName())) {
				Bitmap bitmap = extractAudioAlbumArt(targetFile);
				if (bitmap != null) return bitmap;
				
			} else if (FileStorageUtility.isImageByName(targetFile.getName())) {
				Bitmap bitmap = getBitmapFromFile(targetFile);
				if (bitmap != null) return scaleBitmap(bitmap, requiredThumbWidth);
				
			} else if (targetFile.getName().toLowerCase(Locale.ROOT).endsWith(".apk")) {
				final Bitmap[] apkBitmap = new Bitmap[1];
				loadApkIcon(targetFile, null, null, bitmap -> apkBitmap[0] = bitmap);
				if (apkBitmap[0] != null) return apkBitmap[0];
			}
			
			Bitmap originalBitmap = null;
			
			if (fallbackThumbUrl != null && !fallbackThumbUrl.isEmpty()) {
				originalBitmap = getBitmapFromThumbnailUrl(fallbackThumbUrl);
			}
			
			if (originalBitmap == null) {
				try (MediaMetadataRetriever retriever =
					     new MediaMetadataRetriever()) {
					
					retriever.setDataSource(targetFile.getAbsolutePath());
					
					originalBitmap = retriever.getFrameAtTime(
						5_000_000,
						MediaMetadataRetriever.OPTION_CLOSEST_SYNC
					);
					
					if (originalBitmap == null) {
						originalBitmap = retriever.getFrameAtTime();
					}
				}
			}
			
			if (originalBitmap != null
				&& originalBitmap.getWidth() > 0
				&& originalBitmap.getHeight() > 0
				&& requiredThumbWidth > 0) {
				
				float aspectRatio =
					(float) originalBitmap.getHeight()
						/ originalBitmap.getWidth();
				
				int targetHeight =
					Math.max(1, (int) (requiredThumbWidth * aspectRatio));
				
				return Bitmap.createScaledBitmap(
					originalBitmap,
					requiredThumbWidth,
					targetHeight,
					false
				);
			}
			
		} catch (Exception error) {
			logger.error("Error while getting thumbnail from file:", error);
		}
		
		return null;
	}
	
	public static boolean loadApkIcon(@NonNull File apkFile,
	                                  @Nullable ImageView imageViewHolder,
	                                  @Nullable Drawable defaultThumbDrawable,
	                                  @Nullable Consumer<Bitmap> onApkIconFound) {
		final ImageView.ScaleType centerInside =
			ImageView.ScaleType.CENTER_INSIDE;
		
		final String apkPath = apkFile.getAbsolutePath();
		if (imageViewHolder != null) imageViewHolder.setTag(apkPath);
		if (!apkFile.exists() || !apkFile.isFile() || !apkFile.getName()
			.toLowerCase(Locale.ROOT)
			.endsWith(".apk")) {
			
			ThreadTask.executeOnMainThread(() -> {
				if (imageViewHolder != null) {
					if (!apkPath.equals(imageViewHolder.getTag())) return;
					
					imageViewHolder.setScaleType(centerInside);
					imageViewHolder.setPadding(0, 0, 0, 0);
					imageViewHolder.setImageDrawable(defaultThumbDrawable);
				}
			});
			
			return false;
		}
		
		BaseApplication app = getBaseApplication();
		if (app == null) return false;
		PackageManager packageManager = app.getPackageManager();
		
		try {
			int getMetaData = PackageManager.GET_META_DATA;
			PackageInfo packageInfo =
				packageManager.getPackageArchiveInfo(apkPath, getMetaData);
			
			if (packageInfo == null
				|| packageInfo.applicationInfo == null) {
				
				ThreadTask.executeOnMainThread(() -> {
					if (imageViewHolder != null) {
						if (!apkPath.equals(imageViewHolder.getTag())) return;
						imageViewHolder.setScaleType(centerInside);
						imageViewHolder.setPadding(0, 0, 0, 0);
						imageViewHolder.setImageDrawable(defaultThumbDrawable);
					}
				});
				
				return false;
			}
			
			ApplicationInfo appInfo = packageInfo.applicationInfo;
			appInfo.sourceDir = apkPath;
			appInfo.publicSourceDir = apkPath;
			
			Drawable drawableIcon = appInfo.loadIcon(packageManager);
			
			if (drawableIcon == null) {
				ThreadTask.executeOnMainThread(() -> {
					if (imageViewHolder != null) {
						if (!apkPath.equals(imageViewHolder.getTag())) return;
						imageViewHolder.setScaleType(centerInside);
						imageViewHolder.setPadding(0, 0, 0, 0);
						imageViewHolder.setImageDrawable(defaultThumbDrawable);
					}
				});
				
				return false;
			}
			
			ThreadTask.executeOnMainThread(() -> {
				if (imageViewHolder != null) {
					if (!apkPath.equals(imageViewHolder.getTag())) return;
					imageViewHolder.setImageDrawable(drawableIcon);
					imageViewHolder.setScaleType(centerInside);
					imageViewHolder.setPadding(0, 0, 0, 0);
				}
			});
			
			Bitmap bitmap = drawableToBitmap(drawableIcon);
			if (bitmap != null && onApkIconFound != null) {
				onApkIconFound.accept(bitmap);
			}
			
			return true;
			
		} catch (Exception error) {
			logger.error("Error while extracting app icon from apk file:", error);
			ThreadTask.executeOnMainThread(() -> {
				if (imageViewHolder != null) {
					if (!apkPath.equals(imageViewHolder.getTag())) return;
					imageViewHolder.setScaleType(ImageView.ScaleType.FIT_CENTER);
					imageViewHolder.setPadding(0, 0, 0, 0);
					imageViewHolder.setImageDrawable(defaultThumbDrawable);
				}
			});
			
			return false;
		}
	}
	
	public static Bitmap getBitmapFromFile(@NonNull File imageFile) {
		try {
			if (imageFile.exists() && imageFile.isFile()) {
				return BitmapFactory.decodeFile(imageFile.getAbsolutePath());
			}
			
			return null;
		} catch (Exception error) {
			logger.error("Error found while getting bitmap from a file:", error);
			return null;
		}
	}
	
	public static boolean isBlackThumbnail(@NonNull File targetImageFile) {
		if (!targetImageFile.exists()) return false;
		
		try {
			BitmapFactory.Options options = new BitmapFactory.Options();
			options.inJustDecodeBounds = true;
			String imagePath = targetImageFile.getAbsolutePath();
			BitmapFactory.decodeFile(imagePath, options);
			
			int maxSize = 64;
			int maxDimension = Math.max(options.outWidth, options.outHeight);
			int scale = Math.max(1, maxDimension / maxSize);
			
			BitmapFactory.Options decodeOptions = new BitmapFactory.Options();
			decodeOptions.inSampleSize = scale;
			
			Bitmap bitmap = BitmapFactory.decodeFile(imagePath, decodeOptions);
			
			if (bitmap == null) return false;
			
			try {
				for (int x = 0; x < bitmap.getWidth(); x++) {
					for (int y = 0; y < bitmap.getHeight(); y++) {
						if (bitmap.getPixel(x, y) != Color.BLACK) {
							return false;
						}
					}
				}
				
				return true;
			} finally {
				bitmap.recycle();
			}
		} catch (Exception error) {
			logger.error("Error checking black thumbnail", error);
			return false;
		}
	}
	
	public static Bitmap getBitmapFromThumbnailUrl(@NonNull String thumbnailUrl) {
		if (thumbnailUrl.isEmpty()) return null;
		
		HttpURLConnection connection = null;
		InputStream inputStream = null;
		
		try {
			URL url = new URL(thumbnailUrl);
			
			connection = (HttpURLConnection) url.openConnection();
			connection.setConnectTimeout(5000);
			connection.setReadTimeout(5000);
			connection.setDoInput(true);
			connection.connect();
			
			if (connection.getResponseCode() == HttpURLConnection.HTTP_OK
				&& connection.getContentType() != null
				&& connection.getContentType()
				.toLowerCase(Locale.ROOT).contains("image")) {
				inputStream = new BufferedInputStream(connection.getInputStream());
				return BitmapFactory.decodeStream(inputStream);
			}
			
			return null;
			
		} catch (Exception error) {
			logger.error("Error found while getting thumbnail from a remote url:", error);
			return null;
			
		} finally {
			if (inputStream != null) {
				try {
					inputStream.close();
				} catch (IOException error) {
					logger.error(error);
				}
			}
			
			if (connection != null) {
				connection.disconnect();
			}
		}
	}
	
	public static Bitmap drawableToBitmap(Drawable drawable) {
		if (drawable == null) return null;
		
		if (drawable instanceof BitmapDrawable) {
			return ((BitmapDrawable) drawable).getBitmap();
		}
		
		int width = drawable.getIntrinsicWidth() > 0
			? drawable.getIntrinsicWidth()
			: 1;
		
		int height = drawable.getIntrinsicHeight() > 0
			? drawable.getIntrinsicHeight()
			: 1;
		
		try {
			Bitmap bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
			Canvas canvas = new Canvas(bitmap);
			drawable.setBounds(0, 0, canvas.getWidth(), canvas.getHeight());
			drawable.draw(canvas);
			return bitmap;
			
		} catch (Exception error) {
			logger.error("Error found while converting drawable to a bitmap:", error);
			return null;
		}
	}
	
	public static Bitmap scaleBitmap(@NonNull Bitmap targetBitmap,
	                                 int requiredThumbWidth) {
		if (requiredThumbWidth <= 0 ||
			targetBitmap.getWidth() <= 0) {
			return targetBitmap;
		}
		
		float aspectRatio = (float)
			targetBitmap.getHeight() / targetBitmap.getWidth();
		
		int targetHeight = Math.max(1, (int)
			(requiredThumbWidth * aspectRatio));
		
		if (targetBitmap.getWidth() == requiredThumbWidth
			&& targetBitmap.getHeight() == targetHeight) {
			return targetBitmap;
		}
		
		return Bitmap.createScaledBitmap(
			targetBitmap,
			requiredThumbWidth,
			targetHeight,
			false
		);
	}
	
	@Nullable
	public static Bitmap extractAudioAlbumArt(@NonNull File audioFile) {
		if (!audioFile.exists()) return null;
		
		try (MediaMetadataRetriever retriever = new MediaMetadataRetriever()) {
			retriever.setDataSource(audioFile.getAbsolutePath());
			
			byte[] embeddedPicture = retriever.getEmbeddedPicture();
			if (embeddedPicture == null) return null;
			
			BitmapFactory.Options optionsBounds =
				new BitmapFactory.Options();
			
			optionsBounds.inJustDecodeBounds = true;
			BitmapFactory.decodeByteArray(embeddedPicture, 0,
				embeddedPicture.length, optionsBounds);
			
			int maxSize = 412;
			int largestDimension = Math.max(
				optionsBounds.outWidth,
				optionsBounds.outHeight
			);
			
			int scale = Math.max(1, largestDimension / maxSize);
			BitmapFactory.Options decodeOptions =
				new BitmapFactory.Options();
			
			decodeOptions.inSampleSize = scale;
			return BitmapFactory.decodeByteArray(embeddedPicture, 0,
				embeddedPicture.length, decodeOptions);
			
		} catch (Exception error) {
			logger.error(error);
			return null;
		}
	}
	
	public static void setTopCutoutHeight(@NonNull View view) {
		WindowInsets rootWindowInsets = view.getRootWindowInsets();
		if (rootWindowInsets == null) return;
		
		DisplayCutout cutout = rootWindowInsets.getDisplayCutout();
		
		if (cutout != null) {
			int cutoutHeight = 0;
			
			for (Rect rect : cutout.getBoundingRects()) {
				if (rect.top == 0) {
					cutoutHeight = rect.height();
					break;
				}
			}
			
			ViewGroup.LayoutParams params = view.getLayoutParams();
			
			if (params != null) {
				params.height = cutoutHeight;
				view.setLayoutParams(params);
			}
		}
	}
	
	public static String getCurrentDeviceOrientation(Activity activity) {
		if (activity == null) return "undefined";
		return switch (activity.getResources().getConfiguration().orientation) {
			case Configuration.ORIENTATION_LANDSCAPE -> "landscape";
			case Configuration.ORIENTATION_PORTRAIT -> "portrait";
			default -> "undefined";
		};
	}
	
	public static void shrinkTextToFitView(@NonNull TextView textView,
	                                       @NonNull String text,
	                                       @NonNull String endMatch) {
		int availableWidth = textView.getWidth()
			- textView.getPaddingStart()
			- textView.getPaddingEnd();
		
		if (availableWidth <= 0) {
			textView.post(() ->
				shrinkTextToFitView(textView, text, endMatch)
			);
			return;
		}
		
		String newText = text;
		Paint paint = new Paint(textView.getPaint());
		
		try {
			if (newText.toLowerCase(Locale.ROOT)
				.endsWith(endMatch.toLowerCase(Locale.ROOT))) {
				
				while (paint.measureText(newText) > availableWidth
					&& newText.length() > 4) {
					
					if (newText.toLowerCase(Locale.ROOT)
						.endsWith(endMatch.toLowerCase(Locale.ROOT))) {
						newText = newText.substring(0, newText.length() - endMatch.length());
					} else {
						newText = newText.substring(0, newText.length() - 1);
					}
				}
			}
			
			textView.setText(StringHelper.text(textView, newText));
		} catch (Exception error) {
			logger.error("Error found while shrinking text to fit view", error);
			textView.setText(StringHelper.text(textView, text));
		}
	}
	
	public static void setTextColor(@NonNull TextView textView,
	                                int colorResId) {
		Context context = textView.getContext();
		int textColor = getColor(context, colorResId);
		textView.setTextColor(textColor);
	}
	
	public static void setLeftSideDrawable(@NonNull TextView textView,
	                                       @DrawableRes int drawableResId) {
		Context textViewContext = textView.getContext();
		Drawable drawable = ContextCompat.getDrawable(textViewContext, drawableResId);
		
		if (drawable != null) {
			int intrinsicWidth = drawable.getIntrinsicWidth();
			int intrinsicHeight = drawable.getIntrinsicHeight();
			drawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
		}
		
		textView.setCompoundDrawables(drawable, null, null, null);
	}
	
	public static void setLeftSideDrawable(@NonNull TextView textView,
	                                       @NonNull Drawable drawable) {
		Context textViewContext = textView.getContext();
		if (drawable != null) {
			int intrinsicWidth = drawable.getIntrinsicWidth();
			int intrinsicHeight = drawable.getIntrinsicHeight();
			drawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
		}
		
		textView.setCompoundDrawables(drawable, null, null, null);
	}
	
	public static void setRightSideDrawable(@NonNull TextView textView,
	                                        @DrawableRes int drawableResId,
	                                        boolean keepExistingDrawables) {
		Context context = textView.getContext();
		Drawable newDrawable = ContextCompat.getDrawable(context, drawableResId);
		
		if (newDrawable != null) {
			int intrinsicWidth = newDrawable.getIntrinsicWidth();
			int intrinsicHeight = newDrawable.getIntrinsicHeight();
			newDrawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
		}
		
		if (keepExistingDrawables) {
			Drawable[] drawables = textView.getCompoundDrawables();
			
			Drawable left = drawables[0];
			Drawable top = drawables[1];
			Drawable bottom = drawables[3];
			
			textView.setCompoundDrawables(left, top, newDrawable, bottom);
		} else {
			textView.setCompoundDrawables(null, null, newDrawable, null);
		}
	}
	
	public static void setRightSideDrawable(@NonNull TextView textView,
	                                        @NonNull Drawable drawable,
	                                        boolean keepExistingDrawables) {
		Context context = textView.getContext();
		if (drawable != null) {
			int intrinsicWidth = drawable.getIntrinsicWidth();
			int intrinsicHeight = drawable.getIntrinsicHeight();
			drawable.setBounds(0, 0, intrinsicWidth, intrinsicHeight);
		}
		
		if (keepExistingDrawables) {
			Drawable[] drawables = textView.getCompoundDrawables();
			
			Drawable left = drawables[0];
			Drawable top = drawables[1];
			Drawable bottom = drawables[3];
			
			textView.setCompoundDrawables(left, top, drawable, bottom);
		} else {
			textView.setCompoundDrawables(null, null, drawable, null);
		}
	}
	
	public interface OnDoneListener {
		void onDone();
	}
}
