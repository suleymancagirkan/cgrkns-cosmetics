package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.wing.WingEntry;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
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
 * Vanilla-styled multi-column 3D Cosmetic Wings showcase grid.
 * Displays each preset or custom PNG wing thumbnail, name, source/resolution badge, and equipped dot.
 */
public final class WingShowcaseGridWidget extends AbstractWidget {
	private static final int CARD_HEIGHT = 64;
	private static final int CARD_GAP = 4;
	private static final int PADDING = 4;
	private static final int SCROLLBAR_WIDTH = 6;
	private static final int MIN_CARD_WIDTH = 74;

	private final Font font;
	private final Consumer<WingEntry> onSelectionChanged;
	private final Consumer<WingEntry> onDoubleClickEquip;

	private final List<WingEntry> entries = new ArrayList<>();
	private int selectedIndex = -1;
	private double scrollAmount = 0.0;
	private boolean draggingScrollbar = false;

	public WingShowcaseGridWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			Consumer<WingEntry> onSelectionChanged,
			Consumer<WingEntry> onDoubleClickEquip
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.onSelectionChanged = onSelectionChanged;
		this.onDoubleClickEquip = onDoubleClickEquip;
	}

	public void setEntries(List<WingEntry> newEntries, String preferredId) {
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

	public WingEntry getSelectedEntry() {
		if (this.selectedIndex >= 0 && this.selectedIndex < this.entries.size()) {
			return this.entries.get(this.selectedIndex);
		}
		return null;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		if (!this.visible) {
			return;
		}

		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		VanillaUiDrawHelper.drawSunkenBox(graphics, x, y, w, h);

		if (this.entries.isEmpty()) {
			Component emptyTitle = Component.translatable("gui.cgrknshdskins.wings.empty_title");
			Component emptyHint = Component.translatable("gui.cgrknshdskins.wings.empty_hint");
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
		boolean mouseInViewport = mouseX >= x + 1 && mouseX < x + w - 1 && mouseY >= innerTop && mouseY < innerBottom;

		String equippedWingId = ConfigManager.getInstance().getConfig().getSelectedWingId();
		WingManager wingManager = WingManager.getInstance();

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

			WingEntry entry = this.entries.get(i);
			boolean isSelected = (i == this.selectedIndex);
			boolean isEquipped = entry.id().equals(equippedWingId);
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

			int iconW = 38;
			int iconH = 28;
			int iconX = cardX + (cardWidth - iconW) / 2;
			int iconY = cardY + 6;
			VanillaUiDrawHelper.drawSunkenBox(graphics, iconX - 1, iconY - 1, iconW + 2, iconH + 2);
			Identifier texId = wingManager.resolveWingTexture(entry.id());
			int liveTint = ConfigManager.getInstance().getConfig().buildLocalWingSettings().resolveArgbColor();
			if (texId != null) {
				if (entry.isPreset()) {
					graphics.blit(RenderPipelines.GUI_TEXTURED, texId, iconX, iconY, 0.0f, 6.0f, iconW, iconH, 48, 36, 64, 64, liveTint);
				} else {
					graphics.blit(RenderPipelines.GUI_TEXTURED, texId, iconX, iconY, 0.0f, 0.0f, iconW, iconH, entry.width(), entry.height(), entry.width(), entry.height(), liveTint);
				}
			}

			if (isEquipped) {
				graphics.text(this.font, "●", cardX + 4, cardY + 3, VanillaUiDrawHelper.TEXT_GREEN, true);
			}

			String clippedTitle = this.font.plainSubstrByWidth(entry.displayName(), Math.max(20, cardWidth - 6));
			graphics.centeredText(this.font, clippedTitle, cardX + cardWidth / 2, cardY + 41, VanillaUiDrawHelper.TEXT_WHITE);

			Component subBadge = entry.isPreset()
					? switch (entry.style()) {
						case SCULPTED_DRAGON -> Component.translatable("gui.cgrknshdskins.wings.badge.dragon");
						case SCULPTED_VOXEL -> Component.translatable("gui.cgrknshdskins.wings.badge.voxel");
						case SCULPTED_CRYSTAL -> Component.translatable("gui.cgrknshdskins.wings.badge.crystal");
						case PIXEL_FEATHER -> Component.translatable("gui.cgrknshdskins.wings.badge.pixel");
					}
					: Component.literal(entry.width() + "x" + entry.height());
			int subColor = entry.isPreset()
					? liveTint
					: VanillaUiDrawHelper.badgeColorForResolution(entry.width());
			String clippedSub = this.font.plainSubstrByWidth(subBadge.getString(), Math.max(20, cardWidth - 6));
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
		if (!this.visible || !isActive() || event.button() != 0 || !isMouseOver(event.x(), event.y())) {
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
			} else if (doubleClick && this.onDoubleClickEquip != null) {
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
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (this.draggingScrollbar) {
			updateScrollFromMouseY(event.y(), computeColumns());
		}
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!this.visible || !isMouseOver(mouseX, mouseY)) {
			return false;
		}
		this.scrollAmount = Math.clamp(this.scrollAmount - scrollY * 24.0, 0.0, getMaxScroll(computeColumns()));
		return true;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (!this.visible || !isFocused() || this.entries.isEmpty()) {
			return false;
		}
		int cols = computeColumns();
		int next = switch (event.key()) {
			case InputConstants.KEY_LEFT -> Math.max(0, this.selectedIndex - 1);
			case InputConstants.KEY_RIGHT -> Math.min(this.entries.size() - 1, this.selectedIndex + 1);
			case InputConstants.KEY_UP -> Math.max(0, this.selectedIndex - cols);
			case InputConstants.KEY_DOWN -> Math.min(this.entries.size() - 1, this.selectedIndex + cols);
			default -> -1;
		};
		if (next >= 0 && next != this.selectedIndex) {
			this.selectedIndex = next;
			ensureSelectedVisible();
			notifySelection();
			return true;
		}
		if ((event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_SPACE) && getSelectedEntry() != null && this.onDoubleClickEquip != null) {
			this.onDoubleClickEquip.accept(getSelectedEntry());
			return true;
		}
		return false;
	}

	private int computeColumns() {
		int usable = Math.max(80, getWidth() - PADDING * 2 - SCROLLBAR_WIDTH - 4);
		return Math.max(1, (usable + CARD_GAP) / (MIN_CARD_WIDTH + CARD_GAP));
	}

	private int getContentHeight(int cols) {
		int rows = (this.entries.size() + cols - 1) / cols;
		return PADDING * 2 + rows * CARD_HEIGHT + Math.max(0, rows - 1) * CARD_GAP;
	}

	private int getMaxScroll(int cols) {
		int viewportH = Math.max(1, getHeight() - 4);
		return Math.max(0, getContentHeight(cols) - viewportH);
	}

	private void clampScroll() {
		this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, getMaxScroll(computeColumns()));
	}

	private void ensureSelectedVisible() {
		if (this.selectedIndex < 0) {
			return;
		}
		int cols = computeColumns();
		int row = this.selectedIndex / cols;
		int top = PADDING + row * (CARD_HEIGHT + CARD_GAP);
		int bottom = top + CARD_HEIGHT;
		int viewportH = Math.max(1, getHeight() - 4);
		if (top < this.scrollAmount) {
			this.scrollAmount = top;
		} else if (bottom > this.scrollAmount + viewportH) {
			this.scrollAmount = bottom - viewportH;
		}
		clampScroll();
	}

	private void updateScrollFromMouseY(double mouseY, int cols) {
		int innerTop = getY() + 4;
		int innerH = Math.max(1, getHeight() - 8);
		double ratio = Math.clamp((mouseY - innerTop) / innerH, 0.0, 1.0);
		this.scrollAmount = ratio * getMaxScroll(cols);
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
