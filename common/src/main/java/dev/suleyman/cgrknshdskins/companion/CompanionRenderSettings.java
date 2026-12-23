package dev.suleyman.cgrknshdskins.companion;

import java.awt.Color;

/**
 * Immutable snapshot of a player's floating animated 3D Mini-Figurine Companion settings,
 * shared across local player, multiplayer Cloudflare R2 sync, Photo Studio, and 3D Wardrobe Room.
 */
public record CompanionRenderSettings(
		String companionId,
		int colorRgb,
		boolean chroma,
		float scale,
		CompanionAnchorSide anchorSide
) {
	public static final int DEFAULT_COLOR_RGB = 0x38B8FF;
	public static final float DEFAULT_SCALE = 1.0F;
	public static final float MIN_SCALE = 0.65F;
	public static final float MAX_SCALE = 1.50F;

	public static final CompanionRenderSettings NONE =
			new CompanionRenderSettings("", DEFAULT_COLOR_RGB, false, DEFAULT_SCALE, CompanionAnchorSide.RIGHT);

	public CompanionRenderSettings {
		companionId = companionId == null ? "" : companionId.trim();
		colorRgb = colorRgb & 0xFFFFFF;
		scale = Math.clamp(scale <= 0.0F ? DEFAULT_SCALE : scale, MIN_SCALE, MAX_SCALE);
		anchorSide = anchorSide == null ? CompanionAnchorSide.RIGHT : anchorSide;
	}

	public boolean isEmpty() {
		return this.companionId.isEmpty();
	}

	public boolean usesPlayerOwnSkin() {
		return "preset:mini_me".equals(this.companionId);
	}

	public boolean usesCustomSkinTexture() {
		return this.companionId.startsWith("custom:") || this.companionId.startsWith("remote:");
	}

	public int resolveArgbColor() {
		if (this.chroma) {
			float hue = ((System.currentTimeMillis() + 1800L) % 6000L) / 6000.0F;
			return 0xFF000000 | (Color.HSBtoRGB(hue, 0.80F, 1.0F) & 0xFFFFFF);
		}
		return 0xFF000000 | (this.colorRgb & 0xFFFFFF);
	}
}
