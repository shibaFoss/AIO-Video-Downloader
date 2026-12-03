package sysModules.sysPlayer.source;

import androidx.annotation.NonNull;

/**
 * A picture, blurred.
 *
 * <p>The blur is a box blur, done sideways and then down. A box blur is not a
 * gaussian one, but done twice it is close enough to one for a backdrop, and it
 * costs the same whatever the radius is: the window slides along the line and
 * every pixel is taken out of it once.
 *
 * <p>It is done on the pixels of the picture and not on a small copy that is
 * then made large again. That other way is cheaper and it loses the detail: a
 * picture taken down to a twentieth of its size and stretched back is a smear of
 * colour and nothing else. This keeps the size of the picture and softens it,
 * so the thing in the picture can still be recognised.
 *
 * <p>It is done here, on plain numbers, and not on a bitmap, so that it can be
 * tested without a phone.
 */
public final class ImageBlur {
	
	/**
	 * The smallest radius. Below this the picture does not change.
	 */
	public static final int MIN_RADIUS_PX = 2;
	
	/**
	 * The largest radius. A picture wider than this is not softened any more.
	 */
	public static final int MAX_RADIUS_PX = 48;
	
	/**
	 * How wide the picture has to be for one pixel of blur.
	 */
	static final int WIDTH_PER_RADIUS_PX = 40;
	
	private ImageBlur() {}
	
	/**
	 * How far to blur a picture of a given width.
	 *
	 * <p>The radius is a share of the width and not a number of pixels, because
	 * the same blur on a small picture and on a large one has to look the same:
	 * a picture of an album is small and a poster is not, and both are the same
	 * picture to the person looking at it.
	 *
	 * @param width how wide the picture is
	 * @return the radius, in pixels
	 */
	public static int radiusFor(int width) {
		if (width <= 0) return 0;
		final int radius = Math.round((float) width / WIDTH_PER_RADIUS_PX);
		return Math.max(MIN_RADIUS_PX, Math.min(MAX_RADIUS_PX, radius));
	}
	
	/**
	 * The picture, blurred.
	 *
	 * <p>The picture is given as it is laid out in memory: row after row, three
	 * bytes and a bit more for every pixel. The picture that comes back is the
	 * same size, because a blur that changes the size of a picture is a different
	 * picture.
	 *
	 * @param pixels the picture
	 * @param width  how wide it is
	 * @param height how tall it is
	 * @param radius how far to blur it
	 * @return a new array of the same length
	 */
	@NonNull
	public static int[] blur(@NonNull int[] pixels, int width, int height, int radius) {
		if (pixels == null || width <= 0 || height <= 0) return pixels;
		if (radius <= 0) return pixels.clone();
		final int[] sideways = new int[width * height];
		final int[] down = new int[width * height];
		// The window is passed twice in each direction, and a box passed twice is a
		// triangle. A triangle has a peak, and a box does not: blurring a bright
		// spot with a box leaves a flat square of the same brightness, and the
		// edges of it are square. The triangle keeps the bright part bright and
		// lets it fade away.
		pass(pixels, sideways, width, height, radius, 1);
		pass(sideways, down, width, height, radius, 1);
		pass(down, sideways, width, height, radius, width);
		pass(sideways, down, width, height, radius, width);
		return down;
	}
	
	/**
	 * One pass of the blur: the window slides along every line of the picture.
	 *
	 * @param src    where the picture is read from
	 * @param dst    where the softened picture is written to
	 * @param width  how wide the picture is
	 * @param height how tall it is
	 * @param radius how wide the window is, on each side of the pixel
	 * @param step   how far apart two pixels of a line are: one for a row, the width
	 *               of the picture for a column
	 */
	private static void pass(@NonNull int[] src,
	                         @NonNull int[] dst,
	                         int width,
	                         int height,
	                         int radius,
	                         int step) {
		final boolean sideways = step == 1;
		final int lines = sideways ? height : width;
		final int count = sideways ? width : height;
		final int window = radius * 2 + 1;
		
		for (int line = 0; line < lines; line++) {
			final int base = sideways ? line * width : line;
			int alpha = 0;
			int red = 0;
			int green = 0;
			int blue = 0;
			// The window starts half off the end of the line, and what is off the end
			// is the pixel at the end. That keeps the border of the picture from
			// going dark, which is what happens when the border is left alone.
			for (int i = -radius; i <= radius; i++) {
				final int pixel = src[base + clamped(i, count) * step];
				alpha += alphaOf(pixel);
				red += redOf(pixel);
				green += greenOf(pixel);
				blue += blueOf(pixel);
			}
			for (int i = 0; i < count; i++) {
				dst[base + i * step] = pack(alpha / window, red / window, green / window,
					blue / window);
				// The window moves on by one: what leaves it on one side comes in on the
				// other.
				final int leaving = src[base + clamped(i - radius, count) * step];
				final int entering = src[base + clamped(i + radius + 1, count) * step];
				alpha += alphaOf(entering) - alphaOf(leaving);
				red += redOf(entering) - redOf(leaving);
				green += greenOf(entering) - greenOf(leaving);
				blue += blueOf(entering) - blueOf(leaving);
			}
		}
	}
	
	private static int clamped(int index, int count) {
		if (index < 0) return 0;
		if (index >= count) return count - 1;
		return index;
	}
	
	private static int alphaOf(int pixel) {
		return (pixel >>> 24) & 0xFF;
	}
	
	private static int redOf(int pixel) {
		return (pixel >>> 16) & 0xFF;
	}
	
	private static int greenOf(int pixel) {
		return (pixel >>> 8) & 0xFF;
	}
	
	private static int blueOf(int pixel) {
		return pixel & 0xFF;
	}
	
	private static int pack(int alpha, int red, int green, int blue) {
		return (alpha << 24) | (red << 16) | (green << 8) | blue;
	}
}
