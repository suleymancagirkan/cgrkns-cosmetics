package dev.suleyman.cgrknshdskins.wing;

import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Immutable per-player wing rendering parameters (style/texture ID, RGB tint or live chroma,
 * size scale, and back mounting tilt) shared across gameplay, 3D GUI preview, and R2 sync.
 */
public record WingRenderSettings(
		String wingId,
		int colorRgb,
		boolean chroma,
		float scale,
		float tilt
) {
	public static final int DEFAULT_COLOR_RGB = 0x38B8FF;
	public static final float MIN_SCALE = 0.60F;
	public static final float MAX_SCALE = 1.50F;
	public static final float DEFAULT_SCALE = 1.00F;

	public static final float MIN_TILT = 0.00F;
	public static final float MAX_TILT = 2.00F;
	public static final float DEFAULT_TILT = 1.00F;

	private static final long START_NANOS = Util.getNanos();

	public static final WingRenderSettings NONE = new WingRenderSettings("", DEFAULT_COLOR_RGB, false, DEFAULT_SCALE, DEFAULT_TILT);

	public WingRenderSettings {
		wingId = wingId == null ? "" : wingId.trim();
		colorRgb = colorRgb & 0xFFFFFF;
		scale = Math.clamp(scale, MIN_SCALE, MAX_SCALE);
		tilt = Math.clamp(tilt, MIN_TILT, MAX_TILT);
	}

	public boolean isEmpty() {
		return this.wingId.isEmpty();
	}

	/**
	 * Resolves the current ARGB tint color (evaluating smooth wall-clock HSV rainbow when {@link #chroma} is enabled).
	 */
	public int resolveArgbColor() {
		if (this.chroma) {
			double elapsedSec = (Util.getNanos() - START_NANOS) * 1.0e-9D;
			float hue = (float) ((elapsedSec * 0.18D) % 1.0D);
			if (hue < 0.0F) {
				hue += 1.0F;
			}
			int rgb = Mth.hsvToRgb(hue, 0.78F, 1.0F) & 0xFFFFFF;
			return 0xFF000000 | rgb;
		}
		return 0xFF000000 | (this.colorRgb & 0xFFFFFF);
	}
}
