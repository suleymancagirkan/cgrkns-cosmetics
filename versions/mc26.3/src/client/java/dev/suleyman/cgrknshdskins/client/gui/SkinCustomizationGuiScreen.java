package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.client.keybind.ModKeybindings;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionEntry;
import dev.suleyman.cgrknshdskins.companion.CompanionManager;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.skin.SkinFileImporter;
import dev.suleyman.cgrknshdskins.wing.WingEntry;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerSkin;

import java.nio.file.Path;
import java.util.List;

/**
 * Strictly vanilla-styled HD Skin & Cape 3D Showcase Customization Screen.
 * - Top bar: Title, Chat Heads ON/OFF quick toggle, and "Max: 2048x2048" badge
 * - Left panel: Live 3D AvatarRenderState showcase (HD Skin + 3D Waving Cape + 3D Elytra toggle)
 * - Right panel: Tabbed navigation ("Skins" tab + "Capes" 3D Showcase tab with 36 official capes & custom HD upload)
 * - Bottom bar: Live feedback status message + Done button
 */
public final class SkinCustomizationGuiScreen extends Screen {
	private static final Identifier TITLE_BANNER_TEXTURE = CgrknSHdSkins.id("textures/gui/title_banner.png");
	private static final int TITLE_BANNER_TEX_WIDTH = 1024;
	private static final int TITLE_BANNER_TEX_HEIGHT = 351;

	private static final int TOP_BAR_HEIGHT = 48;
	private static final int BOTTOM_BAR_HEIGHT = 28;
	private static final int OUTER_MARGIN = 12;
	private static final int PANEL_GAP = 8;
	private static final int TAB_HEIGHT = 20;

	public enum CapeFilter {
		ALL,
		OFFICIAL,
		CUSTOM
	}

	private final Screen parent;

	private CustomizationTab activeTab = CustomizationTab.SKINS;
	private CapeFilter capeFilter = CapeFilter.ALL;
	private boolean previewSlimModel;
	private SkinEntry previewSkinEntry;
	private CapeEntry previewCapeEntry;
	private boolean previewHideCape = false;
	private WingEntry previewWingEntry;
	private boolean previewHideWing = false;
	private CompanionEntry previewCompanionEntry;
	private boolean previewHideCompanion = false;

	private String statusMessage = "";
	private int statusColor = VanillaUiDrawHelper.TEXT_GRAY;

	// Layout metrics
	private int leftPanelX;
	private int leftPanelY;
	private int leftPanelWidth;
	private int leftPanelHeight;

	private int rightPanelX;
	private int rightPanelY;
	private int rightPanelWidth;
	private int rightPanelHeight;

	// Shared widgets
	private PlayerPreviewWidget previewWidget;
	private Button skinsTabButton;
	private Button capesTabButton;
	private Button wingsTabButton;
	private Button companionsTabButton;
	private Button chatHeadsToggleButton;

	// Skins tab widgets
	private SkinListWidget skinListWidget;
	private Button importSkinButton;
	private Button applySkinButton;
	private Button deleteSkinButton;
	private Button modelToggleButton;
	private Button resetVanillaSkinButton;

	// Capes tab widgets
	private CapeShowcaseGridWidget capeGridWidget;
	private Button filterAllCapesButton;
	private Button filterOfficialCapesButton;
	private Button filterCustomCapesButton;
	private Button uploadCapeButton;
	private Button equipCapeButton;
	private Button unequipCapeButton;
	private Button deleteCustomCapeButton;
	private Button capeOrElytraViewButton;

	// Wings tab widgets
	private WingShowcaseGridWidget wingGridWidget;
	private WingColorStripWidget wingColorStripWidget;
	private WingSliderWidget wingScaleSlider;
	private WingSliderWidget wingTiltSlider;
	private Button uploadWingButton;
	private Button equipWingButton;
	private Button unequipWingButton;
	private Button wingGlidePreviewButton;
	private Button deleteWingButton;

	// Companions tab widgets
	private CompanionShowcaseGridWidget companionGridWidget;
	private WingColorStripWidget companionColorStripWidget;
	private WingSliderWidget companionScaleSlider;
	private Button companionAnchorButton;
	private Button uploadCompanionButton;
	private Button equipCompanionButton;
	private Button unequipCompanionButton;
	private Button deleteCompanionButton;

	public SkinCustomizationGuiScreen(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.title"));
		this.parent = parent;
		this.previewSlimModel = ConfigManager.getInstance().getConfig().isSlimModel();
	}

	@Override
	protected void init() {
		HdSkinManager skinManager = HdSkinManager.getInstance();
		skinManager.refreshSkins();

		CapeManager capeManager = CapeManager.getInstance();
		capeManager.refreshCapes();

		WingManager wingManager = WingManager.getInstance();
		wingManager.reloadCustomWings();

		CompanionManager companionManager = CompanionManager.getInstance();
		companionManager.reloadCustomCompanions();

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		this.previewSlimModel = cfg.isSlimModel();

		int contentWidth = Math.min(476, this.width - OUTER_MARGIN * 2);
		int contentLeft = (this.width - contentWidth) / 2;
		int contentTop = TOP_BAR_HEIGHT + 4;
		int contentHeight = Math.max(160, this.height - TOP_BAR_HEIGHT - BOTTOM_BAR_HEIGHT - 8);

		this.leftPanelWidth = Math.clamp((int) (contentWidth * 0.35f), 132, 172);
		this.leftPanelX = contentLeft;
		this.leftPanelY = contentTop;
		this.leftPanelHeight = contentHeight;

		this.rightPanelX = this.leftPanelX + this.leftPanelWidth + PANEL_GAP;
		this.rightPanelWidth = contentWidth - this.leftPanelWidth - PANEL_GAP;
		this.rightPanelY = contentTop + TAB_HEIGHT + 2;
		this.rightPanelHeight = contentHeight - TAB_HEIGHT - 2;

		// Top Bar Left: Settings & Cloudflare R2 Multiplayer Sync button
		int chatBtnWidth = 96;
		this.chatHeadsToggleButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.settings_sync"),
						btn -> this.minecraft.gui.setScreen(new CloudSyncSettingsScreen(this))
				)
				.bounds(contentLeft, (TOP_BAR_HEIGHT - 18) / 2, chatBtnWidth, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.settings_sync.tooltip")))
				.build());

		// Top Bar Right: [3D Wardrobe Room] + [Photo Studio] buttons
		int studioBtnWidth = 72;
		int wardrobeBtnWidth = 82;
		addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.wardrobe_room"),
						btn -> this.minecraft.gui.setScreen(new WardrobeRoomScreen(this))
				)
				.bounds(contentLeft + contentWidth - studioBtnWidth - 4 - wardrobeBtnWidth, (TOP_BAR_HEIGHT - 18) / 2, wardrobeBtnWidth, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.wardrobe_room.tooltip")))
				.build());

		addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.photo_studio"),
						btn -> this.minecraft.gui.setScreen(new PhotoStudioScreen(this))
				)
				.bounds(contentLeft + contentWidth - studioBtnWidth, (TOP_BAR_HEIGHT - 18) / 2, studioBtnWidth, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.photo_studio.tooltip")))
				.build());

		// Left Panel: Live 3D Showcase + Reset Pose button
		this.previewWidget = addRenderableWidget(new PlayerPreviewWidget(
				this.leftPanelX + 6,
				this.leftPanelY + 18,
				this.leftPanelWidth - 12,
				this.leftPanelHeight - 46,
				this.font,
				this::supplyPreviewSkin,
				this::buildPreviewCaption
		));
		this.previewWidget.setWingSettingsSupplier(this::supplyPreviewWingSettings);
		this.previewWidget.setCompanionSettingsSupplier(this::supplyPreviewCompanionSettings);
		if (this.activeTab == CustomizationTab.CAPES || this.activeTab == CustomizationTab.WINGS) {
			this.previewWidget.resetRotation(true);
		}

		addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.reset_pose"),
						btn -> this.previewWidget.resetRotation(this.activeTab == CustomizationTab.CAPES || this.activeTab == CustomizationTab.WINGS)
				)
				.bounds(this.leftPanelX + 6, this.leftPanelY + this.leftPanelHeight - 24, this.leftPanelWidth - 12, 18)
				.build());

		// Right Panel Tabs: Skins | Capes | Wings | Companions
		int tabGap = 3;
		int tabWidth = Math.min(72, (this.rightPanelWidth - tabGap * 3) / 4);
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
				.bounds(this.rightPanelX + tabWidth + tabGap, contentTop, tabWidth, TAB_HEIGHT)
				.build());

		this.wingsTabButton = addRenderableWidget(Button.builder(
						CustomizationTab.WINGS.title(),
						btn -> switchTab(CustomizationTab.WINGS)
				)
				.bounds(this.rightPanelX + (tabWidth + tabGap) * 2, contentTop, tabWidth, TAB_HEIGHT)
				.build());

		this.companionsTabButton = addRenderableWidget(Button.builder(
						CustomizationTab.COMPANIONS.title(),
						btn -> switchTab(CustomizationTab.COMPANIONS)
				)
				.bounds(this.rightPanelX + (tabWidth + tabGap) * 3, contentTop, this.rightPanelWidth - (tabWidth + tabGap) * 3, TAB_HEIGHT)
				.build());

		int innerX = this.rightPanelX + 6;
		int innerWidth = this.rightPanelWidth - 12;
		int actionAreaHeight = 46;

		// =========================
		// 1) SKINS TAB WIDGETS
		// =========================
		int skinListHeight = Math.max(54, this.rightPanelHeight - actionAreaHeight - 16);
		this.skinListWidget = addRenderableWidget(new SkinListWidget(
				innerX,
				this.rightPanelY + 6,
				innerWidth,
				skinListHeight,
				this.font,
				selected -> {
					this.previewSkinEntry = selected;
					updateControlStates();
				},
				this::applySelectedSkin
		));

		String preferredSkin = this.previewSkinEntry != null
				? this.previewSkinEntry.fileName()
				: cfg.getSelectedSkinFile();
		this.skinListWidget.setEntries(skinManager.getSkins(), preferredSkin);
		this.previewSkinEntry = this.skinListWidget.getSelectedEntry();

		int row1Y = this.rightPanelY + 10 + skinListHeight;
		int row2Y = row1Y + 22;
		int gap = 4;

		int thirdW1 = (innerWidth - gap * 2) / 3;
		int thirdW2 = (innerWidth - gap * 2) / 3;
		int thirdW3 = innerWidth - thirdW1 - thirdW2 - gap * 2;

		this.importSkinButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.import"),
						btn -> triggerSkinImportDialog()
				)
				.bounds(innerX, row1Y, thirdW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.import.tooltip")))
				.build());

		this.applySkinButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.apply"),
						btn -> applySelectedSkin(this.skinListWidget.getSelectedEntry())
				)
				.bounds(innerX + thirdW1 + gap, row1Y, thirdW2, 20)
				.build());

		this.deleteSkinButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.delete"),
						btn -> deleteSelectedSkin()
				)
				.bounds(innerX + thirdW1 + thirdW2 + gap * 2, row1Y, thirdW3, 20)
				.build());

		int halfW1 = (innerWidth - gap) / 2;
		int halfW2 = innerWidth - halfW1 - gap;

		this.modelToggleButton = addRenderableWidget(Button.builder(
						getModelButtonLabel(),
						btn -> toggleModelType()
				)
				.bounds(innerX, row2Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.model.tooltip")))
				.build());

		this.resetVanillaSkinButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.button.reset_default"),
						btn -> resetToDefaultSkin()
				)
				.bounds(innerX + halfW1 + gap, row2Y, halfW2, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.reset_default.tooltip")))
				.build());

		// =========================
		// 2) CAPES TAB WIDGETS
		// =========================
		int filterBarHeight = 18;
		int filterY = this.rightPanelY + 6;
		int filterW1 = (innerWidth - gap * 2) / 3;
		int filterW2 = (innerWidth - gap * 2) / 3;
		int filterW3 = innerWidth - filterW1 - filterW2 - gap * 2;

		this.filterAllCapesButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.filter.all"),
						btn -> switchCapeFilter(CapeFilter.ALL)
				)
				.bounds(innerX, filterY, filterW1, filterBarHeight)
				.build());

		this.filterOfficialCapesButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.filter.official", capeManager.getOfficialCapes().size()),
						btn -> switchCapeFilter(CapeFilter.OFFICIAL)
				)
				.bounds(innerX + filterW1 + gap, filterY, filterW2, filterBarHeight)
				.build());

		this.filterCustomCapesButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.filter.custom", capeManager.getCustomCapes().size()),
						btn -> switchCapeFilter(CapeFilter.CUSTOM)
				)
				.bounds(innerX + filterW1 + filterW2 + gap * 2, filterY, filterW3, filterBarHeight)
				.build());

		int capeGridTop = filterY + filterBarHeight + 4;
		int capeGridHeight = Math.max(54, row1Y - capeGridTop - 4);

		this.capeGridWidget = addRenderableWidget(new CapeShowcaseGridWidget(
				innerX,
				capeGridTop,
				innerWidth,
				capeGridHeight,
				this.font,
				selected -> {
					this.previewCapeEntry = selected;
					if (selected != null) {
						this.previewHideCape = false;
					}
					updateControlStates();
				},
				this::equipSelectedCape
		));

		String preferredCapeId = this.previewCapeEntry != null
				? this.previewCapeEntry.id()
				: cfg.getSelectedCapeId();
		refreshCapeGridEntries(preferredCapeId);

		this.uploadCapeButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.button.upload"),
						btn -> triggerCapeUploadDialog()
				)
				.bounds(innerX, row1Y, thirdW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.capes.button.upload.tooltip")))
				.build());

		this.equipCapeButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.button.equip"),
						btn -> equipSelectedCape(this.capeGridWidget.getSelectedEntry())
				)
				.bounds(innerX + thirdW1 + gap, row1Y, thirdW2, 20)
				.build());

		this.unequipCapeButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.button.unequip"),
						btn -> unequipCurrentCape()
				)
				.bounds(innerX + thirdW1 + thirdW2 + gap * 2, row1Y, thirdW3, 20)
				.build());

		this.capeOrElytraViewButton = addRenderableWidget(Button.builder(
						getCapeOrElytraViewLabel(),
						btn -> toggleCapeOrElytraPreview()
				)
				.bounds(innerX, row2Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.capes.button.view.tooltip")))
				.build());

		this.deleteCustomCapeButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.capes.button.delete_custom"),
						btn -> deleteSelectedCustomCape()
				)
				.bounds(innerX + halfW1 + gap, row2Y, halfW2, 20)
				.build());

		// =========================
		// 3) WINGS TAB WIDGETS
		// =========================
		int customizerAreaHeight = 40; // 16px color strip + 18px scale/tilt sliders + gaps
		int customizerTop = row1Y - customizerAreaHeight;
		int wingGridHeight = Math.max(52, customizerTop - (this.rightPanelY + 6) - 3);

		this.wingGridWidget = addRenderableWidget(new WingShowcaseGridWidget(
				innerX,
				this.rightPanelY + 6,
				innerWidth,
				wingGridHeight,
				this.font,
				selected -> {
					this.previewWingEntry = selected;
					if (selected != null) {
						this.previewHideWing = false;
					}
					updateControlStates();
				},
				this::equipSelectedWing
		));

		String preferredWingId = this.previewWingEntry != null
				? this.previewWingEntry.id()
				: cfg.getSelectedWingId();
		this.wingGridWidget.setEntries(wingManager.getAllWings(), preferredWingId);
		this.previewWingEntry = this.wingGridWidget.getSelectedEntry();

		this.wingColorStripWidget = addRenderableWidget(new WingColorStripWidget(
				innerX,
				customizerTop,
				innerWidth,
				16,
				this.font,
				this::updateControlStates
		));

		int sliderY = customizerTop + 19;
		this.wingScaleSlider = addRenderableWidget(new WingSliderWidget(
				innerX,
				sliderY,
				halfW1,
				18,
				WingRenderSettings.MIN_SCALE,
				WingRenderSettings.MAX_SCALE,
				cfg.getWingScale(),
				val -> Component.translatable("gui.cgrknshdskins.wings.slider.scale", Math.round(val * 100.0F)),
				val -> ConfigManager.getInstance().getConfig().setWingScale((float) val)
		));

		this.wingTiltSlider = addRenderableWidget(new WingSliderWidget(
				innerX + halfW1 + gap,
				sliderY,
				halfW2,
				18,
				WingRenderSettings.MIN_TILT,
				WingRenderSettings.MAX_TILT,
				cfg.getWingTilt(),
				val -> Component.translatable("gui.cgrknshdskins.wings.slider.tilt", Math.round(val * 100.0F)),
				val -> ConfigManager.getInstance().getConfig().setWingTilt((float) val)
		));

		this.uploadWingButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.wings.button.upload"),
						btn -> triggerWingUploadDialog()
				)
				.bounds(innerX, row1Y, thirdW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.wings.button.upload.tooltip")))
				.build());

		this.equipWingButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.wings.button.equip"),
						btn -> equipSelectedWing(this.wingGridWidget.getSelectedEntry())
				)
				.bounds(innerX + thirdW1 + gap, row1Y, thirdW2, 20)
				.build());

		this.unequipWingButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.wings.button.unequip"),
						btn -> unequipCurrentWing()
				)
				.bounds(innerX + thirdW1 + thirdW2 + gap * 2, row1Y, thirdW3, 20)
				.build());

		this.wingGlidePreviewButton = addRenderableWidget(Button.builder(
						getWingGlideViewLabel(),
						btn -> toggleCapeOrElytraPreview()
				)
				.bounds(innerX, row2Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.wings.button.view.tooltip")))
				.build());

		this.deleteWingButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.wings.button.delete_custom"),
						btn -> deleteSelectedCustomWing()
				)
				.bounds(innerX + halfW1 + gap, row2Y, halfW2, 20)
				.build());

		// =========================
		// 4) COMPANIONS TAB WIDGETS
		// =========================
		this.companionGridWidget = addRenderableWidget(new CompanionShowcaseGridWidget(
				innerX,
				this.rightPanelY + 6,
				innerWidth,
				wingGridHeight,
				this.font,
				this::supplyPreviewSkin,
				selected -> {
					this.previewCompanionEntry = selected;
					if (selected != null) {
						this.previewHideCompanion = false;
					}
					updateControlStates();
				},
				this::equipSelectedCompanion
		));
		String preferredCompId = this.previewCompanionEntry != null
				? this.previewCompanionEntry.id()
				: cfg.getSelectedCompanionId();
		this.companionGridWidget.setEntries(companionManager.getAllCompanions(), preferredCompId);
		this.previewCompanionEntry = this.companionGridWidget.getSelectedEntry();

		this.companionColorStripWidget = addRenderableWidget(new WingColorStripWidget(
				innerX,
				customizerTop,
				innerWidth,
				16,
				this.font,
				() -> ConfigManager.getInstance().getConfig().getCompanionColorRgb(),
				() -> ConfigManager.getInstance().getConfig().isCompanionChroma(),
				rgb -> ConfigManager.getInstance().getConfig().setCompanionColorRgb(rgb),
				ch -> ConfigManager.getInstance().getConfig().setCompanionChroma(ch),
				this::updateControlStates
		));

		this.companionScaleSlider = addRenderableWidget(new WingSliderWidget(
				innerX,
				sliderY,
				halfW1,
				18,
				CompanionRenderSettings.MIN_SCALE,
				CompanionRenderSettings.MAX_SCALE,
				cfg.getCompanionScale(),
				val -> Component.translatable("gui.cgrknshdskins.companions.slider.scale", Math.round(val * 100.0F)),
				val -> ConfigManager.getInstance().getConfig().setCompanionScale((float) val)
		));

		this.companionAnchorButton = addRenderableWidget(Button.builder(
						getCompanionAnchorLabel(),
						btn -> cycleCompanionAnchor()
				)
				.bounds(innerX + halfW1 + gap, sliderY, halfW2, 18)
				.build());

		this.uploadCompanionButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.companions.button.upload"),
						btn -> triggerCompanionUploadDialog()
				)
				.bounds(innerX, row1Y, thirdW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.companions.button.upload.tooltip")))
				.build());

		this.equipCompanionButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.companions.button.equip"),
						btn -> equipSelectedCompanion(this.companionGridWidget.getSelectedEntry())
				)
				.bounds(innerX + thirdW1 + gap, row1Y, thirdW2, 20)
				.build());

		this.unequipCompanionButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.companions.button.unequip"),
						btn -> unequipCurrentCompanion()
				)
				.bounds(innerX + thirdW1 + thirdW2 + gap * 2, row1Y, thirdW3, 20)
				.build());

		this.deleteCompanionButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.wings.button.delete_custom"),
						btn -> deleteSelectedCustomCompanion()
				)
				.bounds(innerX, row2Y, innerWidth, 20)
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
		if (this.previewWidget != null) {
			if (tab == CustomizationTab.CAPES || tab == CustomizationTab.WINGS) {
				if (tab == CustomizationTab.WINGS) {
					this.previewWidget.setElytraPreviewMode(false);
				}
				this.previewWidget.animateToShowcaseAngle(PlayerPreviewWidget.BACK_CAPE_SHOWCASE_YAW);
			} else {
				this.previewWidget.setElytraPreviewMode(false);
				this.previewWidget.animateToShowcaseAngle(PlayerPreviewWidget.FRONT_SHOWCASE_YAW);
			}
		}
		updateControlStates();
	}

	private void switchCapeFilter(CapeFilter filter) {
		this.capeFilter = filter;
		String currentId = this.capeGridWidget != null && this.capeGridWidget.getSelectedEntry() != null
				? this.capeGridWidget.getSelectedEntry().id()
				: ConfigManager.getInstance().getConfig().getSelectedCapeId();
		refreshCapeGridEntries(currentId);
		updateControlStates();
	}

	private void refreshCapeGridEntries(String preferredId) {
		if (this.capeGridWidget == null) {
			return;
		}
		CapeManager cm = CapeManager.getInstance();
		List<CapeEntry> filtered = switch (this.capeFilter) {
			case ALL -> cm.getAllCapes();
			case OFFICIAL -> cm.getOfficialCapes();
			case CUSTOM -> cm.getCustomCapes();
		};
		this.capeGridWidget.setEntries(filtered, preferredId);
		this.previewCapeEntry = this.capeGridWidget.getSelectedEntry();
		if (this.filterCustomCapesButton != null) {
			this.filterCustomCapesButton.setMessage(
					Component.translatable("gui.cgrknshdskins.capes.filter.custom", cm.getCustomCapes().size())
			);
		}
	}

	private void updateControlStates() {
		boolean onSkinsTab = (this.activeTab == CustomizationTab.SKINS);
		boolean onCapesTab = (this.activeTab == CustomizationTab.CAPES);
		boolean onWingsTab = (this.activeTab == CustomizationTab.WINGS);
		boolean onCompanionsTab = (this.activeTab == CustomizationTab.COMPANIONS);
		ModConfig cfg = ConfigManager.getInstance().getConfig();

		if (this.skinsTabButton != null) {
			this.skinsTabButton.active = !onSkinsTab;
		}
		if (this.capesTabButton != null) {
			this.capesTabButton.active = !onCapesTab;
		}
		if (this.wingsTabButton != null) {
			this.wingsTabButton.active = !onWingsTab;
		}
		if (this.companionsTabButton != null) {
			this.companionsTabButton.active = !onCompanionsTab;
		}

		// Skins tab visibility & state
		if (this.skinListWidget != null) {
			this.skinListWidget.visible = onSkinsTab;
			this.skinListWidget.active = onSkinsTab;
		}
		if (this.importSkinButton != null) {
			this.importSkinButton.visible = onSkinsTab;
			this.importSkinButton.active = onSkinsTab && !SkinFileImporter.isDialogOpen();
		}
		SkinEntry selectedSkin = this.skinListWidget != null ? this.skinListWidget.getSelectedEntry() : null;
		boolean skinAlreadyEquipped = selectedSkin != null
				&& cfg.isSkinOverrideEnabled()
				&& selectedSkin.fileName().equals(cfg.getSelectedSkinFile())
				&& cfg.isSlimModel() == this.previewSlimModel;

		if (this.applySkinButton != null) {
			this.applySkinButton.visible = onSkinsTab;
			this.applySkinButton.active = onSkinsTab && selectedSkin != null && !skinAlreadyEquipped;
		}
		if (this.deleteSkinButton != null) {
			this.deleteSkinButton.visible = onSkinsTab;
			this.deleteSkinButton.active = onSkinsTab && selectedSkin != null;
		}
		if (this.modelToggleButton != null) {
			this.modelToggleButton.visible = onSkinsTab;
			this.modelToggleButton.active = onSkinsTab;
			this.modelToggleButton.setMessage(getModelButtonLabel());
		}
		if (this.resetVanillaSkinButton != null) {
			this.resetVanillaSkinButton.visible = onSkinsTab;
			this.resetVanillaSkinButton.active = onSkinsTab && cfg.isSkinOverrideEnabled();
		}

		// Capes tab visibility & state
		if (this.filterAllCapesButton != null) {
			this.filterAllCapesButton.visible = onCapesTab;
			this.filterAllCapesButton.active = onCapesTab && this.capeFilter != CapeFilter.ALL;
		}
		if (this.filterOfficialCapesButton != null) {
			this.filterOfficialCapesButton.visible = onCapesTab;
			this.filterOfficialCapesButton.active = onCapesTab && this.capeFilter != CapeFilter.OFFICIAL;
		}
		if (this.filterCustomCapesButton != null) {
			this.filterCustomCapesButton.visible = onCapesTab;
			this.filterCustomCapesButton.active = onCapesTab && this.capeFilter != CapeFilter.CUSTOM;
		}
		if (this.capeGridWidget != null) {
			this.capeGridWidget.visible = onCapesTab;
			this.capeGridWidget.active = onCapesTab;
		}
		if (this.uploadCapeButton != null) {
			this.uploadCapeButton.visible = onCapesTab;
			this.uploadCapeButton.active = onCapesTab && !CapeManager.isDialogOpen();
		}

		CapeEntry selectedCape = this.capeGridWidget != null ? this.capeGridWidget.getSelectedEntry() : null;
		boolean capeAlreadyEquipped = selectedCape != null && selectedCape.id().equals(cfg.getSelectedCapeId());

		if (this.equipCapeButton != null) {
			this.equipCapeButton.visible = onCapesTab;
			this.equipCapeButton.active = onCapesTab && selectedCape != null && !capeAlreadyEquipped;
		}
		if (this.unequipCapeButton != null) {
			this.unequipCapeButton.visible = onCapesTab;
			this.unequipCapeButton.active = onCapesTab && !cfg.getSelectedCapeId().isEmpty();
		}
		if (this.capeOrElytraViewButton != null) {
			this.capeOrElytraViewButton.visible = onCapesTab;
			this.capeOrElytraViewButton.active = onCapesTab;
			this.capeOrElytraViewButton.setMessage(getCapeOrElytraViewLabel());
		}
		if (this.deleteCustomCapeButton != null) {
			this.deleteCustomCapeButton.visible = onCapesTab;
			this.deleteCustomCapeButton.active = onCapesTab && selectedCape != null && !selectedCape.official();
		}

		// Wings tab visibility & state
		if (this.wingGridWidget != null) {
			this.wingGridWidget.visible = onWingsTab;
			this.wingGridWidget.active = onWingsTab;
		}
		if (this.wingColorStripWidget != null) {
			this.wingColorStripWidget.visible = onWingsTab;
			this.wingColorStripWidget.active = onWingsTab;
		}
		if (this.wingScaleSlider != null) {
			this.wingScaleSlider.visible = onWingsTab;
			this.wingScaleSlider.active = onWingsTab;
		}
		if (this.wingTiltSlider != null) {
			this.wingTiltSlider.visible = onWingsTab;
			this.wingTiltSlider.active = onWingsTab;
		}
		if (this.uploadWingButton != null) {
			this.uploadWingButton.visible = onWingsTab;
			this.uploadWingButton.active = onWingsTab;
		}
		WingEntry selectedWing = this.wingGridWidget != null ? this.wingGridWidget.getSelectedEntry() : null;
		boolean wingAlreadyEquipped = selectedWing != null && selectedWing.id().equals(cfg.getSelectedWingId());
		if (this.equipWingButton != null) {
			this.equipWingButton.visible = onWingsTab;
			this.equipWingButton.active = onWingsTab && selectedWing != null && !wingAlreadyEquipped;
		}
		if (this.unequipWingButton != null) {
			this.unequipWingButton.visible = onWingsTab;
			this.unequipWingButton.active = onWingsTab && !cfg.getSelectedWingId().isEmpty();
		}
		if (this.wingGlidePreviewButton != null) {
			this.wingGlidePreviewButton.visible = onWingsTab;
			this.wingGlidePreviewButton.active = onWingsTab;
			this.wingGlidePreviewButton.setMessage(getWingGlideViewLabel());
		}
		if (this.deleteWingButton != null) {
			this.deleteWingButton.visible = onWingsTab;
			this.deleteWingButton.active = onWingsTab && selectedWing != null && selectedWing.isCustom();
		}

		// Companions tab visibility & state
		if (this.companionGridWidget != null) {
			this.companionGridWidget.visible = onCompanionsTab;
			this.companionGridWidget.active = onCompanionsTab;
		}
		if (this.companionColorStripWidget != null) {
			this.companionColorStripWidget.visible = onCompanionsTab;
			this.companionColorStripWidget.active = onCompanionsTab;
		}
		if (this.companionScaleSlider != null) {
			this.companionScaleSlider.visible = onCompanionsTab;
			this.companionScaleSlider.active = onCompanionsTab;
		}
		if (this.companionAnchorButton != null) {
			this.companionAnchorButton.visible = onCompanionsTab;
			this.companionAnchorButton.active = onCompanionsTab;
			this.companionAnchorButton.setMessage(getCompanionAnchorLabel());
		}
		if (this.uploadCompanionButton != null) {
			this.uploadCompanionButton.visible = onCompanionsTab;
			this.uploadCompanionButton.active = onCompanionsTab;
		}
		CompanionEntry selectedComp = this.companionGridWidget != null ? this.companionGridWidget.getSelectedEntry() : null;
		boolean compAlreadyEquipped = selectedComp != null && selectedComp.id().equals(cfg.getSelectedCompanionId());
		if (this.equipCompanionButton != null) {
			this.equipCompanionButton.visible = onCompanionsTab;
			this.equipCompanionButton.active = onCompanionsTab && selectedComp != null && !compAlreadyEquipped;
		}
		if (this.unequipCompanionButton != null) {
			this.unequipCompanionButton.visible = onCompanionsTab;
			this.unequipCompanionButton.active = onCompanionsTab && !cfg.getSelectedCompanionId().isEmpty();
		}
		if (this.deleteCompanionButton != null) {
			this.deleteCompanionButton.visible = onCompanionsTab;
			this.deleteCompanionButton.active = onCompanionsTab && selectedComp != null && selectedComp.isCustom();
		}
	}

	private Component getChatHeadsButtonLabel() {
		boolean on = ConfigManager.getInstance().getConfig().isShowChatHeads();
		return Component.translatable(
				on ? "gui.cgrknshdskins.button.chat_heads.on" : "gui.cgrknshdskins.button.chat_heads.off"
		);
	}

	private void toggleChatHeads() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setShowChatHeads(!cfg.isShowChatHeads());
		ConfigManager.getInstance().save();
		updateControlStates();
	}

	private Component getModelButtonLabel() {
		return Component.translatable(
				this.previewSlimModel
						? "gui.cgrknshdskins.button.model.slim"
						: "gui.cgrknshdskins.button.model.classic"
		);
	}

	private Component getCapeOrElytraViewLabel() {
		boolean elytra = this.previewWidget != null && this.previewWidget.isElytraPreviewMode();
		return Component.translatable(
				elytra ? "gui.cgrknshdskins.capes.button.view.elytra" : "gui.cgrknshdskins.capes.button.view.cape"
		);
	}

	private Component getWingGlideViewLabel() {
		boolean gliding = this.previewWidget != null && this.previewWidget.isElytraPreviewMode();
		return Component.translatable(
				gliding ? "gui.cgrknshdskins.wings.button.view.glide" : "gui.cgrknshdskins.wings.button.view.idle"
		);
	}

	private void toggleCapeOrElytraPreview() {
		if (this.previewWidget != null) {
			this.previewWidget.setElytraPreviewMode(!this.previewWidget.isElytraPreviewMode());
			this.previewWidget.animateToShowcaseAngle(PlayerPreviewWidget.BACK_CAPE_SHOWCASE_YAW);
		}
		updateControlStates();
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

	private void triggerSkinImportDialog() {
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
				this.previewSkinEntry = this.skinListWidget.getSelectedEntry();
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
			this.previewSkinEntry = this.skinListWidget.getSelectedEntry();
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

	private void triggerCapeUploadDialog() {
		setStatus(Component.translatable("gui.cgrknshdskins.capes.status.opening_dialog").getString(), VanillaUiDrawHelper.TEXT_GRAY);
		updateControlStates();

		CapeManager.openNativeCapeUploadDialog(result -> {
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

			CapeManager cm = CapeManager.getInstance();
			cm.refreshCapes();
			if (this.capeFilter == CapeFilter.OFFICIAL) {
				this.capeFilter = CapeFilter.ALL;
			}
			refreshCapeGridEntries(result.entry().id());
			this.previewHideCape = false;
			setStatus(result.message(), VanillaUiDrawHelper.TEXT_GREEN);
			updateControlStates();
		});
	}

	private void equipSelectedCape(CapeEntry entry) {
		if (entry == null) {
			return;
		}
		this.previewHideCape = false;
		if (CapeManager.getInstance().equipCape(entry)) {
			setStatus(
					Component.translatable("gui.cgrknshdskins.capes.status.equipped", entry.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_GREEN
			);
		} else {
			setStatus(
					Component.translatable("gui.cgrknshdskins.capes.status.equip_failed", entry.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_RED
			);
		}
		updateControlStates();
	}

	private void unequipCurrentCape() {
		CapeManager.getInstance().unequipCape();
		this.previewHideCape = true;
		setStatus(Component.translatable("gui.cgrknshdskins.capes.status.unequipped").getString(), VanillaUiDrawHelper.TEXT_YELLOW);
		updateControlStates();
	}

	private void deleteSelectedCustomCape() {
		if (this.capeGridWidget == null) {
			return;
		}
		CapeEntry selected = this.capeGridWidget.getSelectedEntry();
		if (selected == null || selected.official()) {
			return;
		}

		CapeManager cm = CapeManager.getInstance();
		if (cm.deleteCustomCape(selected)) {
			cm.refreshCapes();
			refreshCapeGridEntries(ConfigManager.getInstance().getConfig().getSelectedCapeId());
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.deleted", selected.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_YELLOW
			);
		} else {
			setStatus(
					Component.translatable("gui.cgrknshdskins.status.delete_failed", selected.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_RED
			);
		}
		updateControlStates();
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) {
			return;
		}

		if (this.activeTab == CustomizationTab.COMPANIONS) {
			int uploaded = 0;
			String lastId = null;
			String lastErr = null;
			for (Path path : paths) {
				CompanionManager.UploadResult res = CompanionManager.getInstance().importCustomCompanion(path);
				if (res.success() && res.entry() != null) {
					uploaded++;
					lastId = res.entry().id();
				} else if (!res.cancelled()) {
					lastErr = res.message();
				}
			}
			if (uploaded > 0) {
				this.companionGridWidget.setEntries(CompanionManager.getInstance().getAllCompanions(), lastId);
				this.previewCompanionEntry = this.companionGridWidget.getSelectedEntry();
				this.previewHideCompanion = false;
				setStatus(Component.translatable("gui.cgrknshdskins.status.dropped", uploaded).getString(), VanillaUiDrawHelper.TEXT_GREEN);
			} else if (lastErr != null) {
				setStatus(lastErr, VanillaUiDrawHelper.TEXT_RED);
			}
			updateControlStates();
			return;
		}

		if (this.activeTab == CustomizationTab.WINGS) {
			int uploaded = 0;
			String lastWingId = null;
			String lastErr = null;
			for (Path path : paths) {
				WingManager.UploadResult res = WingManager.getInstance().importCustomWing(path);
				if (res.success() && res.entry() != null) {
					uploaded++;
					lastWingId = res.entry().id();
				} else if (!res.cancelled()) {
					lastErr = res.message();
				}
			}
			if (uploaded > 0) {
				this.wingGridWidget.setEntries(WingManager.getInstance().getAllWings(), lastWingId);
				this.previewWingEntry = this.wingGridWidget.getSelectedEntry();
				this.previewHideWing = false;
				setStatus(
						Component.translatable("gui.cgrknshdskins.wings.status.dropped", uploaded).getString(),
						VanillaUiDrawHelper.TEXT_GREEN
				);
			} else if (lastErr != null) {
				setStatus(lastErr, VanillaUiDrawHelper.TEXT_RED);
			}
			updateControlStates();
			return;
		}

		if (this.activeTab == CustomizationTab.CAPES) {
			int uploaded = 0;
			String lastCapeId = null;
			String lastErr = null;
			for (Path path : paths) {
				CapeManager.UploadResult res = CapeManager.importCustomCapePng(path);
				if (res.success() && res.entry() != null) {
					uploaded++;
					lastCapeId = res.entry().id();
				} else if (!res.cancelled()) {
					lastErr = res.message();
				}
			}
			if (uploaded > 0) {
				CapeManager.getInstance().refreshCapes();
				if (this.capeFilter == CapeFilter.OFFICIAL) {
					this.capeFilter = CapeFilter.ALL;
				}
				refreshCapeGridEntries(lastCapeId);
				this.previewHideCape = false;
				setStatus(
						Component.translatable("gui.cgrknshdskins.capes.status.dropped", uploaded).getString(),
						VanillaUiDrawHelper.TEXT_GREEN
				);
			} else if (lastErr != null) {
				setStatus(lastErr, VanillaUiDrawHelper.TEXT_RED);
			}
			updateControlStates();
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
				this.previewSkinEntry = this.skinListWidget.getSelectedEntry();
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

	private WingRenderSettings supplyPreviewWingSettings() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		String wingId;
		if (this.activeTab == CustomizationTab.WINGS) {
			wingId = (this.previewHideWing || this.previewWingEntry == null) ? "" : this.previewWingEntry.id();
		} else {
			wingId = WingManager.getInstance().getSelectedWingId();
		}
		if (wingId == null || wingId.isEmpty()) {
			return WingRenderSettings.NONE;
		}
		return new WingRenderSettings(
				wingId,
				cfg.getWingColorRgb(),
				cfg.isWingChroma(),
				cfg.getWingScale(),
				cfg.getWingTilt()
		);
	}

	private CompanionRenderSettings supplyPreviewCompanionSettings() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		String compId;
		if (this.activeTab == CustomizationTab.COMPANIONS) {
			compId = (this.previewHideCompanion || this.previewCompanionEntry == null) ? "" : this.previewCompanionEntry.id();
		} else {
			compId = cfg.getSelectedCompanionId();
		}
		if (compId == null || compId.isEmpty()) {
			return CompanionRenderSettings.NONE;
		}
		return new CompanionRenderSettings(
				compId,
				cfg.getCompanionColorRgb(),
				cfg.isCompanionChroma(),
				cfg.getCompanionScale(),
				cfg.getCompanionAnchorSide()
		);
	}

	private Component getCompanionAnchorLabel() {
		CompanionAnchorSide side = ConfigManager.getInstance().getConfig().getCompanionAnchorSide();
		return Component.translatable("gui.cgrknshdskins.companions.anchor.button", Component.translatable(side.translationKey()));
	}

	private void cycleCompanionAnchor() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setCompanionAnchorSide(cfg.getCompanionAnchorSide().next());
		ConfigManager.getInstance().save();
		CloudflareSyncManager.getInstance().notifyLocalCosmeticsChanged();
		updateControlStates();
	}

	private void triggerCompanionUploadDialog() {
		setStatus(Component.translatable("gui.cgrknshdskins.status.opening_dialog").getString(), VanillaUiDrawHelper.TEXT_GRAY);
		updateControlStates();
		CompanionManager.getInstance().selectAndImportCompanionAsync(result -> {
			if (result.cancelled()) {
				setStatus("", VanillaUiDrawHelper.TEXT_GRAY);
			} else if (result.success() && result.entry() != null) {
				this.companionGridWidget.setEntries(CompanionManager.getInstance().getAllCompanions(), result.entry().id());
				this.previewCompanionEntry = this.companionGridWidget.getSelectedEntry();
				this.previewHideCompanion = false;
				setStatus(
						Component.translatable("gui.cgrknshdskins.companions.status.equipped", result.entry().effectiveName()).getString(),
						VanillaUiDrawHelper.TEXT_GREEN
				);
			} else {
				setStatus(result.message(), VanillaUiDrawHelper.TEXT_RED);
			}
			updateControlStates();
		});
	}

	private void equipSelectedCompanion(CompanionEntry entry) {
		if (entry == null) {
			return;
		}
		CompanionManager.getInstance().selectCompanion(entry.id());
		this.previewHideCompanion = false;
		setStatus(
				Component.translatable("gui.cgrknshdskins.companions.status.equipped", entry.effectiveName()).getString(),
				VanillaUiDrawHelper.TEXT_GREEN
		);
		updateControlStates();
	}

	private void unequipCurrentCompanion() {
		CompanionManager.getInstance().clearSelectedCompanion();
		this.previewHideCompanion = true;
		setStatus(Component.translatable("gui.cgrknshdskins.companions.status.unequipped").getString(), VanillaUiDrawHelper.TEXT_YELLOW);
		updateControlStates();
	}

	private void deleteSelectedCustomCompanion() {
		CompanionEntry selected = this.companionGridWidget != null ? this.companionGridWidget.getSelectedEntry() : null;
		if (selected == null || !selected.isCustom()) {
			return;
		}
		if (CompanionManager.getInstance().deleteCustomCompanion(selected.id())) {
			this.companionGridWidget.setEntries(CompanionManager.getInstance().getAllCompanions(), ConfigManager.getInstance().getConfig().getSelectedCompanionId());
			this.previewCompanionEntry = this.companionGridWidget.getSelectedEntry();
			setStatus(Component.translatable("gui.cgrknshdskins.status.deleted", selected.effectiveName()).getString(), VanillaUiDrawHelper.TEXT_YELLOW);
		}
		updateControlStates();
	}

	private void triggerWingUploadDialog() {
		setStatus(Component.translatable("gui.cgrknshdskins.status.opening_dialog").getString(), VanillaUiDrawHelper.TEXT_GRAY);
		updateControlStates();

		WingManager.getInstance().selectAndImportWingAsync(result -> {
			if (result.cancelled()) {
				setStatus("", VanillaUiDrawHelper.TEXT_GRAY);
			} else if (result.success() && result.entry() != null) {
				this.wingGridWidget.setEntries(WingManager.getInstance().getAllWings(), result.entry().id());
				this.previewWingEntry = this.wingGridWidget.getSelectedEntry();
				this.previewHideWing = false;
				setStatus(
						Component.translatable("gui.cgrknshdskins.wings.status.equipped", result.entry().displayName()).getString(),
						VanillaUiDrawHelper.TEXT_GREEN
				);
			} else {
				setStatus(result.message(), VanillaUiDrawHelper.TEXT_RED);
			}
			updateControlStates();
		});
	}

	private void equipSelectedWing(WingEntry entry) {
		if (entry == null) {
			return;
		}
		WingManager.getInstance().selectWing(entry.id());
		this.previewHideWing = false;
		setStatus(
				Component.translatable("gui.cgrknshdskins.wings.status.equipped", entry.displayName()).getString(),
				VanillaUiDrawHelper.TEXT_GREEN
		);
		updateControlStates();
	}

	private void unequipCurrentWing() {
		WingManager.getInstance().clearSelectedWing();
		this.previewHideWing = true;
		setStatus(Component.translatable("gui.cgrknshdskins.wings.status.unequipped").getString(), VanillaUiDrawHelper.TEXT_YELLOW);
		updateControlStates();
	}

	private void deleteSelectedCustomWing() {
		WingEntry selected = this.wingGridWidget != null ? this.wingGridWidget.getSelectedEntry() : null;
		if (selected == null || !selected.isCustom()) {
			return;
		}
		if (WingManager.getInstance().deleteCustomWing(selected.id())) {
			this.wingGridWidget.setEntries(WingManager.getInstance().getAllWings(), WingManager.getInstance().getSelectedWingId());
			this.previewWingEntry = this.wingGridWidget.getSelectedEntry();
			setStatus(
					Component.translatable("gui.cgrknshdskins.wings.status.deleted", selected.displayName()).getString(),
					VanillaUiDrawHelper.TEXT_YELLOW
			);
		}
		updateControlStates();
	}

	private PlayerSkin supplyPreviewSkin() {
		CapeEntry capeForPreview = (this.activeTab == CustomizationTab.CAPES) ? this.previewCapeEntry : null;
		return HdSkinManager.getInstance().buildPreviewPlayerSkin(
				this.previewSkinEntry,
				capeForPreview,
				this.previewHideCape,
				this.previewSlimModel
		);
	}

	private String buildPreviewCaption() {
		if (this.activeTab == CustomizationTab.COMPANIONS) {
			if (this.previewCompanionEntry != null && !this.previewHideCompanion) {
				return this.previewCompanionEntry.effectiveName() + " • 3D";
			}
			return Component.translatable("gui.cgrknshdskins.companions.no_companion").getString();
		}
		if (this.activeTab == CustomizationTab.WINGS) {
			if (this.previewWingEntry != null && !this.previewHideWing) {
				return this.previewWingEntry.displayName() + " • 3D";
			}
			return Component.translatable("gui.cgrknshdskins.wings.no_wing").getString();
		}
		if (this.activeTab == CustomizationTab.CAPES) {
			String modeTag = (this.previewWidget != null && this.previewWidget.isElytraPreviewMode()) ? "Elytra" : "Cape";
			if (this.previewCapeEntry != null && !this.previewHideCape) {
				return this.previewCapeEntry.displayName() + " [" + this.previewCapeEntry.effectiveBadge() + "] • " + modeTag;
			}
			return Component.translatable("gui.cgrknshdskins.capes.no_cape").getString();
		}

		String modelTag = this.previewSlimModel ? "Slim (3px)" : "Classic (4px)";
		if (this.previewSkinEntry != null) {
			return this.previewSkinEntry.displayName() + " [" + this.previewSkinEntry.resolutionBadge() + "] • " + modelTag;
		}
		return Component.translatable("gui.cgrknshdskins.preview.default_skin").getString() + " • " + modelTag;
	}

	private void setStatus(String message, int color) {
		this.statusMessage = message == null ? "" : message;
		this.statusColor = color;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int contentWidth = this.leftPanelWidth + PANEL_GAP + this.rightPanelWidth;
		int contentLeft = this.leftPanelX;

		// Top Header Bar with centered Minecraft Update-style "CGRKN'S COSMETICS" Title Banner + top padding
		graphics.fill(0, 0, this.width, TOP_BAR_HEIGHT, 0xB0080808);
		graphics.fill(0, TOP_BAR_HEIGHT - 1, this.width, TOP_BAR_HEIGHT, VanillaUiDrawHelper.COLOR_BEVEL_MID);

		int bannerTopPad = 6;
		int bannerHeight = TOP_BAR_HEIGHT - bannerTopPad - 5; // 37px tall crisp banner
		int bannerWidth = Math.round(bannerHeight * ((float) TITLE_BANNER_TEX_WIDTH / (float) TITLE_BANNER_TEX_HEIGHT));
		int bannerX = (this.width - bannerWidth) / 2;
		graphics.blit(
				TITLE_BANNER_TEXTURE,
				bannerX,
				bannerTopPad,
				bannerX + bannerWidth,
				bannerTopPad + bannerHeight,
				0.0f,
				1.0f,
				0.0f,
				1.0f
		);

		// Left Panel Frame & Header
		VanillaUiDrawHelper.drawVanillaPanel(graphics, this.leftPanelX, this.leftPanelY, this.leftPanelWidth, this.leftPanelHeight);
		String previewTitleKey = switch (this.activeTab) {
			case CAPES -> "gui.cgrknshdskins.preview.header_cape";
			case WINGS -> "gui.cgrknshdskins.preview.header_wings";
			case COMPANIONS -> "gui.cgrknshdskins.preview.header_companions";
			default -> "gui.cgrknshdskins.preview.header";
		};
		Component previewTitle = Component.translatable(previewTitleKey);
		graphics.centeredText(this.font, previewTitle, this.leftPanelX + this.leftPanelWidth / 2, this.leftPanelY + 6, VanillaUiDrawHelper.TEXT_GRAY);

		// Right Panel Frame
		VanillaUiDrawHelper.drawVanillaPanel(graphics, this.rightPanelX, this.rightPanelY, this.rightPanelWidth, this.rightPanelHeight);

		// Bottom Footer Bar
		int footerTop = this.height - BOTTOM_BAR_HEIGHT;
		graphics.fill(0, footerTop, this.width, this.height, 0xA8080808);
		graphics.fill(0, footerTop, this.width, footerTop + 1, VanillaUiDrawHelper.COLOR_BEVEL_MID);

		String defaultHintKey = switch (this.activeTab) {
			case CAPES -> "gui.cgrknshdskins.capes.footer.hint";
			case WINGS -> "gui.cgrknshdskins.wings.footer.hint";
			case COMPANIONS -> "gui.cgrknshdskins.companions.footer.hint";
			default -> "gui.cgrknshdskins.footer.hint";
		};
		String footerInfo = !this.statusMessage.isEmpty()
				? this.statusMessage
				: Component.translatable(defaultHintKey).getString();
		int footerColor = !this.statusMessage.isEmpty() ? this.statusColor : VanillaUiDrawHelper.TEXT_DARK_GRAY;
		String clippedFooter = this.font.plainSubstrByWidth(footerInfo, Math.max(60, contentWidth - 106));
		graphics.text(this.font, clippedFooter, contentLeft, footerTop + 10, footerColor, true);

		// Render child widgets
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);

		// Active tab connector highlight
		Button currentTabBtn = switch (this.activeTab) {
			case SKINS -> this.skinsTabButton;
			case CAPES -> this.capesTabButton;
			case WINGS -> this.wingsTabButton;
			case COMPANIONS -> this.companionsTabButton;
		};
		if (currentTabBtn != null) {
			graphics.fill(currentTabBtn.getX() + 1, currentTabBtn.getBottom(), currentTabBtn.getRight() - 1, this.rightPanelY + 2, 0xFFE0E0E0);
		}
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
		HdSkinManager.getInstance().releasePreviewTextures();
		CapeManager.getInstance().releasePreviewTextures();
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
