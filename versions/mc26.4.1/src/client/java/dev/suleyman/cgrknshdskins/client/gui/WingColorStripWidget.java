package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Vanilla-beveled 10-swatch color & live RGB Chroma selector strip for 3D Cosmetic Wings.
 */
public final class WingColorStripWidget extends AbstractWidget {
	private static final int[] SWATCH_COLORS = {
			0x38B8FF, // Ice Blue
			0xFFFFFF, // Pure White / Original
			0xFFC845, // Royal Gold
			0xEE2B3B, // Crimson Flame
			0xFF7E29, // Phoenix Orange
			0x2EE6A8, // Emerald Mint
			0xA84CFF, // Ender Purple
			0xFF7EB6, // Sakura Pink
			0x3C445C  // Obsidian Night
	};
	private static final int TOTAL_SLOTS = SWATCH_COLORS.length + 1; // +1 for RGB Chroma slot

	private final Font font;
	private final Runnable onColorChanged;

	public WingColorStripWidget(int x, int y, int width, int height, Font font, Runnable onColorChanged) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.onColorChanged = onColorChanged;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		if (!isVisible()) {
			return;
		}
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		Component label = Component.translatable("gui.cgrknshdskins.wings.color_label");
		int labelW = this.font.width(label) + 6;
		graphics.text(this.font, label, x + 1, y + (h - 8) / 2, VanillaUiDrawHelper.TEXT_GRAY, true);

		int stripX = x + labelW;
		int stripW = Math.max(60, w - labelW);
		int gap = 2;
		int boxW = Math.max(10, (stripW - gap * (TOTAL_SLOTS - 1)) / TOTAL_SLOTS);
		int boxH = h - 2;
		int boxY = y + 1;

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		int activeRgb = cfg.getWingColorRgb();
		boolean activeChroma = cfg.isWingChroma();
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		for (int i = 0; i < TOTAL_SLOTS; i++) {
			int bx = stripX + i * (boxW + gap);
			boolean isChromaSlot = (i == SWATCH_COLORS.length);
			boolean selected = isChromaSlot ? activeChroma : (!activeChroma && activeRgb == SWATCH_COLORS[i]);
			boolean hovered = mouseX >= bx && mouseX < bx + boxW && mouseY >= boxY && mouseY < boxY + boxH;

			int border = selected
					? 0xFFFFFFFF
					: (hovered ? VanillaUiDrawHelper.COLOR_HOVER_BORDER : VanillaUiDrawHelper.COLOR_BEVEL_DARK);
			graphics.fill(bx - 1, boxY - 1, bx + boxW + 1, boxY + boxH + 1, 0xFF050505);

			if (isChromaSlot) {
				int q1 = Math.max(1, boxW / 4);
				int q2 = Math.max(2, (boxW * 2) / 4);
				int q3 = Math.max(3, (boxW * 3) / 4);
				graphics.fill(bx, boxY, bx + q1, boxY + boxH, 0xFFFF3B5C);
				graphics.fill(bx + q1, boxY, bx + q2, boxY + boxH, 0xFFFFC83B);
				graphics.fill(bx + q2, boxY, bx + q3, boxY + boxH, 0xFF2EE68A);
				graphics.fill(bx + q3, boxY, bx + boxW, boxY + boxH, 0xFF38B8FF);
				graphics.centeredText(this.font, "✦", bx + boxW / 2, boxY + (boxH - 8) / 2, 0xFFFFFFFF);
			} else {
				int col = 0xFF000000 | SWATCH_COLORS[i];
				graphics.fill(bx, boxY, bx + boxW, boxY + boxH, col);
				// Subtle top inner highlight bevel
				graphics.fill(bx, boxY, bx + boxW, boxY + 1, 0x44FFFFFF);
			}

			graphics.outline(bx - 1, boxY - 1, boxW + 2, boxH + 2, border);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!isVisible() || !isActive() || !event.isLeftMouse() || !isMouseOver(event.x(), event.y())) {
			return false;
		}
		Component label = Component.translatable("gui.cgrknshdskins.wings.color_label");
		int labelW = this.font.width(label) + 6;
		int stripX = getX() + labelW;
		int stripW = Math.max(60, getWidth() - labelW);
		int gap = 2;
		int boxW = Math.max(10, (stripW - gap * (TOTAL_SLOTS - 1)) / TOTAL_SLOTS);
		int boxH = getHeight() - 2;
		int boxY = getY() + 1;

		for (int i = 0; i < TOTAL_SLOTS; i++) {
			int bx = stripX + i * (boxW + gap);
			if (event.x() >= bx - 1 && event.x() <= bx + boxW + 1 && event.y() >= boxY - 1 && event.y() <= boxY + boxH + 1) {
				ModConfig cfg = ConfigManager.getInstance().getConfig();
				if (i == SWATCH_COLORS.length) {
					cfg.setWingChroma(true);
				} else {
					cfg.setWingChroma(false);
					cfg.setWingColorRgb(SWATCH_COLORS[i]);
				}
				ConfigManager.getInstance().save();
				CloudflareSyncManager.getInstance().notifyLocalCosmeticsChanged();
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				if (this.onColorChanged != null) {
					this.onColorChanged.run();
				}
				return true;
			}
		}
		return false;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
