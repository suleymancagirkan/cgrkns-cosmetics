package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

public final class VanillaDraw121 {
	public static final int COLOR_PANEL_BG = 0xCC101010;
	public static final int COLOR_SUNKEN_BG = 0xDD060606;
	public static final int COLOR_BEVEL_LIGHT = 0xFF585858;
	public static final int COLOR_BEVEL_MID = 0xFF343434;
	public static final int COLOR_BEVEL_DARK = 0xFF1A1A1A;
	public static final int COLOR_SELECTION_BORDER = 0xFFE8E8E8;
	public static final int COLOR_HOVER_BORDER = 0xFF8C8C8C;

	public static final int TEXT_WHITE = 0xFFFFFFFF;
	public static final int TEXT_GRAY = 0xFFB8B8B8;
	public static final int TEXT_DARK_GRAY = 0xFF7A7A7A;
	public static final int TEXT_GREEN = 0xFF55FF55;
	public static final int TEXT_YELLOW = 0xFFFFFF55;
	public static final int TEXT_RED = 0xFFFF5555;

	private VanillaDraw121() {
	}

	public static void drawVanillaPanel(GuiGraphics g, int x, int y, int w, int h) {
		int r = x + w;
		int b = y + h;
		g.fill(x + 1, y + 1, r - 1, b - 1, COLOR_PANEL_BG);
		g.fill(x, y, r, y + 1, COLOR_BEVEL_LIGHT);
		g.fill(x, y, x + 1, b, COLOR_BEVEL_LIGHT);
		g.fill(x + 1, b - 1, r, b, COLOR_BEVEL_DARK);
		g.fill(r - 1, y + 1, r, b, COLOR_BEVEL_DARK);
		g.fill(r - 1, y, r, y + 1, COLOR_BEVEL_MID);
		g.fill(x, b - 1, x + 1, b, COLOR_BEVEL_MID);
	}

	public static void drawSunkenBox(GuiGraphics g, int x, int y, int w, int h) {
		int r = x + w;
		int b = y + h;
		g.fill(x + 1, y + 1, r - 1, b - 1, COLOR_SUNKEN_BG);
		g.fill(x, y, r - 1, y + 1, COLOR_BEVEL_DARK);
		g.fill(x, y, x + 1, b - 1, COLOR_BEVEL_DARK);
		g.fill(x + 1, b - 1, r, b, COLOR_BEVEL_LIGHT);
		g.fill(r - 1, y + 1, r, b, COLOR_BEVEL_LIGHT);
		g.fill(r - 1, y, r, y + 1, COLOR_BEVEL_MID);
		g.fill(x, b - 1, x + 1, b, COLOR_BEVEL_MID);
	}

	public static int badgeColorForResolution(int width) {
		if (width >= 2048) return 0xFFFF55FF;
		if (width >= 512) return 0xFFFFAA00;
		if (width >= 128) return 0xFF55FFFF;
		return TEXT_GRAY;
	}

	public static void drawNormalizedBlit(GuiGraphics g, ResourceLocation tex, int x, int y, int w, int h, float u0, float u1, float v0, float v1, int tintArgb) {
		if (tex == null) return;
		int virtualSize = 1024;
		int ru0 = Math.round(u0 * virtualSize);
		int rv0 = Math.round(v0 * virtualSize);
		int rw = Math.max(1, Math.round((u1 - u0) * virtualSize));
		int rh = Math.max(1, Math.round((v1 - v0) * virtualSize));

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		if (tintArgb != 0xFFFFFFFF) {
			float a = ((tintArgb >>> 24) & 0xFF) / 255.0F;
			float r = ((tintArgb >>> 16) & 0xFF) / 255.0F;
			float gr = ((tintArgb >>> 8) & 0xFF) / 255.0F;
			float b = (tintArgb & 0xFF) / 255.0F;
			g.setColor(r, gr, b, a);
			g.blit(tex, x, y, w, h, (float) ru0, (float) rv0, rw, rh, virtualSize, virtualSize);
			g.setColor(1.0F, 1.0F, 1.0F, 1.0F);
		} else {
			g.blit(tex, x, y, w, h, (float) ru0, (float) rv0, rw, rh, virtualSize, virtualSize);
		}
	}

	public static void drawSkinFaceThumbnail(GuiGraphics g, ResourceLocation skinTex, int x, int y, int size) {
		drawSunkenBox(g, x - 1, y - 1, size + 2, size + 2);
		if (skinTex == null) return;
		drawNormalizedBlit(g, skinTex, x, y, size, size, 8.0F / 64.0F, 16.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, 0xFFFFFFFF);
		drawNormalizedBlit(g, skinTex, x, y, size, size, 40.0F / 64.0F, 48.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, 0xFFFFFFFF);
	}

	public static void drawInlineChatHead(GuiGraphics g, ResourceLocation skinTex, int x, int y, int size, int tintArgb) {
		drawNormalizedBlit(g, skinTex, x, y, size, size, 8.0F / 64.0F, 16.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, tintArgb);
		drawNormalizedBlit(g, skinTex, x, y, size, size, 40.0F / 64.0F, 48.0F / 64.0F, 8.0F / 64.0F, 16.0F / 64.0F, tintArgb);
	}

	public static void drawCapeFrontThumbnail(GuiGraphics g, ResourceLocation capeTex, int x, int y, int w, int h) {
		drawSunkenBox(g, x - 1, y - 1, w + 2, h + 2);
		if (capeTex == null) return;
		drawNormalizedBlit(g, capeTex, x, y, w, h, 1.0F / 64.0F, 11.0F / 64.0F, 1.0F / 32.0F, 17.0F / 32.0F, 0xFFFFFFFF);
	}
}
