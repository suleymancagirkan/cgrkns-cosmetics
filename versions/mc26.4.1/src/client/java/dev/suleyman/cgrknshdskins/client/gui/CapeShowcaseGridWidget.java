package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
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
import java.util.Optional;
import java.util.function.Consumer;

/**
 * NameMC-inspired vanilla-styled multi-column Cape Showcase Grid.
 * Displays each cape's iconic 10x16 front emblem banner, title, era/HD resolution badge,
 * and equipped status, while streaming uncached official Mojang capes in the background.
 */
public final class CapeShowcaseGridWidget extends AbstractWidget {
	private static final int CARD_HEIGHT = 64;
	private static final int CARD_GAP = 4;
	private static final int PADDING = 4;
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int MIN_CARD_WIDTH = 74;

	private final Font font;
	private final Consumer<CapeEntry> onSelectionChanged;
	private final Consumer<CapeEntry> onDoubleClickEquip;

	private final List<CapeEntry> entries = new ArrayList<>();
	private int selectedIndex = -1;
	private double scrollAmount = 0.0;
	private boolean draggingScrollbar = false;

	public CapeShowcaseGridWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			Consumer<CapeEntry> onSelectionChanged,
			Consumer<CapeEntry> onDoubleClickEquip
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.onSelectionChanged = onSelectionChanged;
		this.onDoubleClickEquip = onDoubleClickEquip;
	}

	public void setEntries(List<CapeEntry> newEntries, String preferredId) {
		String wantedId = preferredId;
		if ((wantedId == null || wantedId.isEmpty()) && getSelectedEntry() != null) {
			wantedId = getSelectedEntry().id();
		}

		this.entries.clear();
		if (newEntries != null) {
			this.entries.addAll(newEntries);
		}

		this.selectedIndex = -1;
		if (wantedId != null && !wantedId.isEmpty()) {
			for (int i = 0; i < this.entries.size(); i++) {
				if (this.entries.get(i).id().equals(wantedId)) {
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

	public CapeEntry getSelectedEntry() {
		if (this.selectedIndex >= 0 && this.selectedIndex < this.entries.size()) {
			return this.entries.get(this.selectedIndex);
		}
		return null;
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
			Component emptyTitle = Component.translatable("gui.cgrknshdskins.capes.empty_title");
			Component emptyHint = Component.translatable("gui.cgrknshdskins.capes.empty_hint");
			int cy = y + h / 2 - 10;
			graphics.centeredText(this.font, emptyTitle, x + w / 2, cy, VanillaUiDrawHelper.TEXT_GRAY);
			graphics.centeredText(this.font, emptyHint, x + w / 2, cy + 12, VanillaUiDrawHelper.TEXT_DARK_GRAY);
			return;
		}

		int cols = computeColumns();
		int maxScroll = getMaxScroll(cols);
		boolean hasScrollbar = maxScroll > 0;
		int gridLeft = x + PADDING;
		int gridRight = x + w - PADDING - (hasScrollbar ? SCROLLBAR_WIDTH + 4 : 0);
		int gridWidth = Math.max(40, gridRight - gridLeft);
		int cardWidth = (gridWidth - (cols - 1) * CARD_GAP) / cols;

		int innerTop = y + 2;
		int innerBottom = y + h - 2;
		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();
		boolean mouseInViewport = mouseX >= x + 1 && mouseX < x + w - 1 && mouseY >= innerTop && mouseY < innerBottom;

		String equippedCapeId = ConfigManager.getInstance().getConfig().getSelectedCapeId();
		CapeManager capeManager = CapeManager.getInstance();

		graphics.enableScissor(x + 1, innerTop, x + w - 1, innerBottom);
		for (int i = 0; i < this.entries.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			int cardX = gridLeft + col * (cardWidth + CARD_GAP);
			int cardY = innerTop + PADDING - 2 + row * (CARD_HEIGHT + CARD_GAP) - (int) this.scrollAmount;
			int cardBottom = cardY + CARD_HEIGHT;

			if (cardBottom < innerTop || cardY > innerBottom) {
				continue;
			}

			CapeEntry entry = this.entries.get(i);
			boolean isSelected = (i == this.selectedIndex);
			boolean isEquipped = entry.id().equals(equippedCapeId);
			boolean isHovered = mouseInViewport
					&& mouseX >= cardX && mouseX < cardX + cardWidth
					&& mouseY >= cardY && mouseY < cardBottom;

			int cardBg = isSelected ? 0xD0262626 : (isHovered ? 0xB01C1C1C : 0x90121212);
			graphics.fill(cardX, cardY, cardX + cardWidth, cardBottom, cardBg);

			int borderColor = isEquipped && !isSelected
					? VanillaUiDrawHelper.TEXT_GREEN
					: (isSelected
					? VanillaUiDrawHelper.COLOR_SELECTION_BORDER
					: (isHovered ? VanillaUiDrawHelper.COLOR_HOVER_BORDER : VanillaUiDrawHelper.COLOR_BEVEL_DARK));
			graphics.outline(cardX, cardY, cardWidth, CARD_HEIGHT, borderColor);

			// Iconic 20x32 (10:16) Cape Front Emblem Box centered in top portion of card
			int bannerW = 20;
			int bannerH = 32;
			int bannerX = cardX + (cardWidth - bannerW) / 2;
			int bannerY = cardY + 5;

			Optional<Identifier> texOpt = capeManager.getOrRequestPreviewTexture(entry);
			VanillaUiDrawHelper.drawCapeFrontThumbnail(graphics, texOpt.orElse(null), bannerX, bannerY, bannerW, bannerH);

			if (texOpt.isEmpty()) {
				String stateGlyph = capeManager.hasDownloadFailed(entry) ? "!" : "..";
				int glyphColor = capeManager.hasDownloadFailed(entry) ? VanillaUiDrawHelper.TEXT_RED : VanillaUiDrawHelper.TEXT_DARK_GRAY;
				graphics.centeredText(this.font, stateGlyph, bannerX + bannerW / 2, bannerY + 12, glyphColor);
			}

			// Top-left active dot when equipped
			if (isEquipped) {
				graphics.text(this.font, "●", cardX + 4, cardY + 3, VanillaUiDrawHelper.TEXT_GREEN, true);
			}

			// Cape title & era/HD badge below banner
			String clippedTitle = this.font.plainSubstrByWidth(entry.displayName(), Math.max(20, cardWidth - 6));
			graphics.centeredText(this.font, clippedTitle, cardX + cardWidth / 2, cardY + 41, VanillaUiDrawHelper.TEXT_WHITE);

			String subBadge = entry.effectiveBadge();
			int subColor = entry.official() ? VanillaUiDrawHelper.TEXT_YELLOW : VanillaUiDrawHelper.badgeColorForResolution(entry.width());
			String clippedSub = this.font.plainSubstrByWidth(subBadge, Math.max(20, cardWidth - 6));
			graphics.centeredText(this.font, clippedSub, cardX + cardWidth / 2, cardY + 52, subColor);
		}
		graphics.disableScissor();

		if (hasScrollbar) {
			drawScrollbar(graphics, x + w - PADDING - SCROLLBAR_WIDTH, innerTop + 2, SCROLLBAR_WIDTH, (innerBottom - innerTop) - 4, cols, maxScroll);
		}
	}

	private void drawScrollbar(GuiGraphicsExtractor graphics, int barX, int barY, int barW, int barH, int cols, int maxScroll) {
		graphics.fill(barX, barY, barX + barW, barY + barH, 0xFF000000);
		int contentH = getContentHeight(cols);
		int thumbH = Math.clamp((int) ((float) (barH * barH) / Math.max(1, contentH)), 18, barH);
		int thumbY = barY + (int) ((this.scrollAmount / maxScroll) * (barH - thumbH));

		graphics.fill(barX, thumbY, barX + barW, thumbY + thumbH, 0xFF808080);
		graphics.fill(barX, thumbY, barX + barW - 1, thumbY + thumbH - 1, 0xFFC0C0C0);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!isVisible() || !isActive() || !event.isLeftMouse() || !isMouseOver(event.x(), event.y())) {
			return false;
		}

		int cols = computeColumns();
		int maxScroll = getMaxScroll(cols);
		int barX = getX() + getWidth() - PADDING - SCROLLBAR_WIDTH;
		if (maxScroll > 0 && event.x() >= barX && event.x() <= barX + SCROLLBAR_WIDTH + 2) {
			this.draggingScrollbar = true;
			updateScrollFromMouseY(event.y(), cols);
			return true;
		}

		boolean hasScrollbar = maxScroll > 0;
		int gridLeft = getX() + PADDING;
		int gridRight = getX() + getWidth() - PADDING - (hasScrollbar ? SCROLLBAR_WIDTH + 4 : 0);
		int gridWidth = Math.max(40, gridRight - gridLeft);
		int cardWidth = (gridWidth - (cols - 1) * CARD_GAP) / cols;

		int relX = (int) (event.x() - gridLeft);
		int relY = (int) (event.y() - (getY() + 2 + PADDING - 2) + this.scrollAmount);
		if (relX < 0 || relY < 0) {
			return false;
		}

		int colStride = cardWidth + CARD_GAP;
		int rowStride = CARD_HEIGHT + CARD_GAP;
		int col = relX / colStride;
		int row = relY / rowStride;
		if (col >= cols || (relX % colStride) >= cardWidth || (relY % rowStride) >= CARD_HEIGHT) {
			return false;
		}

		int idx = row * cols + col;
		if (idx >= 0 && idx < this.entries.size()) {
			setFocused(true);
			boolean changed = (this.selectedIndex != idx);
			this.selectedIndex = idx;
			if (changed) {
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				notifySelection();
			}
			if (doubleClick && this.onDoubleClickEquip != null) {
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				this.onDoubleClickEquip.accept(this.entries.get(idx));
			}
			return true;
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
			updateScrollFromMouseY(event.y(), computeColumns());
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!isVisible() || !isMouseOver(mouseX, mouseY) || this.entries.isEmpty()) {
			return false;
		}
		this.scrollAmount -= scrollY * (CARD_HEIGHT * 0.65);
		clampScroll();
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!isVisible() || this.entries.isEmpty()) {
			return false;
		}
		int cols = computeColumns();
		int next = this.selectedIndex;
		if (event.key() == InputConstants.KEY_LEFT && next > 0) {
			next--;
		} else if (event.key() == InputConstants.KEY_RIGHT && next < this.entries.size() - 1) {
			next++;
		} else if (event.key() == InputConstants.KEY_UP && next - cols >= 0) {
			next -= cols;
		} else if (event.key() == InputConstants.KEY_DOWN && next + cols < this.entries.size()) {
			next += cols;
		} else if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
			CapeEntry selected = getSelectedEntry();
			if (selected != null && this.onDoubleClickEquip != null) {
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				this.onDoubleClickEquip.accept(selected);
				return true;
			}
			return false;
		} else {
			return false;
		}

		if (next != this.selectedIndex) {
			this.selectedIndex = next;
			ensureSelectedVisible();
			notifySelection();
		}
		return true;
	}

	private int computeColumns() {
		int available = Math.max(80, getWidth() - PADDING * 2 - SCROLLBAR_WIDTH - 4);
		return Math.clamp(available / (MIN_CARD_WIDTH + CARD_GAP), 2, 4);
	}

	private void updateScrollFromMouseY(double mouseY, int cols) {
		int maxScroll = getMaxScroll(cols);
		if (maxScroll <= 0) {
			return;
		}
		int barTop = getY() + 4;
		int barHeight = Math.max(1, getHeight() - 8);
		double ratio = Math.clamp((mouseY - barTop) / (double) barHeight, 0.0, 1.0);
		this.scrollAmount = ratio * maxScroll;
		clampScroll();
	}

	private int getContentHeight(int cols) {
		if (this.entries.isEmpty()) {
			return 0;
		}
		int rows = (this.entries.size() + cols - 1) / cols;
		return PADDING * 2 + rows * CARD_HEIGHT + Math.max(0, rows - 1) * CARD_GAP;
	}

	private int getViewportHeight() {
		return Math.max(1, getHeight() - 4);
	}

	private int getMaxScroll(int cols) {
		return Math.max(0, getContentHeight(cols) - getViewportHeight());
	}

	private void clampScroll() {
		this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, (double) getMaxScroll(computeColumns()));
	}

	private void ensureSelectedVisible() {
		if (this.selectedIndex < 0 || this.selectedIndex >= this.entries.size()) {
			return;
		}
		int cols = computeColumns();
		int row = this.selectedIndex / cols;
		int rowTop = PADDING + row * (CARD_HEIGHT + CARD_GAP);
		int rowBottom = rowTop + CARD_HEIGHT + PADDING;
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
