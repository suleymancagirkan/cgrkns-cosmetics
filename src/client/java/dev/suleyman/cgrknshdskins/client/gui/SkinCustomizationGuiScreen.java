package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.client.keybind.ModKeybindings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticRegistry;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticType;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.skin.SkinFileImporter;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.PlayerSkin;

import java.nio.file.Path;
import java.util.List;

/**
 * Strictly vanilla-styled HD Skin & Customization Screen.
 * - Top bar: Title + "Max: 2048x2048" badge
 * - Left panel: Interactive 3D player model preview with click-and-drag rotation & Classic/Slim live toggle
 * - Right panel: Tabbed navigation ("Skins" active tab + "Capes" placeholder tab for Phase 2)
 * - Bottom bar: Live feedback status message + Done button
 */
public final class SkinCustomizationGuiScreen extends Screen {
	private static final int TOP_BAR_HEIGHT = 28;
	private static final int BOTTOM_BAR_HEIGHT = 28;
	private static final int OUTER_MARGIN = 12;
	private static final int PANEL_GAP = 8;
	private static final int TAB_HEIGHT = 20;

	private final Screen parent;

	private CustomizationTab activeTab = CustomizationTab.SKINS;
	private boolean previewSlimModel;
	private SkinEntry previewEntry;

	private String statusMessage = "";
	private int statusColor = VanillaUiDrawHelper.TEXT_GRAY;

	// Layout metrics cached during init()
	private int leftPanelX;
	private int leftPanelY;
	private int leftPanelWidth;
	private int leftPanelHeight;

	private int rightPanelX;
	private int rightPanelY;
	private int rightPanelWidth;
	private int rightPanelHeight;

	// Widgets
	private PlayerPreviewWidget previewWidget;
	private SkinListWidget skinListWidget;
	private Button skinsTabButton;
	private Button capesTabButton;
	private Button importButton;
	private Button applyButton;
	private Button deleteButton;
	private Button modelToggleButton;
	private Button resetVanillaButton;

	public SkinCustomizationGuiScreen(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.title"));
		this.parent = parent;
		this.previewSlimModel = ConfigManager.getInstance().getConfig().isSlimModel();
	}

	@Override
	protected void init() {
		HdSkinManager manager = HdSkinManager.getInstance();
		manager.refreshSkins();

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		this.previewSlimModel = cfg.isSlimModel();

		int contentWidth = Math.min(460, this.width - OUTER_MARGIN * 2);
		int contentLeft = (this.width - contentWidth) / 2;
		int contentTop = TOP_BAR_HEIGHT + 4;
		int contentHeight = Math.max(150, this.height - TOP_BAR_HEIGHT - BOTTOM_BAR_HEIGHT - 8);

		this.leftPanelWidth = Math.clamp((int) (contentWidth * 0.36f), 130, 172);
		this.leftPanelX = contentLeft;
		this.leftPanelY = contentTop;
		this.leftPanelHeight = contentHeight;

		this.rightPanelX = this.leftPanelX + this.leftPanelWidth + PANEL_GAP;
		this.rightPanelWidth = contentWidth - this.leftPanelWidth - PANEL_GAP;
		this.rightPanelY = contentTop + TAB_HEIGHT + 2;
		this.rightPanelHeight = contentHeight - TAB_HEIGHT - 2;

		// Left Panel: Live 3D Player Preview + Reset Pose button
		this.previewWidget = addRenderableWidget(new PlayerPreviewWidget(
				this.leftPanelX + 6,
				this.leftPanelY + 18,
				this.leftPanelWidth - 12,
				this.leftPanelHeight - 46,
				this.font,
				this.minecraft.getEntityModels(),
				this::supplyPreviewSkin,
				this::buildPreviewCaption
		));

		addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.reset_pose"),
						btn -> this.previewWidget.resetRotation()
				)
				.bounds(this.leftPanelX + 6, this.leftPanelY + this.leftPanelHeight - 24, this.leftPanelWidth - 12, 18)
				.build());

		// Right Panel Tabs: Skins | Capes
		int tabWidth = 78;
		this.skinsTabButton = addRenderableWidget(Button.builder(
						CustomizationTab.SKINS.title(),
						btn -> switchTab(CustomizationTab.SKINS)
				)
				.bounds(this.rightPanelX, contentTop, tabWidth, TAB_HEIGHT)
				.build());

		this.capesTabButton = addRenderableWidget(Button.builder(
						CustomizationTab.CAPES.title(),
						btn -> switchTab(CustomizationTab.CAPES)
				)
				.bounds(this.rightPanelX + tabWidth + 4, contentTop, tabWidth, TAB_HEIGHT)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.capes.tooltip")))
				.build());

		// Right Panel (Skins Tab): Scrollable list + 2 rows of crisp vanilla action buttons
		int innerX = this.rightPanelX + 6;
		int innerWidth = this.rightPanelWidth - 12;
		int actionAreaHeight = 46;
		int listHeight = Math.max(54, this.rightPanelHeight - actionAreaHeight - 16);

		this.skinListWidget = addRenderableWidget(new SkinListWidget(
				innerX,
				this.rightPanelY + 6,
				innerWidth,
				listHeight,
				this.font,
				selected -> {
					this.previewEntry = selected;
					updateControlStates();
				},
				this::applySelectedSkin
		));

		String preferredSelection = this.previewEntry != null
				? this.previewEntry.fileName()
				: cfg.getSelectedSkinFile();
		this.skinListWidget.setEntries(manager.getSkins(), preferredSelection);
		this.previewEntry = this.skinListWidget.getSelectedEntry();

		int row1Y = this.rightPanelY + 10 + listHeight;
		int row2Y = row1Y + 22;
		int halfGap = 4;
		int thirdGap = 4;

		int thirdW1 = (innerWidth - thirdGap * 2) / 3;
		int thirdW2 = (innerWidth - thirdGap * 2) / 3;
		int thirdW3 = innerWidth - thirdW1 - thirdW2 - thirdGap * 2;

		this.importButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.import"),
						btn -> triggerImportDialog()
				)
				.bounds(innerX, row1Y, thirdW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.import.tooltip")))
				.build());

		this.applyButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.apply"),
						btn -> applySelectedSkin(this.skinListWidget.getSelectedEntry())
				)
				.bounds(innerX + thirdW1 + thirdGap, row1Y, thirdW2, 20)
				.build());

		this.deleteButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.delete"),
						btn -> deleteSelectedSkin()
				)
				.bounds(innerX + thirdW1 + thirdW2 + thirdGap * 2, row1Y, thirdW3, 20)
				.build());

		int halfW1 = (innerWidth - halfGap) / 2;
		int halfW2 = innerWidth - halfW1 - halfGap;

		this.modelToggleButton = addRenderableWidget(Button.builder(
						getModelButtonLabel(),
						btn -> toggleModelType()
				)
				.bounds(innerX, row2Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.model.tooltip")))
				.build());

		this.resetVanillaButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.reset_default"),
						btn -> resetToDefaultSkin()
				)
				.bounds(innerX + halfW1 + halfGap, row2Y, halfW2, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.reset_default.tooltip")))
				.build());

		// Bottom Bar: Done button
		int doneWidth = 96;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, btn -> onClose())
				.bounds(contentLeft + contentWidth - doneWidth, this.height - BOTTOM_BAR_HEIGHT + 4, doneWidth, 20)
				.build());

		updateControlStates();
	}

	private void switchTab(CustomizationTab tab) {
		this.activeTab = tab;
		updateControlStates();
	}

	private void updateControlStates() {
		boolean onSkinsTab = (this.activeTab == CustomizationTab.SKINS);

		if (this.skinsTabButton != null) {
			this.skinsTabButton.active = (this.activeTab != CustomizationTab.SKINS);
		}
		if (this.capesTabButton != null) {
			this.capesTabButton.active = (this.activeTab != CustomizationTab.CAPES);
		}

		if (this.skinListWidget != null) {
			this.skinListWidget.setVisible(onSkinsTab);
			this.skinListWidget.active = onSkinsTab;
		}
		if (this.importButton != null) {
			this.importButton.setVisible(onSkinsTab);
			this.importButton.active = onSkinsTab && !SkinFileImporter.isDialogOpen();
		}

		SkinEntry selected = this.skinListWidget != null ? this.skinListWidget.getSelectedEntry() : null;
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		boolean alreadyEquipped = selected != null
				&& cfg.isSkinOverrideEnabled()
				&& selected.fileName().equals(cfg.getSelectedSkinFile())
				&& cfg.isSlimModel() == this.previewSlimModel;

		if (this.applyButton != null) {
			this.applyButton.setVisible(onSkinsTab);
			this.applyButton.active = onSkinsTab && selected != null && !alreadyEquipped;
		}
		if (this.deleteButton != null) {
			this.deleteButton.setVisible(onSkinsTab);
			this.deleteButton.active = onSkinsTab && selected != null;
		}
		if (this.modelToggleButton != null) {
			this.modelToggleButton.setVisible(onSkinsTab);
			this.modelToggleButton.active = onSkinsTab;
			this.modelToggleButton.setMessage(getModelButtonLabel());
		}
		if (this.resetVanillaButton != null) {
			this.resetVanillaButton.setVisible(onSkinsTab);
			this.resetVanillaButton.active = onSkinsTab && cfg.isSkinOverrideEnabled();
		}
	}

	private Component getModelButtonLabel() {
		return Component.translatable(
				this.previewSlimModel
						? "gui.cgrknshdskins.button.model.slim"
						: "gui.cgrknshdskins.button.model.classic"
		);
	}

	private void toggleModelType() {
		this.previewSlimModel = !this.previewSlimModel;
		HdSkinManager.getInstance().setSlimModel(this.previewSlimModel);
		setStatus(
				Component.translatable(
						this.previewSlimModel
								? "gui.cgrknshdskins.status.model_slim"
								: "gui.cgrknshdskins.status.model_classic"
				).getString(),
				VanillaUiDrawHelper.TEXT_YELLOW
		);
		updateControlStates();
	}

	private void triggerImportDialog() {
		setStatus(Component.translatable("gui.cgrknshdskins.status.opening_dialog").getString(), VanillaUiDrawHelper.TEXT_GRAY);
		updateControlStates();

		SkinFileImporter.openNativePngDialog(result -> {
			if (result.cancelled()) {
				setStatus("", VanillaUiDrawHelper.TEXT_GRAY);
				updateControlStates();
				return;
			}
			if (!result.success() || result.entry() == null) {
				setStatus(result.message(), VanillaUiDrawHelper.TEXT_RED);
				updateControlStates();
				return;
			}

			HdSkinManager manager = HdSkinManager.getInstance();
			manager.refreshSkins();
			if (this.skinListWidget != null) {
				this.skinListWidget.setEntries(manager.getSkins(), result.entry().fileName());
				this.previewEntry = this.skinListWidget.getSelectedEntry();
			}
			setStatus(result.message(), VanillaUiDrawHelper.TEXT_GREEN);
			updateControlStates();
		});
	}

	private void applySelectedSkin(SkinEntry entry) {
		if (entry == null) {
			return;
		}
		HdSkinManager manager = HdSkinManager.getInstance();
		manager.setSlimModel(this.previewSlimModel);
		if (manager.applySkin(entry)) {
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.applied", entry.displayName(), entry.resolutionBadge()).getString(),
					VanillaUiDrawHelper.TEXT_GREEN
			);
		} else {
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.apply_failed", entry.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_RED
			);
		}
		updateControlStates();
	}

	private void deleteSelectedSkin() {
		if (this.skinListWidget == null) {
			return;
		}
		SkinEntry entry = this.skinListWidget.getSelectedEntry();
		if (entry == null) {
			return;
		}

		HdSkinManager manager = HdSkinManager.getInstance();
		if (manager.deleteSkin(entry)) {
			manager.refreshSkins();
			this.skinListWidget.setEntries(manager.getSkins(), ConfigManager.getInstance().getConfig().getSelectedSkinFile());
			this.previewEntry = this.skinListWidget.getSelectedEntry();
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.deleted", entry.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_YELLOW
			);
		} else {
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.delete_failed", entry.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_RED
			);
		}
		updateControlStates();
	}

	private void resetToDefaultSkin() {
		HdSkinManager.getInstance().clearActiveSkin();
		setStatus(Component.translatable("gui.cgrknshdskins.status.reset_default").getString(), VanillaUiDrawHelper.TEXT_YELLOW);
		updateControlStates();
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) {
			return;
		}
		int importedCount = 0;
		String lastImportedName = null;
		String lastError = null;

		for (Path path : paths) {
			SkinFileImporter.ImportResult res = SkinFileImporter.importPngFile(path);
			if (res.success() && res.entry() != null) {
				importedCount++;
				lastImportedName = res.entry().fileName();
			} else if (!res.cancelled()) {
				lastError = res.message();
			}
		}

		if (importedCount > 0) {
			HdSkinManager manager = HdSkinManager.getInstance();
			manager.refreshSkins();
			if (this.skinListWidget != null) {
				this.skinListWidget.setEntries(manager.getSkins(), lastImportedName);
				this.previewEntry = this.skinListWidget.getSelectedEntry();
			}
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.dropped", importedCount).getString(),
					VanillaUiDrawHelper.TEXT_GREEN
			);
		} else if (lastError != null) {
			setStatus(lastError, VanillaUiDrawHelper.TEXT_RED);
		}
		updateControlStates();
	}

	private PlayerSkin supplyPreviewSkin() {
		return HdSkinManager.getInstance().buildPreviewPlayerSkin(this.previewEntry, this.previewSlimModel);
	}

	private String buildPreviewCaption() {
		String modelTag = this.previewSlimModel ? "Slim (3px)" : "Classic (4px)";
		if (this.previewEntry != null) {
			return this.previewEntry.displayName() + " [" + this.previewEntry.resolutionBadge() + "] • " + modelTag;
		}
		return Component.translatable("gui.cgrknshdskins.preview.default_skin").getString() + " • " + modelTag;
	}

	private void setStatus(String message, int color) {
		this.statusMessage = message == null ? "" : message;
		this.statusColor = color;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int contentWidth = this.leftPanelWidth + PANEL_GAP + this.rightPanelWidth;
		int contentLeft = this.leftPanelX;

		// Top Header Bar
		graphics.fill(0, 0, this.width, TOP_BAR_HEIGHT, 0xA8080808);
		graphics.fill(0, TOP_BAR_HEIGHT - 1, this.width, TOP_BAR_HEIGHT, VanillaUiDrawHelper.COLOR_BEVEL_MID);
		graphics.text(this.font, this.title, contentLeft, 10, VanillaUiDrawHelper.TEXT_WHITE, true);

		String maxLimitText = Component.translatable("gui.cgrknshdskins.max_resolution", CgrknSHdSkins.MAX_SKIN_SIZE, CgrknSHdSkins.MAX_SKIN_SIZE).getString();
		VanillaUiDrawHelper.drawResolutionBadge(graphics, this.font, maxLimitText, contentLeft + contentWidth, 8, CgrknSHdSkins.MAX_SKIN_SIZE);

		// Left Panel Frame & Header
		VanillaUiDrawHelper.drawVanillaPanel(graphics, this.leftPanelX, this.leftPanelY, this.leftPanelWidth, this.leftPanelHeight);
		Component previewTitle = Component.translatable("gui.cgrknshdskins.preview.header");
		graphics.centeredText(this.font, previewTitle, this.leftPanelX + this.leftPanelWidth / 2, this.leftPanelY + 6, VanillaUiDrawHelper.TEXT_GRAY);

		// Right Panel Frame
		VanillaUiDrawHelper.drawVanillaPanel(graphics, this.rightPanelX, this.rightPanelY, this.rightPanelWidth, this.rightPanelHeight);

		// Bottom Footer Bar
		int footerTop = this.height - BOTTOM_BAR_HEIGHT;
		graphics.fill(0, footerTop, this.width, this.height, 0xA8080808);
		graphics.fill(0, footerTop, this.width, footerTop + 1, VanillaUiDrawHelper.COLOR_BEVEL_MID);

		String footerInfo = !this.statusMessage.isEmpty()
				? this.statusMessage
				: Component.translatable("gui.cgrknshdskins.footer.hint").getString();
		int footerColor = !this.statusMessage.isEmpty() ? this.statusColor : VanillaUiDrawHelper.TEXT_DARK_GRAY;
		String clippedFooter = this.font.plainSubstrByWidth(footerInfo, Math.max(60, contentWidth - 106));
		graphics.text(this.font, clippedFooter, contentLeft, footerTop + 10, footerColor, true);

		// Render child widgets (3D preview, tabs, skin list, buttons)
		super.extractRenderState(graphics);

		// Active tab indicator accent connecting the active tab button to the right panel
		Button currentTabBtn = this.activeTab == CustomizationTab.SKINS ? this.skinsTabButton : this.capesTabButton;
		if (currentTabBtn != null) {
			graphics.fill(currentTabBtn.getX() + 1, currentTabBtn.getBottom(), currentTabBtn.getRight() - 1, this.rightPanelY + 2, 0xFFE0E0E0);
		}

		// Capes Tab Placeholder Content ("Coming Soon")
		if (this.activeTab == CustomizationTab.CAPES) {
			renderCapesComingSoonPanel(graphics);
		}
	}

	private void renderCapesComingSoonPanel(GuiGraphicsExtractor graphics) {
		int boxX = this.rightPanelX + 6;
		int boxY = this.rightPanelY + 6;
		int boxW = this.rightPanelWidth - 12;
		int boxH = this.rightPanelHeight - 12;

		VanillaUiDrawHelper.drawSunkenBox(graphics, boxX, boxY, boxW, boxH);

		int centerX = boxX + boxW / 2;
		int centerY = boxY + boxH / 2 - 22;

		Component badge = Component.translatable("gui.cgrknshdskins.capes.coming_soon_title");
		Component desc1 = Component.translatable("gui.cgrknshdskins.capes.coming_soon_line1");
		Component desc2 = Component.translatable("gui.cgrknshdskins.capes.coming_soon_line2");

		int registeredCapes = CosmeticRegistry.getInstance().getByType(CosmeticType.CAPE).size();
		Component registryStatus = Component.translatable("gui.cgrknshdskins.capes.registry_ready", registeredCapes);

		graphics.centeredText(this.font, badge, centerX, centerY, VanillaUiDrawHelper.TEXT_YELLOW);
		graphics.centeredText(this.font, desc1, centerX, centerY + 16, VanillaUiDrawHelper.TEXT_GRAY);
		graphics.centeredText(this.font, desc2, centerX, centerY + 28, VanillaUiDrawHelper.TEXT_GRAY);
		graphics.centeredText(this.font, registryStatus, centerX, centerY + 46, VanillaUiDrawHelper.TEXT_DARK_GRAY);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (ModKeybindings.getOpenCustomizationKey() != null && ModKeybindings.getOpenCustomizationKey().matches(event)) {
			onClose();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	@Override
	public void removed() {
		super.removed();
		// Free GUI-only preview textures so gameplay holds only the single active player HD skin in VRAM.
		HdSkinManager.getInstance().releasePreviewTextures();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
