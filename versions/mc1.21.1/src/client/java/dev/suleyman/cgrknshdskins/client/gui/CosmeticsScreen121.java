package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.client.CgrknSHdSkinsClient;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge.CompanionItem;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge.WingItem;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.Function;

/**
 * Complete Vanilla-styled Cgrkn's Cosmetics Screen for Minecraft 1.21.x
 * (Skins | Capes | 3D Wings | Floating 3D Companions + 3D Wardrobe Room + 3D Photo Studio).
 */
public final class CosmeticsScreen121 extends Screen {
	private static final ResourceLocation TITLE_BANNER = CgrknSHdSkins.id("textures/gui/title_banner.png");
	private static final int TOP_BAR_H = 48;
	private static final int BOTTOM_BAR_H = 28;
	private static final int TAB_H = 20;

	private static final int[] COLOR_SWATCHES = {
			0x38B8FF, 0xFFFFFF, 0xFFC845, 0xEE2B3B, 0xFF7E29, 0x2EE6A8, 0xA84CFF, 0xFF7EB6, 0x3C445C
	};

	private enum Tab { SKINS, CAPES, WINGS, COMPANIONS }

	private final Screen parent;
	private Tab activeTab = Tab.SKINS;

	private int leftX, leftY, leftW, leftH;
	private int rightX, rightY, rightW, rightH;
	private int listX, listY, listW, listH;
	private int colorStripY;

	private float previewYaw = 25.0F;
	private float previewPitch = -6.0F;
	private boolean draggingPreview = false;

	private int selectedSkinIdx = 0;
	private int selectedCapeIdx = 0;
	private int selectedWingIdx = 0;
	private int selectedCompIdx = 0;
	private double scrollAmount = 0.0;

	private Button skinsTabBtn, capesTabBtn, wingsTabBtn, companionsTabBtn;
	private Button importBtn, equipBtn, unequipBtn, modelOrResetBtn, deleteCustomBtn, compAnchorBtn;
	private LiveSlider scaleSlider, tiltSlider, compScaleSlider;

	private String statusMsg = "";
	private int statusColor = VanillaDraw121.TEXT_GRAY;

	public CosmeticsScreen121(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
		bridge.refreshAllCatalogs();
		ModConfig cfg = ConfigManager.getInstance().getConfig();

		int contentW = Math.min(476, this.width - 24);
		int contentLeft = (this.width - contentW) / 2;
		int contentTop = TOP_BAR_H + 4;
		int contentH = Math.max(160, this.height - TOP_BAR_H - BOTTOM_BAR_H - 8);

		this.leftW = Math.clamp((int) (contentW * 0.35F), 132, 172);
		this.leftX = contentLeft;
		this.leftY = contentTop;
		this.leftH = contentH;

		this.rightX = this.leftX + this.leftW + 8;
		this.rightW = contentW - this.leftW - 8;
		this.rightY = contentTop + TAB_H + 2;
		this.rightH = contentH - TAB_H - 2;

		// Top Bar: Sync & Options (left) + [3D Wardrobe Room] & [Photo Studio] (right)
		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.button.settings_sync"), b -> this.minecraft.setScreen(new CloudSyncScreen121(this)))
				.bounds(contentLeft, (TOP_BAR_H - 18) / 2, 92, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.settings_sync.tooltip")))
				.build());

		int studioW = 72;
		int wardrobeW = 82;
		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.button.wardrobe_room"), b -> this.minecraft.setScreen(new WardrobeRoomScreen121(this)))
				.bounds(contentLeft + contentW - studioW - 4 - wardrobeW, (TOP_BAR_H - 18) / 2, wardrobeW, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.wardrobe_room.tooltip")))
				.build());

		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.button.photo_studio"), b -> this.minecraft.setScreen(new PhotoStudioScreen121(this)))
				.bounds(contentLeft + contentW - studioW, (TOP_BAR_H - 18) / 2, studioW, 18)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.photo_studio.tooltip")))
				.build());

		// Reset pose button under 3D character preview
		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.button.reset_pose"), b -> {
			this.previewPitch = -6.0F;
			this.previewYaw = (this.activeTab == Tab.CAPES || this.activeTab == Tab.WINGS) ? 205.0F : 25.0F;
		}).bounds(this.leftX + 6, this.leftY + this.leftH - 24, this.leftW - 12, 18).build());

		// Tabs: Skins | Capes | Wings | Companions
		int tabGap = 3;
		int tabW = Math.min(72, (this.rightW - tabGap * 3) / 4);
		this.skinsTabBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.tab.skins"), b -> switchTab(Tab.SKINS)).bounds(this.rightX, contentTop, tabW, TAB_H).build());
		this.capesTabBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.tab.capes"), b -> switchTab(Tab.CAPES)).bounds(this.rightX + tabW + tabGap, contentTop, tabW, TAB_H).build());
		this.wingsTabBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.tab.wings"), b -> switchTab(Tab.WINGS)).bounds(this.rightX + (tabW + tabGap) * 2, contentTop, tabW, TAB_H).build());
		this.companionsTabBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.tab.companions"), b -> switchTab(Tab.COMPANIONS)).bounds(this.rightX + (tabW + tabGap) * 3, contentTop, this.rightW - (tabW + tabGap) * 3, TAB_H).build());

		int innerX = this.rightX + 6;
		int innerW = this.rightW - 12;
		int row2Y = this.rightY + this.rightH - 26;
		int row1Y = row2Y - 22;
		int gap = 4;
		int thirdW = (innerW - gap * 2) / 3;
		int halfW = (innerW - gap) / 2;

		this.colorStripY = row1Y - 40;
		this.scaleSlider = addRenderableWidget(new LiveSlider(innerX, row1Y - 21, halfW, 18, WingRenderSettings.MIN_SCALE, WingRenderSettings.MAX_SCALE, cfg.getWingScale(),
				v -> Component.translatable("gui.cgrknshdskins.wings.slider.scale", Math.round(v * 100.0F)),
				v -> ConfigManager.getInstance().getConfig().setWingScale((float) v)));

		this.tiltSlider = addRenderableWidget(new LiveSlider(innerX + halfW + gap, row1Y - 21, innerW - halfW - gap, 18, WingRenderSettings.MIN_TILT, WingRenderSettings.MAX_TILT, cfg.getWingTilt(),
				v -> Component.translatable("gui.cgrknshdskins.wings.slider.tilt", Math.round(v * 100.0F)),
				v -> ConfigManager.getInstance().getConfig().setWingTilt((float) v)));

		this.compScaleSlider = addRenderableWidget(new LiveSlider(innerX, row1Y - 21, halfW, 18, CompanionRenderSettings.MIN_SCALE, CompanionRenderSettings.MAX_SCALE, cfg.getCompanionScale(),
				v -> Component.translatable("gui.cgrknshdskins.companions.slider.scale", Math.round(v * 100.0F)),
				v -> ConfigManager.getInstance().getConfig().setCompanionScale((float) v)));

		this.compAnchorBtn = addRenderableWidget(Button.builder(compAnchorLabel(), b -> {
			ModConfig c = ConfigManager.getInstance().getConfig();
			c.setCompanionAnchorSide(c.getCompanionAnchorSide().next());
			ConfigManager.getInstance().save();
			VersionCosmeticsBridge.getInstance().publishLocalProfile();
			b.setMessage(compAnchorLabel());
		}).bounds(innerX + halfW + gap, row1Y - 21, innerW - halfW - gap, 18).build());

		this.importBtn = addRenderableWidget(Button.builder(Component.empty(), b -> onImportClicked()).bounds(innerX, row1Y, thirdW, 20).build());
		this.equipBtn = addRenderableWidget(Button.builder(Component.empty(), b -> onEquipClicked()).bounds(innerX + thirdW + gap, row1Y, thirdW, 20).build());
		this.unequipBtn = addRenderableWidget(Button.builder(Component.empty(), b -> onUnequipClicked()).bounds(innerX + (thirdW + gap) * 2, row1Y, innerW - (thirdW + gap) * 2, 20).build());

		this.modelOrResetBtn = addRenderableWidget(Button.builder(Component.empty(), b -> {
			ModConfig c = ConfigManager.getInstance().getConfig();
			c.setSlimModel(!c.isSlimModel());
			ConfigManager.getInstance().save();
			VersionCosmeticsBridge.getInstance().publishLocalProfile();
			refreshControls();
		}).bounds(innerX, row2Y, halfW, 20).build());

		this.deleteCustomBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.button.delete"), b -> onDeleteClicked()).bounds(innerX + halfW + gap, row2Y, innerW - halfW - gap, 20).build());

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(contentLeft + contentW - 96, this.height - BOTTOM_BAR_H + 4, 96, 20).build());

		refreshControls();
	}

	private Component compAnchorLabel() {
		CompanionAnchorSide side = ConfigManager.getInstance().getConfig().getCompanionAnchorSide();
		return Component.translatable("gui.cgrknshdskins.companions.anchor.button", Component.translatable(side.translationKey()));
	}

	private void switchTab(Tab tab) {
		this.activeTab = tab;
		this.scrollAmount = 0.0;
		this.previewYaw = (tab == Tab.CAPES || tab == Tab.WINGS) ? 205.0F : 25.0F;
		refreshControls();
	}

	private void refreshControls() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		boolean isSkins = this.activeTab == Tab.SKINS;
		boolean isCapes = this.activeTab == Tab.CAPES;
		boolean isWings = this.activeTab == Tab.WINGS;
		boolean isComps = this.activeTab == Tab.COMPANIONS;

		this.skinsTabBtn.active = !isSkins;
		this.capesTabBtn.active = !isCapes;
		this.wingsTabBtn.active = !isWings;
		this.companionsTabBtn.active = !isComps;

		this.scaleSlider.visible = isWings;
		this.tiltSlider.visible = isWings;
		this.compScaleSlider.visible = isComps;
		this.compAnchorBtn.visible = isComps;
		this.compAnchorBtn.setMessage(compAnchorLabel());

		int row1Y = this.rightY + this.rightH - 48;
		this.listX = this.rightX + 6;
		this.listY = this.rightY + 6;
		this.listW = this.rightW - 12;
		this.listH = Math.max(48, ((isWings || isComps) ? (this.colorStripY - 3) : (row1Y - 4)) - this.listY);

		this.importBtn.setMessage(Component.translatable(switch (this.activeTab) {
			case SKINS -> "gui.cgrknshdskins.button.import";
			case CAPES -> "gui.cgrknshdskins.capes.button.upload";
			case WINGS -> "gui.cgrknshdskins.wings.button.upload";
			case COMPANIONS -> "gui.cgrknshdskins.companions.button.upload";
		}));
		this.equipBtn.setMessage(Component.translatable(switch (this.activeTab) {
			case SKINS -> "gui.cgrknshdskins.button.apply";
			case CAPES -> "gui.cgrknshdskins.capes.button.equip";
			case WINGS -> "gui.cgrknshdskins.wings.button.equip";
			case COMPANIONS -> "gui.cgrknshdskins.companions.button.equip";
		}));
		this.unequipBtn.setMessage(Component.translatable(switch (this.activeTab) {
			case SKINS -> "gui.cgrknshdskins.button.reset_default";
			case CAPES -> "gui.cgrknshdskins.capes.button.unequip";
			case WINGS -> "gui.cgrknshdskins.wings.button.unequip";
			case COMPANIONS -> "gui.cgrknshdskins.companions.button.unequip";
		}));

		this.modelOrResetBtn.visible = isSkins;
		this.modelOrResetBtn.setMessage(Component.translatable(cfg.isSlimModel() ? "gui.cgrknshdskins.button.model.slim" : "gui.cgrknshdskins.button.model.classic"));
	}

	private void onImportClicked() {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		ConfigManager cm = ConfigManager.getInstance();
		switch (this.activeTab) {
			case SKINS -> br.pickAndImportFileAsync(cm.getSkinsDir(), "Select HD Skin PNG", br::importSkinFile, this::handleImportResult);
			case CAPES -> br.pickAndImportFileAsync(cm.getCustomCapesDir(), "Select HD Cape PNG", br::importCustomCapeFile, this::handleImportResult);
			case WINGS -> br.pickAndImportFileAsync(cm.getWingsCustomDirectory(), "Select Wing PNG", br::importCustomWingFile, this::handleImportResult);
			case COMPANIONS -> br.pickAndImportFileAsync(cm.getCompanionsCustomDirectory(), "Select Mini Companion Skin PNG", br::importCustomCompanionFile, this::handleImportResult);
		}
	}

	private void handleImportResult(String res) {
		if (res == null || res.isEmpty()) return;
		if (res.startsWith("ERR:")) {
			this.statusMsg = res.substring(4);
			this.statusColor = VanillaDraw121.TEXT_RED;
		} else {
			this.statusMsg = "Yüklendi: " + res;
			this.statusColor = VanillaDraw121.TEXT_GREEN;
		}
		refreshControls();
	}

	private void onEquipClicked() {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		if (this.activeTab == Tab.SKINS) {
			List<SkinEntry> list = br.getSkins();
			if (this.selectedSkinIdx >= 0 && this.selectedSkinIdx < list.size()) {
				cfg.setSelectedSkinFile(list.get(this.selectedSkinIdx).fileName());
				cfg.setSkinOverrideEnabled(true);
				ConfigManager.getInstance().save();
				br.publishLocalProfile();
			}
		} else if (this.activeTab == Tab.CAPES) {
			List<CapeEntry> list = br.getAllCapes();
			if (this.selectedCapeIdx >= 0 && this.selectedCapeIdx < list.size()) {
				cfg.setSelectedCapeId(list.get(this.selectedCapeIdx).id());
				ConfigManager.getInstance().save();
				br.publishLocalProfile();
			}
		} else if (this.activeTab == Tab.WINGS) {
			List<WingItem> list = br.getWings();
			if (this.selectedWingIdx >= 0 && this.selectedWingIdx < list.size()) {
				cfg.setSelectedWingId(list.get(this.selectedWingIdx).id());
				ConfigManager.getInstance().save();
				br.publishLocalProfile();
			}
		} else {
			List<CompanionItem> list = br.getCompanions();
			if (this.selectedCompIdx >= 0 && this.selectedCompIdx < list.size()) {
				cfg.setSelectedCompanionId(list.get(this.selectedCompIdx).id());
				ConfigManager.getInstance().save();
				br.publishLocalProfile();
			}
		}
	}

	private void onUnequipClicked() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		switch (this.activeTab) {
			case SKINS -> cfg.setSkinOverrideEnabled(false);
			case CAPES -> cfg.setSelectedCapeId("");
			case WINGS -> cfg.setSelectedWingId("");
			case COMPANIONS -> cfg.setSelectedCompanionId("");
		}
		ConfigManager.getInstance().save();
		VersionCosmeticsBridge.getInstance().publishLocalProfile();
	}

	private void onDeleteClicked() {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		try {
			if (this.activeTab == Tab.SKINS) {
				List<SkinEntry> list = br.getSkins();
				if (this.selectedSkinIdx >= 0 && this.selectedSkinIdx < list.size()) {
					Files.deleteIfExists(list.get(this.selectedSkinIdx).path());
					br.refreshSkins();
				}
			} else if (this.activeTab == Tab.CAPES) {
				List<CapeEntry> list = br.getAllCapes();
				if (this.selectedCapeIdx >= 0 && this.selectedCapeIdx < list.size() && !list.get(this.selectedCapeIdx).official()) {
					Files.deleteIfExists(list.get(this.selectedCapeIdx).localFile());
					br.refreshCapes();
				}
			} else if (this.activeTab == Tab.WINGS) {
				List<WingItem> list = br.getWings();
				if (this.selectedWingIdx >= 0 && this.selectedWingIdx < list.size() && !list.get(this.selectedWingIdx).preset()) {
					Files.deleteIfExists(list.get(this.selectedWingIdx).customFile());
					br.refreshWings();
				}
			} else {
				List<CompanionItem> list = br.getCompanions();
				if (this.selectedCompIdx >= 0 && this.selectedCompIdx < list.size() && !list.get(this.selectedCompIdx).preset()) {
					Files.deleteIfExists(list.get(this.selectedCompIdx).customFile());
					br.refreshCompanions();
				}
			}
		} catch (IOException ignored) {
		}
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) return;
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		for (Path p : paths) {
			String r = switch (this.activeTab) {
				case SKINS -> br.importSkinFile(p);
				case CAPES -> br.importCustomCapeFile(p);
				case WINGS -> br.importCustomWingFile(p);
				case COMPANIONS -> br.importCustomCompanionFile(p);
			};
			handleImportResult(r);
		}
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		g.fill(0, 0, this.width, TOP_BAR_H, 0xB0080808);
		g.fill(0, TOP_BAR_H - 1, this.width, TOP_BAR_H, VanillaDraw121.COLOR_BEVEL_MID);
		int bh = TOP_BAR_H - 11;
		int bw = Math.round(bh * (1024.0F / 351.0F));
		VanillaDraw121.drawNormalizedBlit(g, TITLE_BANNER, (this.width - bw) / 2, 6, bw, bh, 0.0F, 1.0F, 0.0F, 1.0F, 0xFFFFFFFF);

		VanillaDraw121.drawVanillaPanel(g, this.leftX, this.leftY, this.leftW, this.leftH);
		String headerKey = switch (this.activeTab) {
			case CAPES -> "gui.cgrknshdskins.preview.header_cape";
			case WINGS -> "gui.cgrknshdskins.preview.header_wings";
			case COMPANIONS -> "gui.cgrknshdskins.preview.header_companions";
			default -> "gui.cgrknshdskins.preview.header";
		};
		g.drawCenteredString(this.font, Component.translatable(headerKey), this.leftX + this.leftW / 2, this.leftY + 6, VanillaDraw121.TEXT_GRAY);
		int vx = this.leftX + 6, vy = this.leftY + 18, vw = this.leftW - 12, vh = this.leftH - 46;
		VanillaDraw121.drawSunkenBox(g, vx, vy, vw, vh);
		render3dPlayerEntity(g, vx + 2, vy + 4, vx + vw - 2, vy + vh - 16);
		g.drawCenteredString(this.font, Component.translatable("gui.cgrknshdskins.preview.drag_hint"), vx + vw / 2, vy + vh - 12, VanillaDraw121.TEXT_DARK_GRAY);

		VanillaDraw121.drawVanillaPanel(g, this.rightX, this.rightY, this.rightW, this.rightH);
		VanillaDraw121.drawSunkenBox(g, this.listX, this.listY, this.listW, this.listH);
		renderActiveCatalogList(g, mouseX, mouseY);

		if (this.activeTab == Tab.WINGS || this.activeTab == Tab.COMPANIONS) {
			renderColorSwatches(g, this.activeTab == Tab.COMPANIONS);
		}

		int fy = this.height - BOTTOM_BAR_H;
		g.fill(0, fy, this.width, this.height, 0xA8080808);
		g.fill(0, fy, this.width, fy + 1, VanillaDraw121.COLOR_BEVEL_MID);
		String hintKey = switch (this.activeTab) {
			case CAPES -> "gui.cgrknshdskins.capes.footer.hint";
			case WINGS -> "gui.cgrknshdskins.wings.footer.hint";
			case COMPANIONS -> "gui.cgrknshdskins.companions.footer.hint";
			default -> "gui.cgrknshdskins.footer.hint";
		};
		String footer = !this.statusMsg.isEmpty() ? this.statusMsg : Component.translatable(hintKey).getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(footer, Math.max(80, this.width - 140)), this.leftX, fy + 10, !this.statusMsg.isEmpty() ? this.statusColor : VanillaDraw121.TEXT_DARK_GRAY, true);

		super.render(g, mouseX, mouseY, partialTick);
	}

	private void render3dPlayerEntity(GuiGraphics g, int x0, int y0, int x1, int y1) {
		if (this.minecraft == null || this.minecraft.player == null) return;
		float scale = (y1 - y0) * 0.40F;
		Quaternionf poseRot = new Quaternionf()
				.rotateZ((float) Math.PI)
				.rotateX((float) Math.toRadians(this.previewPitch))
				.rotateY((float) Math.toRadians(180.0F - this.previewYaw));
		Quaternionf camRot = new Quaternionf().rotateX((float) Math.toRadians(this.previewPitch));
		float savedBody = this.minecraft.player.yBodyRot;
		float savedHead = this.minecraft.player.yHeadRot;
		float savedY = this.minecraft.player.getYRot();
		float savedX = this.minecraft.player.getXRot();
		this.minecraft.player.yBodyRot = 0.0F;
		this.minecraft.player.setYRot(0.0F);
		this.minecraft.player.yHeadRot = 0.0F;
		this.minecraft.player.setXRot(0.0F);
		g.enableScissor(x0, y0, x1, y1);
		InventoryScreen.renderEntityInInventory(g, (x0 + x1) / 2.0F, (y0 + y1) / 2.0F, scale, new Vector3f(0.0F, 0.95F, 0.0F), poseRot, camRot, this.minecraft.player);
		g.disableScissor();
		this.minecraft.player.yBodyRot = savedBody;
		this.minecraft.player.setYRot(savedY);
		this.minecraft.player.yHeadRot = savedHead;
		this.minecraft.player.setXRot(savedX);
	}

	private void renderActiveCatalogList(GuiGraphics g, int mouseX, int mouseY) {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		g.enableScissor(this.listX + 1, this.listY + 2, this.listX + this.listW - 1, this.listY + this.listH - 2);

		if (this.activeTab == Tab.SKINS) {
			List<SkinEntry> skins = br.getSkins();
			int rowH = 30;
			for (int i = 0; i < skins.size(); i++) {
				int ry = this.listY + 4 + i * (rowH + 3) - (int) this.scrollAmount;
				if (ry + rowH < this.listY || ry > this.listY + this.listH) continue;
				SkinEntry e = skins.get(i);
				boolean sel = (i == this.selectedSkinIdx);
				boolean eq = cfg.isSkinOverrideEnabled() && e.fileName().equals(cfg.getSelectedSkinFile());
				g.fill(this.listX + 4, ry, this.listX + this.listW - 4, ry + rowH, sel ? 0xD0262626 : 0x90121212);
				g.renderOutline(this.listX + 4, ry, this.listW - 8, rowH, eq ? VanillaDraw121.TEXT_GREEN : (sel ? VanillaDraw121.COLOR_SELECTION_BORDER : VanillaDraw121.COLOR_BEVEL_DARK));
				VanillaDraw121.drawSkinFaceThumbnail(g, br.getOrUploadSkinTexture(e), this.listX + 9, ry + 4, 22);
				g.drawString(this.font, e.displayName(), this.listX + 38, ry + 6, VanillaDraw121.TEXT_WHITE, true);
				g.drawString(this.font, e.resolutionBadge(), this.listX + 38, ry + 17, VanillaDraw121.badgeColorForResolution(e.width()), true);
			}
		} else if (this.activeTab == Tab.CAPES) {
			List<CapeEntry> capes = br.getAllCapes();
			int cols = Math.max(2, (this.listW - 8) / 82);
			int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
			int cardH = 62;
			for (int i = 0; i < capes.size(); i++) {
				int col = i % cols, row = i / cols;
				int cx = this.listX + 4 + col * (cardW + 4);
				int cy = this.listY + 4 + row * (cardH + 4) - (int) this.scrollAmount;
				if (cy + cardH < this.listY || cy > this.listY + this.listH) continue;
				CapeEntry e = capes.get(i);
				boolean sel = (i == this.selectedCapeIdx);
				boolean eq = e.id().equals(cfg.getSelectedCapeId());
				g.fill(cx, cy, cx + cardW, cy + cardH, sel ? 0xD0262626 : 0x90121212);
				g.renderOutline(cx, cy, cardW, cardH, eq ? VanillaDraw121.TEXT_GREEN : (sel ? VanillaDraw121.COLOR_SELECTION_BORDER : VanillaDraw121.COLOR_BEVEL_DARK));
				VanillaDraw121.drawCapeFrontThumbnail(g, br.getOrRequestCapeTexture(e), cx + (cardW - 20) / 2, cy + 5, 20, 32);
				g.drawCenteredString(this.font, this.font.plainSubstrByWidth(e.displayName(), cardW - 4), cx + cardW / 2, cy + 40, VanillaDraw121.TEXT_WHITE);
				g.drawCenteredString(this.font, e.effectiveBadge(), cx + cardW / 2, cy + 50, VanillaDraw121.TEXT_YELLOW);
			}
		} else if (this.activeTab == Tab.WINGS) {
			List<WingItem> wings = br.getWings();
			int cols = Math.max(2, (this.listW - 8) / 86);
			int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
			int cardH = 60;
			int liveTint = cfg.buildLocalWingSettings().resolveArgbColor();
			for (int i = 0; i < wings.size(); i++) {
				int col = i % cols, row = i / cols;
				int cx = this.listX + 4 + col * (cardW + 4);
				int cy = this.listY + 4 + row * (cardH + 4) - (int) this.scrollAmount;
				if (cy + cardH < this.listY || cy > this.listY + this.listH) continue;
				WingItem e = wings.get(i);
				boolean sel = (i == this.selectedWingIdx);
				boolean eq = e.id().equals(cfg.getSelectedWingId());
				g.fill(cx, cy, cx + cardW, cy + cardH, sel ? 0xD0262626 : 0x90121212);
				g.renderOutline(cx, cy, cardW, cardH, eq ? VanillaDraw121.TEXT_GREEN : (sel ? VanillaDraw121.COLOR_SELECTION_BORDER : VanillaDraw121.COLOR_BEVEL_DARK));
				int iw = 36, ih = 26, ix = cx + (cardW - iw) / 2, iy = cy + 5;
				VanillaDraw121.drawSunkenBox(g, ix - 1, iy - 1, iw + 2, ih + 2);
				ResourceLocation wt = br.resolveWingTexture(e.id());
				if (wt != null) {
					if (e.preset()) {
						VanillaDraw121.drawNormalizedBlit(g, wt, ix, iy, iw, ih, 0.0F, 48.0F / 64.0F, 6.0F / 64.0F, 42.0F / 64.0F, liveTint);
					} else {
						VanillaDraw121.drawNormalizedBlit(g, wt, ix, iy, iw, ih, 0.0F, 1.0F, 0.0F, 1.0F, liveTint);
					}
				}
				g.drawCenteredString(this.font, this.font.plainSubstrByWidth(e.displayName(), cardW - 4), cx + cardW / 2, cy + 36, VanillaDraw121.TEXT_WHITE);
				String bKey = switch (e.style()) {
					case SCULPTED_DRAGON -> "gui.cgrknshdskins.wings.badge.dragon";
					case SCULPTED_VOXEL -> "gui.cgrknshdskins.wings.badge.voxel";
					case SCULPTED_CRYSTAL -> "gui.cgrknshdskins.wings.badge.crystal";
					case PIXEL_FEATHER -> "gui.cgrknshdskins.wings.badge.pixel";
				};
				g.drawCenteredString(this.font, e.preset() ? Component.translatable(bKey).getString() : (e.width() + "x" + e.height()), cx + cardW / 2, cy + 47, liveTint);
			}
		} else {
			List<CompanionItem> comps = br.getCompanions();
			int cols = Math.max(2, (this.listW - 8) / 86);
			int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
			int cardH = 60;
			int liveTint = cfg.buildLocalCompanionSettings().resolveArgbColor();
			ResourceLocation ownSkin = (this.minecraft != null && this.minecraft.player != null) ? this.minecraft.player.getSkin().texture() : null;

			for (int i = 0; i < comps.size(); i++) {
				int col = i % cols, row = i / cols;
				int cx = this.listX + 4 + col * (cardW + 4);
				int cy = this.listY + 4 + row * (cardH + 4) - (int) this.scrollAmount;
				if (cy + cardH < this.listY || cy > this.listY + this.listH) continue;
				CompanionItem e = comps.get(i);
				boolean sel = (i == this.selectedCompIdx);
				boolean eq = e.id().equals(cfg.getSelectedCompanionId());
				g.fill(cx, cy, cx + cardW, cy + cardH, sel ? 0xD0262626 : 0x90121212);
				g.renderOutline(cx, cy, cardW, cardH, eq ? VanillaDraw121.TEXT_GREEN : (sel ? VanillaDraw121.COLOR_SELECTION_BORDER : VanillaDraw121.COLOR_BEVEL_DARK));
				int iconS = 24, ix = cx + (cardW - iconS) / 2, iy = cy + 5;
				if (e.iconTileIndex() < 0) {
					ResourceLocation dollTex = br.resolveCompanionDollSkinTexture(e.id(), ownSkin);
					VanillaDraw121.drawSkinFaceThumbnail(g, dollTex, ix, iy, iconS);
				} else {
					VanillaDraw121.drawSunkenBox(g, ix - 1, iy - 1, iconS + 2, iconS + 2);
					float u0 = (e.iconTileIndex() * 16.0F) / 64.0F;
					float u1 = ((e.iconTileIndex() + 1) * 16.0F) / 64.0F;
					VanillaDraw121.drawNormalizedBlit(g, VersionCosmeticsBridge.CREATURES_ATLAS, ix, iy, iconS, iconS, u0, u1, 32.0F / 64.0F, 48.0F / 64.0F, liveTint);
				}
				g.drawCenteredString(this.font, this.font.plainSubstrByWidth(e.effectiveName(), cardW - 4), cx + cardW / 2, cy + 34, VanillaDraw121.TEXT_WHITE);
				g.drawCenteredString(this.font, e.badgeText(), cx + cardW / 2, cy + 45, e.isMiniMe() ? VanillaDraw121.TEXT_YELLOW : liveTint);
			}
		}
		g.disableScissor();
	}

	private void renderColorSwatches(GuiGraphics g, boolean forCompanion) {
		Component lbl = Component.translatable("gui.cgrknshdskins.wings.color_label");
		int lw = this.font.width(lbl) + 6;
		g.drawString(this.font, lbl, this.listX + 1, this.colorStripY + 4, VanillaDraw121.TEXT_GRAY, true);

		int sx = this.listX + lw;
		int sw = Math.max(60, this.listW - lw);
		int slots = COLOR_SWATCHES.length + 1;
		int bw = Math.max(10, (sw - 2 * (slots - 1)) / slots);
		int bh = 14;
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		int activeRgb = forCompanion ? cfg.getCompanionColorRgb() : cfg.getWingColorRgb();
		boolean activeChroma = forCompanion ? cfg.isCompanionChroma() : cfg.isWingChroma();

		for (int i = 0; i < slots; i++) {
			int bx = sx + i * (bw + 2);
			boolean chroma = (i == COLOR_SWATCHES.length);
			boolean sel = chroma ? activeChroma : (!activeChroma && activeRgb == COLOR_SWATCHES[i]);
			if (chroma) {
				int q = Math.max(1, bw / 4);
				g.fill(bx, this.colorStripY + 1, bx + q, this.colorStripY + 1 + bh, 0xFFFF3B5C);
				g.fill(bx + q, this.colorStripY + 1, bx + q * 2, this.colorStripY + 1 + bh, 0xFFFFC83B);
				g.fill(bx + q * 2, this.colorStripY + 1, bx + q * 3, this.colorStripY + 1 + bh, 0xFF2EE68A);
				g.fill(bx + q * 3, this.colorStripY + 1, bx + bw, this.colorStripY + 1 + bh, 0xFF38B8FF);
				g.drawCenteredString(this.font, "✦", bx + bw / 2, this.colorStripY + 4, 0xFFFFFFFF);
			} else {
				g.fill(bx, this.colorStripY + 1, bx + bw, this.colorStripY + 1 + bh, 0xFF000000 | COLOR_SWATCHES[i]);
			}
			g.renderOutline(bx - 1, this.colorStripY, bw + 2, bh + 2, sel ? 0xFFFFFFFF : VanillaDraw121.COLOR_BEVEL_DARK);
		}
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0) {
			int vx = this.leftX + 6, vy = this.leftY + 18, vw = this.leftW - 12, vh = this.leftH - 46;
			if (mouseX >= vx && mouseX < vx + vw && mouseY >= vy && mouseY < vy + vh) {
				this.draggingPreview = true;
				return true;
			}
			if ((this.activeTab == Tab.WINGS || this.activeTab == Tab.COMPANIONS) && mouseY >= this.colorStripY && mouseY <= this.colorStripY + 16) {
				boolean forComp = (this.activeTab == Tab.COMPANIONS);
				int lw = this.font.width(Component.translatable("gui.cgrknshdskins.wings.color_label")) + 6;
				int sx = this.listX + lw;
				int sw = Math.max(60, this.listW - lw);
				int slots = COLOR_SWATCHES.length + 1;
				int bw = Math.max(10, (sw - 2 * (slots - 1)) / slots);
				for (int i = 0; i < slots; i++) {
					int bx = sx + i * (bw + 2);
					if (mouseX >= bx - 1 && mouseX <= bx + bw + 1) {
						ModConfig cfg = ConfigManager.getInstance().getConfig();
						if (i == COLOR_SWATCHES.length) {
							if (forComp) cfg.setCompanionChroma(true); else cfg.setWingChroma(true);
						} else {
							if (forComp) {
								cfg.setCompanionChroma(false);
								cfg.setCompanionColorRgb(COLOR_SWATCHES[i]);
							} else {
								cfg.setWingChroma(false);
								cfg.setWingColorRgb(COLOR_SWATCHES[i]);
							}
						}
						ConfigManager.getInstance().save();
						VersionCosmeticsBridge.getInstance().publishLocalProfile();
						return true;
					}
				}
			}
			if (mouseX >= this.listX && mouseX < this.listX + this.listW && mouseY >= this.listY && mouseY < this.listY + this.listH) {
				VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
				int relY = (int) (mouseY - (this.listY + 4) + this.scrollAmount);
				int relX = (int) (mouseX - (this.listX + 4));
				if (relY >= 0 && relX >= 0) {
					if (this.activeTab == Tab.SKINS) {
						int idx = relY / 33;
						if (idx >= 0 && idx < br.getSkins().size()) {
							this.selectedSkinIdx = idx;
							return true;
						}
					} else if (this.activeTab == Tab.CAPES) {
						int cols = Math.max(2, (this.listW - 8) / 82);
						int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
						int col = Math.min(cols - 1, relX / (cardW + 4));
						int idx = (relY / 66) * cols + col;
						if (idx >= 0 && idx < br.getAllCapes().size()) {
							this.selectedCapeIdx = idx;
							return true;
						}
					} else if (this.activeTab == Tab.WINGS) {
						int cols = Math.max(2, (this.listW - 8) / 86);
						int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
						int col = Math.min(cols - 1, relX / (cardW + 4));
						int idx = (relY / 64) * cols + col;
						if (idx >= 0 && idx < br.getWings().size()) {
							this.selectedWingIdx = idx;
							onEquipClicked();
							return true;
						}
					} else {
						int cols = Math.max(2, (this.listW - 8) / 86);
						int cardW = (this.listW - 8 - (cols - 1) * 4) / cols;
						int col = Math.min(cols - 1, relX / (cardW + 4));
						int idx = (relY / 64) * cols + col;
						if (idx >= 0 && idx < br.getCompanions().size()) {
							this.selectedCompIdx = idx;
							onEquipClicked();
							return true;
						}
					}
				}
			}
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		if (this.draggingPreview) {
			this.previewYaw = (this.previewYaw + (float) dragX * 2.2F) % 360.0F;
			this.previewPitch = Math.clamp(this.previewPitch - (float) dragY * 2.0F, -40.0F, 40.0F);
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.draggingPreview) {
			this.draggingPreview = false;
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (mouseX >= this.listX && mouseX < this.listX + this.listW && mouseY >= this.listY && mouseY < this.listY + this.listH) {
			this.scrollAmount = Math.max(0.0, this.scrollAmount - scrollY * 24.0);
			return true;
		}
		return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (CgrknSHdSkinsClient.openCustomizationKey != null && CgrknSHdSkinsClient.openCustomizationKey.matches(keyCode, scanCode)) {
			onClose();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(this.parent);
		}
	}

	private static final class LiveSlider extends AbstractSliderButton {
		private final float min, max;
		private final Function<Float, Component> fmt;
		private final DoubleConsumer onVal;

		LiveSlider(int x, int y, int w, int h, float min, float max, float cur, Function<Float, Component> fmt, DoubleConsumer onVal) {
			super(x, y, w, h, CommonComponents.EMPTY, Math.clamp((cur - min) / (double) (max - min), 0.0, 1.0));
			this.min = min;
			this.max = max;
			this.fmt = fmt;
			this.onVal = onVal;
			updateMessage();
		}

		private float actual() {
			return (float) (this.min + this.value * (this.max - this.min));
		}

		@Override
		protected void updateMessage() {
			setMessage(this.fmt.apply(actual()));
		}

		@Override
		protected void applyValue() {
			this.onVal.accept(actual());
		}

		@Override
		public void onRelease(double mouseX, double mouseY) {
			super.onRelease(mouseX, mouseY);
			ConfigManager.getInstance().save();
			VersionCosmeticsBridge.getInstance().publishLocalProfile();
		}
	}
}
