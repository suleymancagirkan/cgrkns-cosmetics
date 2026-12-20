package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Vanilla-styled scrollable HD skin list with crisp 2D face+hat thumbnails,
 * active badge indicator, resolution badges (64x64 .. 2048x2048), hover/selection borders,
 * draggable scrollbar, and double-click to apply.
 */
public final class SkinListWidget extends AbstractWidget {
	private static final int ROW_HEIGHT = 34;
	private static final int ROW_GAP = 2;
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int PADDING = 4;

	private final Font font;
	private final Consumer<SkinEntry> onSelectionChanged;
	private final Consumer<SkinEntry> onDoubleClickApply;

	private final List<SkinEntry> entries = new ArrayList<>();
	private int selectedIndex = -1;
	private double scrollAmount = 0.0;
	private boolean draggingScrollbar = false;

	public SkinListWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			Consumer<SkinEntry> onSelectionChanged,
			Consumer<SkinEntry> onDoubleClickApply
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.onSelectionChanged = onSelectionChanged;
		this.onDoubleClickApply = onDoubleClickApply;
	}

	public void setEntries(List<SkinEntry> newEntries, String preferredFileName) {
		String previousSelectedName = preferredFileName;
		if ((previousSelectedName == null || previousSelectedName.isEmpty()) && getSelectedEntry() != null) {
			previousSelectedName = getSelectedEntry().fileName();
		}

		this.entries.clear();
		if (newEntries != null) {
			this.entries.addAll(newEntries);
		}

		this.selectedIndex = -1;
		if (previousSelectedName != null && !previousSelectedName.isEmpty()) {
			for (int i = 0; i < this.entries.size(); i++) {
				if (this.entries.get(i).fileName().equals(previousSelectedName)) {
					this.selectedIndex = i;
					break;
				}
			}
		}
		if (this.selectedIndex < 0 && !this.entries.isEmpty()) {
			this.selectedIndex = 0;
		}

		clampScroll();
		ensureSelectedVisible();
		notifySelection();
	}

	public SkinEntry getSelectedEntry() {
		if (this.selectedIndex >= 0 && this.selectedIndex < this.entries.size()) {
			return this.entries.get(this.selectedIndex);
		}
		return null;
	}

	public int getEntryCount() {
		return this.entries.size();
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

		VanillaUiDrawHelper.drawSunkenBox(graphics, x, y, w, h);

		if (this.entries.isEmpty()) {
			Component emptyTitle = Component.translatable("gui.cgrknshdskins.skins.empty_title");
			Component emptySub = Component.translatable("gui.cgrknshdskins.skins.empty_hint");
			int centerY = y + h / 2 - 10;
			graphics.centeredText(this.font, emptyTitle, x + w / 2, centerY, VanillaUiDrawHelper.TEXT_GRAY);
			graphics.centeredText(this.font, emptySub, x + w / 2, centerY + 12, VanillaUiDrawHelper.TEXT_DARK_GRAY);
			return;
		}

		int maxScroll = getMaxScroll();
		boolean hasScrollbar = maxScroll > 0;
		int contentLeft = x + PADDING;
		int contentRight = x + w - PADDING - (hasScrollbar ? SCROLLBAR_WIDTH + 4 : 0);
		int innerTop = y + 2;
		int innerBottom = y + h - 2;

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		String activeFile = cfg.isSkinOverrideEnabled() ? cfg.getSelectedSkinFile() : "";

		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		boolean mouseInsideViewport = mouseX >= x + 1 && mouseX < x + w - 1 && mouseY >= innerTop && mouseY < innerBottom;

		graphics.enableScissor(x + 1, innerTop, x + w - 1, innerBottom);
		for (int i = 0; i < this.entries.size(); i++) {
			int rowTop = innerTop + PADDING - 2 + i * (ROW_HEIGHT + ROW_GAP) - (int) this.scrollAmount;
			int rowBottom = rowTop + ROW_HEIGHT;
			if (rowBottom < innerTop || rowTop > innerBottom) {
				continue;
			}

			SkinEntry entry = this.entries.get(i);
			boolean isSelected = (i == this.selectedIndex);
			boolean isEquipped = entry.fileName().equals(activeFile);
			boolean isRowHovered = mouseInsideViewport
					&& mouseX >= contentLeft
					&& mouseX < contentRight
					&& mouseY >= rowTop
					&& mouseY < rowBottom;

			int rowWidth = contentRight - contentLeft;
			int rowBg = isSelected ? 0xCC242424 : (isRowHovered ? 0xAA1B1B1B : 0x88121212);
			graphics.fill(contentLeft, rowTop, contentRight, rowBottom, rowBg);

			int borderColor = isSelected
					? VanillaUiDrawHelper.COLOR_SELECTION_BORDER
					: (isRowHovered ? VanillaUiDrawHelper.COLOR_HOVER_BORDER : VanillaUiDrawHelper.COLOR_BEVEL_DARK);
			graphics.outline(contentLeft, rowTop, rowWidth, ROW_HEIGHT, borderColor);

			// 24x24 2D face + hat thumbnail inside sunken 26x26 frame
			Identifier previewTex = HdSkinManager.getInstance().getOrLoadPreviewTexture(entry).orElse(null);
			int iconX = contentLeft + 5;
			int iconY = rowTop + (ROW_HEIGHT - 24) / 2;
			VanillaUiDrawHelper.drawSkinFaceThumbnail(graphics, previewTex, iconX, iconY, 24);

			// Right-aligned resolution badge (e.g. "1024x1024")
			String badgeLabel = entry.resolutionBadge();
			int badgeRightX = contentRight - 6;
			int badgeY = rowTop + (ROW_HEIGHT - 12) / 2;
			VanillaUiDrawHelper.drawResolutionBadge(graphics, this.font, badgeLabel, badgeRightX, badgeY, entry.width());

			int badgeReservedWidth = this.font.width(badgeLabel) + 16;
			int textLeft = iconX + 30;
			int maxTextWidth = Math.max(24, (contentRight - badgeReservedWidth) - textLeft);

			String shownName = this.font.plainSubstrByWidth(entry.displayName(), maxTextWidth);
			graphics.text(this.font, shownName, textLeft, rowTop + 6, VanillaUiDrawHelper.TEXT_WHITE, true);

			if (isEquipped) {
				Component equippedTag = Component.translatable("gui.cgrknshdskins.skins.equipped");
				graphics.text(this.font, equippedTag, textLeft, rowTop + 19, VanillaUiDrawHelper.TEXT_GREEN, true);
			} else {
				String fileHint = this.font.plainSubstrByWidth(entry.fileName(), maxTextWidth);
				graphics.text(this.font, fileHint, textLeft, rowTop + 19, VanillaUiDrawHelper.TEXT_DARK_GRAY, false);
			}
		}
		graphics.disableScissor();

		if (hasScrollbar) {
			drawScrollbar(graphics, x + w - PADDING - SCROLLBAR_WIDTH, innerTop + 2, SCROLLBAR_WIDTH, (innerBottom - innerTop) - 4, maxScroll);
		}
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int barX, int barY, int barW, int barH, int maxScroll) {
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF000000);
		int contentHeight = getContentHeight();
		int thumbHeight = Math.max(18, (int) ((float) (barH * barH) / Math.max(1, contentHeight)));
		thumbHeight = Math.min(barH, thumbHeight);
		int thumbY = barY + (int) ((this.scrollAmount / maxScroll) * (barH - thumbHeight));

		// Classic vanilla 2-tone beveled scrollbar thumb
		graphics.fill(barX, thumbY, barX + barW, thumbY + thumbHeight, 0xFF808080);
		graphics.fill(barX, thumbY, barX + barW - 1, thumbY + thumbHeight - 1, 0xFFC0C0C0);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!isVisible() || !isActive() || !event.isLeftMouse() || !isMouseOver(event.x(), event.y())) {
			return false;
		}

		int maxScroll = getMaxScroll();
		int barX = getX() + getWidth() - PADDING - SCROLLBAR_WIDTH;
		if (maxScroll > 0 && event.x() >= barX && event.x() <= barX + SCROLLBAR_WIDTH + 2) {
			this.draggingScrollbar = true;
			updateScrollFromMouseY(event.y());
			return true;
		}

		int innerTop = getY() + 2;
		int clickedRelativeY = (int) (event.y() - (innerTop + PADDING - 2) + this.scrollAmount);
		if (clickedRelativeY >= 0) {
			int stride = ROW_HEIGHT + ROW_GAP;
			int idx = clickedRelativeY / stride;
			int offsetInRow = clickedRelativeY % stride;
			if (idx >= 0 && idx < this.entries.size() && offsetInRow < ROW_HEIGHT) {
				setFocused(true);
				boolean changed = (this.selectedIndex != idx);
				this.selectedIndex = idx;
				if (changed) {
					playButtonClickSound(Minecraft.getInstance().getSoundManager());
					notifySelection();
				}
				if (doubleClick && this.onDoubleClickApply != null) {
					playButtonClickSound(Minecraft.getInstance().getSoundManager());
					this.onDoubleClickApply.accept(this.entries.get(idx));
				}
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		this.draggingScrollbar = false;
		return super.mouseReleased(event);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.draggingScrollbar && isVisible()) {
			updateScrollFromMouseY(event.y());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!isVisible() || !isMouseOver(mouseX, mouseY) || this.entries.isEmpty()) {
			return false;
		}
		this.scrollAmount -= scrollY * (ROW_HEIGHT * 0.65);
		clampScroll();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!isVisible() || this.entries.isEmpty()) {
			return false;
		}
		if (event.key() == InputConstants.KEY_UP) {
			if (this.selectedIndex > 0) {
				this.selectedIndex--;
				ensureSelectedVisible();
				notifySelection();
			}
			return true;
		}
		if (event.key() == InputConstants.KEY_DOWN) {
			if (this.selectedIndex < this.entries.size() - 1) {
				this.selectedIndex++;
				ensureSelectedVisible();
				notifySelection();
			}
			return true;
		}
		if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			SkinEntry selected = getSelectedEntry();
			if (selected != null && this.onDoubleClickApply != null) {
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				this.onDoubleClickApply.accept(selected);
				return true;
			}
		}
		return false;
	}

	private void updateScrollFromMouseY(double mouseY) {
		int maxScroll = getMaxScroll();
		if (maxScroll <= 0) {
			return;
		}
		int barTop = getY() + 4;
		int barHeight = Math.max(1, getHeight() - 8);
		double ratio = Math.clamp((mouseY - barTop) / (double) barHeight, 0.0, 1.0);
		this.scrollAmount = ratio * maxScroll;
		clampScroll();
	}

	private int getContentHeight() {
		if (this.entries.isEmpty()) {
			return 0;
		}
		return PADDING * 2 + this.entries.size() * ROW_HEIGHT + Math.max(0, this.entries.size() - 1) * ROW_GAP;
	}

	private int getViewportHeight() {
		return Math.max(1, getHeight() - 4);
	}

	private int getMaxScroll() {
		return Math.max(0, getContentHeight() - getViewportHeight());
	}

	private void clampScroll() {
		this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, (double) getMaxScroll());
	}

	private void ensureSelectedVisible() {
		if (this.selectedIndex < 0 || this.selectedIndex >= this.entries.size()) {
			return;
		}
		int rowTop = PADDING + this.selectedIndex * (ROW_HEIGHT + ROW_GAP);
		int rowBottom = rowTop + ROW_HEIGHT + PADDING;
		int viewH = getViewportHeight();
		if (rowTop < this.scrollAmount) {
			this.scrollAmount = rowTop;
		} else if (rowBottom > this.scrollAmount + viewH) {
			this.scrollAmount = rowBottom - viewH;
		}
		clampScroll();
	}

	private void notifySelection() {
		if (this.onSelectionChanged != null) {
			this.onSelectionChanged.accept(getSelectedEntry());
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
