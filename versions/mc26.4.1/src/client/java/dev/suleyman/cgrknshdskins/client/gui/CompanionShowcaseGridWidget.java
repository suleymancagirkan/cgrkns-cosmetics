package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.companion.CompanionEntry;
import dev.suleyman.cgrknshdskins.companion.CompanionManager;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Vanilla-styled multi-column showcase grid for Floating Animated 3D Mini-Figurine Companions.
 */
public final class CompanionShowcaseGridWidget extends AbstractWidget {
	private static final int CARD_HEIGHT = 60;
	private static final int CARD_GAP = 4;
	private static final int PADDING = 4;
	private static final int MIN_CARD_WIDTH = 74;

	private final Font font;
	private final Supplier<PlayerSkin> playerSkinSupplier;
	private final Consumer<CompanionEntry> onSelectionChanged;
	private final Consumer<CompanionEntry> onDoubleClickEquip;

	private final List<CompanionEntry> entries = new ArrayList<>();
	private int selectedIndex = -1;
	private double scrollAmount = 0.0;

	public CompanionShowcaseGridWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			Supplier<PlayerSkin> playerSkinSupplier,
			Consumer<CompanionEntry> onSelectionChanged,
			Consumer<CompanionEntry> onDoubleClickEquip
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.playerSkinSupplier = playerSkinSupplier;
		this.onSelectionChanged = onSelectionChanged;
		this.onDoubleClickEquip = onDoubleClickEquip;
	}

	public void setEntries(List<CompanionEntry> newEntries, String preferredId) {
		this.entries.clear();
		if (newEntries != null) {
			this.entries.addAll(newEntries);
		}
		this.selectedIndex = -1;
		if (preferredId != null && !preferredId.isEmpty()) {
			for (int i = 0; i < this.entries.size(); i++) {
				if (this.entries.get(i).id().equals(preferredId)) {
					this.selectedIndex = i;
					break;
				}
			}
		}
		if (this.selectedIndex < 0 && !this.entries.isEmpty()) {
			this.selectedIndex = 0;
		}
		clampScroll();
		if (this.onSelectionChanged != null) {
			this.onSelectionChanged.accept(getSelectedEntry());
		}
	}

	public CompanionEntry getSelectedEntry() {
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
			return;
		}

		int cols = computeColumns();
		int gridLeft = x + PADDING;
		int gridWidth = Math.max(40, w - PADDING * 2);
		int cardWidth = (gridWidth - (cols - 1) * CARD_GAP) / cols;
		int innerTop = y + 2;
		int innerBottom = y + h - 2;

		String equippedId = ConfigManager.getInstance().getConfig().getSelectedCompanionId();
		int liveTint = ConfigManager.getInstance().getConfig().buildLocalCompanionSettings().resolveArgbColor();
		PlayerSkin pSkin = this.playerSkinSupplier != null ? this.playerSkinSupplier.get() : null;
		Identifier playerSkinId = (pSkin != null && pSkin.body() != null) ? pSkin.body().texturePath() : null;

		int mouseX = graphics.mouseX();
		int mouseY = graphics.mouseY();

		graphics.enableScissor(x + 1, innerTop, x + w - 1, innerBottom);
		for (int i = 0; i < this.entries.size(); i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = gridLeft + col * (cardWidth + CARD_GAP);
			int cy = innerTop + PADDING - 2 + row * (CARD_HEIGHT + CARD_GAP) - (int) this.scrollAmount;
			if (cy + CARD_HEIGHT < innerTop || cy > innerBottom) {
				continue;
			}
			CompanionEntry e = this.entries.get(i);
			boolean selected = (i == this.selectedIndex);
			boolean equipped = e.id().equals(equippedId);
			boolean hovered = mouseX >= cx && mouseX < cx + cardWidth && mouseY >= cy && mouseY < cy + CARD_HEIGHT;

			graphics.fill(cx, cy, cx + cardWidth, cy + CARD_HEIGHT, selected ? 0xD0262626 : (hovered ? 0xB81C1C1C : 0x90121212));
			int border = equipped
					? VanillaUiDrawHelper.TEXT_GREEN
					: (selected ? VanillaUiDrawHelper.COLOR_SELECTION_BORDER : (hovered ? VanillaUiDrawHelper.COLOR_HOVER_BORDER : VanillaUiDrawHelper.COLOR_BEVEL_DARK));
			graphics.outline(cx, cy, cardWidth, CARD_HEIGHT, border);

			int iconSize = 24;
			int ix = cx + (cardWidth - iconSize) / 2;
			int iy = cy + 5;
			if (e.iconTileIndex() < 0) {
				Identifier dollTex = CompanionManager.getInstance().resolveDollSkinTexture(e.id(), playerSkinId);
				VanillaUiDrawHelper.drawSkinFaceThumbnail(graphics, dollTex, ix, iy, iconSize);
			} else {
				VanillaUiDrawHelper.drawSunkenBox(graphics, ix - 1, iy - 1, iconSize + 2, iconSize + 2);
				graphics.blit(
						GuiPipeline.TEXTURED,
						CompanionManager.CREATURES_ATLAS_TEXTURE,
						ix, iy,
						e.iconTileIndex() * 16.0F, 32.0F,
						iconSize, iconSize,
						16, 16, 64, 64,
						liveTint
				);
			}

			String title = this.font.plainSubstrByWidth(e.effectiveName(), cardWidth - 6);
			graphics.centeredText(this.font, title, cx + cardWidth / 2, cy + 34, VanillaUiDrawHelper.TEXT_WHITE);
			graphics.centeredText(this.font, e.badgeText(), cx + cardWidth / 2, cy + 45, e.isMiniMe() ? VanillaUiDrawHelper.TEXT_YELLOW : liveTint);
		}
		graphics.disableScissor();
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (!isVisible() || !isActive() || !event.isLeftMouse() || !isMouseOver(event.x(), event.y())) {
			return false;
		}
		int cols = computeColumns();
		int gridLeft = getX() + PADDING;
		int gridWidth = Math.max(40, getWidth() - PADDING * 2);
		int cardWidth = (gridWidth - (cols - 1) * CARD_GAP) / cols;
		int relX = (int) (event.x() - gridLeft);
		int relY = (int) (event.y() - (getY() + PADDING) + this.scrollAmount);
		if (relX >= 0 && relY >= 0) {
			int col = Math.min(cols - 1, relX / (cardWidth + CARD_GAP));
			int row = relY / (CARD_HEIGHT + CARD_GAP);
			int idx = row * cols + col;
			if (idx >= 0 && idx < this.entries.size()) {
				this.selectedIndex = idx;
				playButtonClickSound(Minecraft.getInstance().getSoundManager());
				CompanionEntry sel = getSelectedEntry();
				if (this.onSelectionChanged != null) {
					this.onSelectionChanged.accept(sel);
				}
				if (this.onDoubleClickEquip != null && sel != null) {
					this.onDoubleClickEquip.accept(sel);
				}
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!isVisible() || !isMouseOver(mouseX, mouseY)) {
			return false;
		}
		this.scrollAmount -= scrollY * 22.0;
		clampScroll();
		return true;
	}

	private int computeColumns() {
		return Math.max(2, (getWidth() - PADDING * 2 + CARD_GAP) / (MIN_CARD_WIDTH + CARD_GAP));
	}

	private void clampScroll() {
		int cols = computeColumns();
		int rows = (this.entries.size() + cols - 1) / cols;
		int contentH = PADDING * 2 + rows * CARD_HEIGHT + Math.max(0, rows - 1) * CARD_GAP;
		int max = Math.max(0, contentH - (getHeight() - 4));
		this.scrollAmount = Math.clamp(this.scrollAmount, 0.0, max);
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}
}
