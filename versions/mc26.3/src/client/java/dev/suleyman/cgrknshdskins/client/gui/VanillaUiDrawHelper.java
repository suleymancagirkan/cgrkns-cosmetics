package dev.suleyman.cgrknshdskins.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

/**
 * Pure Minecraft vanilla-styled beveled UI primitives (dark translucent recessed slots,
 * classic 1px raised/sunken pixel borders, crisp face+hat UV blitting, and resolution badges).
 */
public final class VanillaUiDrawHelper {
	public static final int COLOR_PANEL_OUTER_BORDER = 0xFF000000;
	public static final int COLOR_PANEL_BG = 0xB8101010;
	public static final int COLOR_SUNKEN_BG = 0xD0070707;
	public static final int COLOR_BEVEL_DARK = 0xFF373737;
	public static final int COLOR_BEVEL_MID = 0xFF5A5A5A;
	public static final int COLOR_BEVEL_LIGHT = 0xFFA0A0A0;
	public static final int COLOR_SELECTION_BORDER = 0xFFFFFFFF;
	public static final int COLOR_HOVER_BORDER = 0xFF8B8B8B;

	public static final int TEXT_WHITE = 0xFFFFFFFF;
	public static final int TEXT_GRAY = 0xFFAAAAAA;
	public static final int TEXT_DARK_GRAY = 0xFF707070;
	public static final int TEXT_YELLOW = 0xFFFFFF55;
	public static final int TEXT_GREEN = 0xFF55FF55;
	public static final int TEXT_RED = 0xFFFF5555;

	private VanillaUiDrawHelper() {
	}

	/**
	 * Draws a classic Minecraft outer raised/framed dark translucent container panel.
	 */
	public static void drawVanillaPanel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		int right = x + width;
		int bottom = y + height;

		// Outer crisp 1px black frame
		graphics.fill(x, y, right, bottom, COLOR_PANEL_OUTER_BORDER);
		// Translucent dark interior
		graphics.fill(x + 1, y + 1, right - 1, bottom - 1, COLOR_PANEL_BG);

		// Subtle vanilla beveled highlight (top/left lighter, bottom/right darker)
		graphics.fill(x + 1, y + 1, right - 1, y + 2, COLOR_BEVEL_MID);
		graphics.fill(x + 1, y + 1, x + 2, bottom - 1, COLOR_BEVEL_MID);
		graphics.fill(x + 1, bottom - 2, right - 1, bottom - 1, 0xFF1F1F1F);
		graphics.fill(right - 2, y + 1, right - 1, bottom - 1, 0xFF1F1F1F);
	}

	/**
	 * Draws a classic Minecraft sunken slot / viewport box (dark top-left shadow, light bottom-right rim).
	 */
	public static void drawSunkenBox(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		int right = x + width;
		int bottom = y + height;

		graphics.fill(x, y, right, bottom, COLOR_SUNKEN_BG);
		// Top & left sunken shadow
		graphics.fill(x, y, right - 1, y + 1, COLOR_BEVEL_DARK);
		graphics.fill(x, y, x + 1, bottom - 1, COLOR_BEVEL_DARK);
		// Bottom & right sunken highlight
		graphics.fill(x + 1, bottom - 1, right, bottom, COLOR_BEVEL_LIGHT);
		graphics.fill(right - 1, y + 1, right, bottom, COLOR_BEVEL_LIGHT);
		// Top-right & bottom-left corner pixel neutralizer (authentic Minecraft slot bevel!)
		graphics.fill(right - 1, y, right, y + 1, COLOR_BEVEL_MID);
		graphics.fill(x, bottom - 1, x + 1, bottom, COLOR_BEVEL_MID);
	}

	/**
	 * Draws a classic beveled pixel badge (e.g. "Max: 2048x2048" or "1024x1024").
	 */
	public static void drawResolutionBadge(GuiGraphicsExtractor graphics, Font font, String label, int rightEdgeX, int y, int resolution) {
		int textWidth = font.width(label);
		int badgeWidth = textWidth + 8;
		int badgeHeight = 12;
		int x = rightEdgeX - badgeWidth;

		graphics.fill(x, y, x + badgeWidth, y + badgeHeight, 0xDD080808);
		graphics.outline(x, y, badgeWidth, badgeHeight, COLOR_BEVEL_MID);
		graphics.text(font, label, x + 4, y + 2, badgeColorForResolution(resolution), true);
	}

	public static int badgeColorForResolution(int width) {
		if (width >= 2048) {
			return 0xFFFF55FF; // Classic Minecraft Light Purple (2048x2048 Ultra HD)
		}
		if (width >= 512) {
			return 0xFFFFAA00; // Classic Minecraft Gold (512..1024 HD)
		}
		if (width >= 128) {
			return 0xFF55FFFF; // Classic Minecraft Aqua (128..256 HD)
		}
		return TEXT_GRAY; // Standard 64x64
	}

	/**
	 * Renders a crisp 2D player face + hat overlay thumbnail using normalized [0..1] UVs,
	 * so every square skin from 64x64 up to 2048x2048 renders at full pixel sharpness.
	 */
	public static void drawSkinFaceThumbnail(GuiGraphicsExtractor graphics, Identifier skinTexture, int x, int y, int size) {
		drawSunkenBox(graphics, x - 1, y - 1, size + 2, size + 2);
		if (skinTexture == null) {
			return;
		}
		// Base face UV: (8..16, 8..16) in 64x64 normalized space
		graphics.blit(skinTexture, x, y, x + size, y + size, 8.0f / 64.0f, 16.0f / 64.0f, 8.0f / 64.0f, 16.0f / 64.0f);
		// Outer hat layer UV: (40..48, 8..16) in 64x64 normalized space
		graphics.blit(skinTexture, x, y, x + size, y + size, 40.0f / 64.0f, 48.0f / 64.0f, 8.0f / 64.0f, 16.0f / 64.0f);
	}

	/**
	 * Renders the front motif (10x16 box at UV 1..11, 1..17 in 64x32 normalized space)
	 * of any official or HD 2:1 cape inside a sunken vanilla showcase pedestal.
	 */
	public static void drawCapeFrontThumbnail(GuiGraphicsExtractor graphics, Identifier capeTexture, int x, int y, int width, int height) {
		drawSunkenBox(graphics, x - 1, y - 1, width + 2, height + 2);
		if (capeTexture == null) {
			return;
		}
		graphics.blit(
				capeTexture,
				x,
				y,
				x + width,
				y + height,
				1.0f / 64.0f,
				11.0f / 64.0f,
				1.0f / 32.0f,
				17.0f / 32.0f
		);
	}
}
