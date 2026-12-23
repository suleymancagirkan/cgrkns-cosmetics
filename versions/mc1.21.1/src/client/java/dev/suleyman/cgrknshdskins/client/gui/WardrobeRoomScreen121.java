package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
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
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobePreset;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobeRoomEngine;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobeRoomEngine.CharacterVisualData;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobeRoomEngine.FastTex;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobeRoomEngine.RoomRenderInput;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobeRoomEngine.RoomStation;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.util.FormattedCharSequence;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Interactive 3D Dressing & Wardrobe Room ("3B Giyinme & Dolap Odası") for Minecraft 1.21.x.
 */
public final class WardrobeRoomScreen121 extends Screen {
	private static final int ROOM_FB_W = 352;
	private static final int ROOM_FB_H = 204;
	private static final int TOP_H = 28;
	private static final int BOT_H = 24;

	private static final int[] COLOR_SWATCHES = {
			0x38B8FF, 0xFFFFFF, 0xFFC845, 0xEE2B3B, 0xFF7E29, 0x2EE6A8, 0xA84CFF, 0xFF7EB6, 0x3C445C
	};

	private final Screen parent;
	private final WardrobeRoomEngine roomEngine = new WardrobeRoomEngine(ROOM_FB_W, ROOM_FB_H);
	private final long startNanos = System.nanoTime();

	private NativeImage streamImage;
	private DynamicTexture streamDynamicTexture;
	private ResourceLocation streamTextureId;
	private long streamGen = 0L;

	private final Map<String, FastTex> fastSkinCache = new HashMap<>();
	private final Map<String, FastTex> fastCapeCache = new HashMap<>();
	private final Map<String, FastTex> fastWingCache = new HashMap<>();
	private final Map<String, FastTex> fastCompCache = new HashMap<>();
	private FastTex fallbackAccountSkin;
	private CharacterVisualData cachedPlayerVisual;
	private final CharacterVisualData[] cachedMannequins = new CharacterVisualData[4];
	private boolean visualsDirty = true;

	private RoomStation selectedStation = RoomStation.WARDROBE_CABINET;
	private RoomStation hoveredStation = RoomStation.NONE;
	private float camFocusX = 0.0F, camFocusY = 1.05F, camFocusZ = -0.45F;
	private float targetFocusX = 0.0F, targetFocusY = 1.05F, targetFocusZ = -0.45F;
	private float camYaw = 0.0F, targetCamYaw = 0.0F;
	private float camPitch = 13.0F, targetCamPitch = 13.0F;
	private float camDist = 4.25F, targetCamDist = 4.25F;
	private float playerTurntableYaw = 0.0F;
	private float wardrobeDoorOpen = 0.35F;
	private long lastFrameNanos = 0L;

	private boolean draggingRoom = false;
	private boolean draggingTurntable = false;
	private double pressStartX, pressStartY;
	private long lastClickMs = 0L;

	private int roomX, roomY, roomW, roomH;
	private int drawX, drawY, drawW, drawH;
	private int listX, listY, listW, listH;
	private double drawerScroll = 0.0;
	private String statusText = "";
	private int statusColor = VanillaDraw121.TEXT_GRAY;

	private Button actionBtn1, actionBtn2, actionBtn3, actionBtn4, actionBtn5;

	public WardrobeRoomScreen121(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.wardrobe.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		VersionCosmeticsBridge.getInstance().refreshAllCatalogs();
		ensureGpuStreamAllocated();
		this.visualsDirty = true;

		int margin = 8;
		int contentTop = TOP_H + 4;
		int contentH = Math.max(150, this.height - TOP_H - BOT_H - 8);
		int totalW = this.width - margin * 2;

		this.drawW = Math.clamp((int) (totalW * 0.33F), 148, 196);
		this.roomW = Math.max(160, totalW - this.drawW - 6);
		this.roomX = margin;
		this.roomY = contentTop;
		this.roomH = contentH;

		this.drawX = this.roomX + this.roomW + 6;
		this.drawY = contentTop;
		this.drawH = contentH;

		int bx = margin;
		int by = 5;
		bx = addQuickStationBtn(bx, by, 54, Component.translatable("gui.cgrknshdskins.wardrobe.overview"), this::focusOverview) + 3;
		bx = addQuickStationBtn(bx, by, 44, Component.translatable("gui.cgrknshdskins.tab.skins"), () -> selectStation(RoomStation.WARDROBE_CABINET)) + 3;
		bx = addQuickStationBtn(bx, by, 52, Component.translatable("gui.cgrknshdskins.tab.capes"), () -> selectStation(RoomStation.CAPE_STAND)) + 3;
		bx = addQuickStationBtn(bx, by, 48, Component.translatable("gui.cgrknshdskins.tab.wings"), () -> selectStation(RoomStation.WING_MOUNT)) + 3;
		bx = addQuickStationBtn(bx, by, 52, Component.translatable("gui.cgrknshdskins.tab.companions"), () -> selectStation(RoomStation.COMPANION_PEDESTAL)) + 6;
		for (int m = 0; m < 4; m++) {
			final RoomStation ms = RoomStation.fromMannequinIndex(m);
			bx = addQuickStationBtn(bx, by, 24, Component.literal("M" + (m + 1)), () -> selectStation(ms)) + 2;
		}

		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.wardrobe.classic_menu"), b -> onClose())
				.bounds(this.width - margin - 78, by, 78, 18)
				.build());

		int ix = this.drawX + 6;
		int iw = this.drawW - 12;
		int half1 = (iw - 4) / 2;
		int half2 = iw - half1 - 4;
		int r3Y = this.drawY + this.drawH - 24;
		int r2Y = r3Y - 21;
		int r1Y = r2Y - 21;

		this.actionBtn1 = addRenderableWidget(Button.builder(CommonComponents.EMPTY, b -> onDrawerAction(1)).bounds(ix, r1Y, iw, 19).build());
		this.actionBtn2 = addRenderableWidget(Button.builder(CommonComponents.EMPTY, b -> onDrawerAction(2)).bounds(ix, r2Y, half1, 19).build());
		this.actionBtn3 = addRenderableWidget(Button.builder(CommonComponents.EMPTY, b -> onDrawerAction(3)).bounds(ix + half1 + 4, r2Y, half2, 19).build());
		this.actionBtn4 = addRenderableWidget(Button.builder(CommonComponents.EMPTY, b -> onDrawerAction(4)).bounds(ix, r3Y, half1, 19).build());
		this.actionBtn5 = addRenderableWidget(Button.builder(CommonComponents.EMPTY, b -> onDrawerAction(5)).bounds(ix + half1 + 4, r3Y, half2, 19).build());

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
				.bounds(this.width - margin - 82, this.height - BOT_H + 3, 82, 18)
				.build());

		refreshDrawerButtons();
	}

	private int addQuickStationBtn(int x, int y, int w, Component label, Runnable action) {
		addRenderableWidget(Button.builder(label, b -> action.run()).bounds(x, y, w, 18).build());
		return x + w;
	}

	private void focusOverview() {
		this.targetFocusX = 0.0F;
		this.targetFocusY = 1.05F;
		this.targetFocusZ = -0.45F;
		this.targetCamYaw = 0.0F;
		this.targetCamPitch = 13.5F;
		this.targetCamDist = 4.35F;
	}

	private void selectStation(RoomStation station) {
		if (station == null || station == RoomStation.NONE) return;
		if (station == RoomStation.PLAYER_STAGE) {
			focusOverview();
			return;
		}
		this.selectedStation = station;
		this.drawerScroll = 0.0;
		this.targetFocusX = station.focusX();
		this.targetFocusY = station.focusY();
		this.targetFocusZ = station.focusZ();
		this.targetCamYaw = station.idealYawDeg();
		this.targetCamPitch = station.idealPitchDeg();
		this.targetCamDist = station.idealDist();

		if (station == RoomStation.CAPE_STAND || station == RoomStation.WING_MOUNT) {
			this.playerTurntableYaw = 165.0F;
		} else if (station == RoomStation.WARDROBE_CABINET || station == RoomStation.COMPANION_PEDESTAL) {
			this.playerTurntableYaw = 12.0F;
		}
		refreshDrawerButtons();
	}

	private void refreshDrawerButtons() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		int ix = this.drawX + 6;
		int iw = this.drawW - 12;
		int r1Y = this.drawY + this.drawH - 66;
		boolean hasColorStrip = (this.selectedStation == RoomStation.WING_MOUNT || this.selectedStation == RoomStation.COMPANION_PEDESTAL);

		this.listX = ix;
		this.listY = this.drawY + 20;
		this.listW = iw;
		this.listH = Math.max(44, (hasColorStrip ? (r1Y - 18) : (r1Y - 4)) - this.listY);

		this.actionBtn1.visible = true;
		this.actionBtn2.visible = true;
		this.actionBtn3.visible = true;
		this.actionBtn4.visible = true;
		this.actionBtn5.visible = true;

		if (this.selectedStation.isMannequin()) {
			WardrobePreset slot = cfg.getWardrobePresets().get(this.selectedStation.mannequinIndex());
			this.actionBtn1.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.save"));
			this.actionBtn1.active = true;
			this.actionBtn2.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.equip"));
			this.actionBtn2.active = slot.isOccupied();
			this.actionBtn3.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.clear"));
			this.actionBtn3.active = slot.isOccupied();
			this.actionBtn4.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.copy_code"));
			this.actionBtn4.active = true;
			this.actionBtn5.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.paste_code"));
			this.actionBtn5.active = true;
		} else if (this.selectedStation == RoomStation.CAPE_STAND) {
			this.actionBtn1.visible = false;
			this.actionBtn2.setMessage(Component.translatable("gui.cgrknshdskins.capes.button.upload"));
			this.actionBtn2.active = true;
			this.actionBtn3.setMessage(Component.translatable("gui.cgrknshdskins.capes.button.unequip"));
			this.actionBtn3.active = !cfg.getSelectedCapeId().isEmpty();
			this.actionBtn4.setMessage(Component.translatable("gui.cgrknshdskins.wardrobe.overview"));
			this.actionBtn4.active = true;
			this.actionBtn5.setMessage(Component.translatable("gui.cgrknshdskins.button.photo_studio"));
			this.actionBtn5.active = true;
		} else if (this.selectedStation == RoomStation.WING_MOUNT) {
			this.actionBtn1.setMessage(Component.literal(
					Component.translatable("gui.cgrknshdskins.wings.slider.scale", Math.round(cfg.getWingScale() * 100)).getString()
							+ "  •  " + Component.translatable("gui.cgrknshdskins.wings.slider.tilt", Math.round(cfg.getWingTilt() * 100)).getString()
			));
			this.actionBtn1.active = true;
			this.actionBtn2.setMessage(Component.translatable("gui.cgrknshdskins.wings.button.upload"));
			this.actionBtn2.active = true;
			this.actionBtn3.setMessage(Component.translatable("gui.cgrknshdskins.wings.button.unequip"));
			this.actionBtn3.active = !cfg.getSelectedWingId().isEmpty();
			this.actionBtn4.setMessage(Component.literal("Boyut +"));
			this.actionBtn4.active = true;
			this.actionBtn5.setMessage(Component.literal("Eğim +"));
			this.actionBtn5.active = true;
		} else if (this.selectedStation == RoomStation.COMPANION_PEDESTAL) {
			CompanionAnchorSide side = cfg.getCompanionAnchorSide();
			this.actionBtn1.setMessage(Component.translatable("gui.cgrknshdskins.companions.anchor.button", Component.translatable(side.translationKey())));
			this.actionBtn1.active = true;
			this.actionBtn2.setMessage(Component.translatable("gui.cgrknshdskins.companions.button.upload"));
			this.actionBtn2.active = true;
			this.actionBtn3.setMessage(Component.translatable("gui.cgrknshdskins.companions.button.unequip"));
			this.actionBtn3.active = !cfg.getSelectedCompanionId().isEmpty();
			this.actionBtn4.setMessage(Component.translatable("gui.cgrknshdskins.companions.slider.scale", Math.round(cfg.getCompanionScale() * 100)));
			this.actionBtn4.active = true;
			this.actionBtn5.setMessage(Component.translatable("gui.cgrknshdskins.button.photo_studio"));
			this.actionBtn5.active = true;
		} else {
			this.actionBtn1.visible = false;
			this.actionBtn2.setMessage(Component.translatable("gui.cgrknshdskins.button.import"));
			this.actionBtn2.active = true;
			this.actionBtn3.setMessage(Component.translatable(cfg.isSlimModel() ? "gui.cgrknshdskins.button.model.slim" : "gui.cgrknshdskins.button.model.classic"));
			this.actionBtn3.active = true;
			this.actionBtn4.setMessage(Component.translatable("gui.cgrknshdskins.button.reset_default"));
			this.actionBtn4.active = cfg.isSkinOverrideEnabled();
			this.actionBtn5.setMessage(Component.translatable("gui.cgrknshdskins.button.photo_studio"));
			this.actionBtn5.active = true;
		}
	}

	private void onDrawerAction(int slot) {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		ConfigManager cm = ConfigManager.getInstance();
		ModConfig cfg = cm.getConfig();

		if (this.selectedStation.isMannequin()) {
			WardrobePreset preset = cfg.getWardrobePresets().get(this.selectedStation.mannequinIndex());
			String mName = Component.translatable(this.selectedStation.translationKey()).getString();
			if (slot == 1) {
				preset.captureFromConfig(cfg);
				cm.save();
				this.visualsDirty = true;
				setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.saved", mName).getString(), VanillaDraw121.TEXT_GREEN);
			} else if (slot == 2 && preset.isOccupied()) {
				preset.applyToConfig(cfg);
				saveAndSyncVisuals();
				setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.equipped", mName).getString(), VanillaDraw121.TEXT_GREEN);
			} else if (slot == 3) {
				preset.clearSlot();
				cm.save();
				this.visualsDirty = true;
				setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.cleared", mName).getString(), VanillaDraw121.TEXT_YELLOW);
			} else if (slot == 4 && this.minecraft != null) {
				this.minecraft.keyboardHandler.setClipboard(WardrobePreset.encodeShareCode(cfg));
				setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.code_copied").getString(), VanillaDraw121.TEXT_GREEN);
			} else if (slot == 5 && this.minecraft != null) {
				if (WardrobePreset.decodeAndApplyShareCode(this.minecraft.keyboardHandler.getClipboard(), cfg)) {
					saveAndSyncVisuals();
					setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.code_applied").getString(), VanillaDraw121.TEXT_GREEN);
				} else {
					setStatus(Component.translatable("gui.cgrknshdskins.wardrobe.status.code_invalid").getString(), VanillaDraw121.TEXT_RED);
				}
			}
			refreshDrawerButtons();
			return;
		}

		if (this.selectedStation == RoomStation.CAPE_STAND) {
			if (slot == 2) {
				br.pickAndImportFileAsync(cm.getCustomCapesDir(), "Select HD Cape PNG", br::importCustomCapeFile, r -> {
					this.visualsDirty = true;
					refreshDrawerButtons();
				});
			} else if (slot == 3) {
				cfg.setSelectedCapeId("");
				saveAndSyncVisuals();
			} else if (slot == 4) {
				focusOverview();
			} else if (slot == 5) {
				this.minecraft.setScreen(new PhotoStudioScreen121(this));
			}
			return;
		}

		if (this.selectedStation == RoomStation.WING_MOUNT) {
			if (slot == 1) {
				cfg.setWingScale(WingRenderSettings.DEFAULT_SCALE);
				cfg.setWingTilt(WingRenderSettings.DEFAULT_TILT);
				saveAndSyncVisuals();
			} else if (slot == 2) {
				br.pickAndImportFileAsync(cm.getWingsCustomDirectory(), "Select Wing PNG", br::importCustomWingFile, r -> {
					this.visualsDirty = true;
					refreshDrawerButtons();
				});
			} else if (slot == 3) {
				cfg.setSelectedWingId("");
				saveAndSyncVisuals();
			} else if (slot == 4) {
				float next = cfg.getWingScale() + 0.15F;
				if (next > WingRenderSettings.MAX_SCALE + 0.01F) next = WingRenderSettings.MIN_SCALE;
				cfg.setWingScale(next);
				saveAndSyncVisuals();
			} else if (slot == 5) {
				float next = cfg.getWingTilt() + 0.25F;
				if (next > WingRenderSettings.MAX_TILT + 0.01F) next = 0.25F;
				cfg.setWingTilt(next);
				saveAndSyncVisuals();
			}
			return;
		}

		if (this.selectedStation == RoomStation.COMPANION_PEDESTAL) {
			if (slot == 1) {
				cfg.setCompanionAnchorSide(cfg.getCompanionAnchorSide().next());
				saveAndSyncVisuals();
			} else if (slot == 2) {
				br.pickAndImportFileAsync(cm.getCompanionsCustomDirectory(), "Select Mini Companion Skin PNG", br::importCustomCompanionFile, r -> {
					this.visualsDirty = true;
					refreshDrawerButtons();
				});
			} else if (slot == 3) {
				cfg.setSelectedCompanionId("");
				saveAndSyncVisuals();
			} else if (slot == 4) {
				float next = cfg.getCompanionScale() + 0.15F;
				if (next > CompanionRenderSettings.MAX_SCALE + 0.01F) next = CompanionRenderSettings.MIN_SCALE;
				cfg.setCompanionScale(next);
				saveAndSyncVisuals();
			} else if (slot == 5) {
				this.minecraft.setScreen(new PhotoStudioScreen121(this));
			}
			return;
		}

		if (slot == 2) {
			br.pickAndImportFileAsync(cm.getSkinsDir(), "Select HD Skin PNG", br::importSkinFile, r -> {
				this.visualsDirty = true;
				refreshDrawerButtons();
			});
		} else if (slot == 3) {
			cfg.setSlimModel(!cfg.isSlimModel());
			saveAndSyncVisuals();
		} else if (slot == 4) {
			cfg.setSkinOverrideEnabled(false);
			saveAndSyncVisuals();
		} else if (slot == 5) {
			this.minecraft.setScreen(new PhotoStudioScreen121(this));
		}
	}

	private void saveAndSyncVisuals() {
		ConfigManager.getInstance().save();
		VersionCosmeticsBridge.getInstance().publishLocalProfile();
		this.visualsDirty = true;
		refreshDrawerButtons();
	}

	private void setStatus(String msg, int col) {
		this.statusText = msg == null ? "" : msg;
		this.statusColor = col;
	}

	private void ensureGpuStreamAllocated() {
		if (this.streamImage != null && this.streamDynamicTexture != null && this.streamTextureId != null) {
			return;
		}
		releaseGpuStream();
		this.streamImage = new NativeImage(ROOM_FB_W, ROOM_FB_H, false);
		this.streamTextureId = CgrknSHdSkins.id("wardrobe/room_stream_" + (++this.streamGen) + ".png");
		this.streamDynamicTexture = new DynamicTexture(this.streamImage);
		this.minecraft.getTextureManager().register(this.streamTextureId, this.streamDynamicTexture);
	}

	private void releaseGpuStream() {
		if (this.streamTextureId != null && this.minecraft != null) {
			try {
				this.minecraft.getTextureManager().release(this.streamTextureId);
			} catch (Exception ignored) {
			}
			this.streamTextureId = null;
			this.streamDynamicTexture = null;
			this.streamImage = null;
		}
		if (this.streamImage != null) {
			try {
				this.streamImage.close();
			} catch (Exception ignored) {
			}
			this.streamImage = null;
		}
	}

	private void rebuildCharacterVisualsIfDirty() {
		if (!this.visualsDirty) return;
		this.visualsDirty = false;
		if (this.fallbackAccountSkin == null) {
			this.fallbackAccountSkin = loadAccountOrFallbackFastSkin();
		}
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		this.cachedPlayerVisual = buildVisualData(
				true, cfg.isSkinOverrideEnabled(), cfg.getSelectedSkinFile(), cfg.isSlimModel(),
				cfg.getSelectedCapeId(), cfg.buildLocalWingSettings(), cfg.buildLocalCompanionSettings()
		);
		List<WardrobePreset> presets = cfg.getWardrobePresets();
		for (int i = 0; i < 4; i++) {
			WardrobePreset p = presets.get(i);
			this.cachedMannequins[i] = p.isOccupied()
					? buildVisualData(true, p.isSkinOverrideEnabled(), p.getSelectedSkinFile(), p.isSlimModel(), p.getSelectedCapeId(), p.buildWingSettings(), p.buildCompanionSettings())
					: null;
		}
	}

	private CharacterVisualData buildVisualData(
			boolean occupied, boolean skinOverride, String skinFile, boolean slim,
			String capeId, WingRenderSettings ws, CompanionRenderSettings cs
	) {
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		FastTex skinTex = this.fallbackAccountSkin;
		if (skinOverride && skinFile != null && !skinFile.isEmpty()) {
			Optional<SkinEntry> sOpt = br.findSkin(skinFile);
			if (sOpt.isPresent() && Files.isRegularFile(sOpt.get().path())) {
				skinTex = this.fastSkinCache.computeIfAbsent(skinFile, k -> {
					try { return FastTex.fromBufferedImage(ImageIO.read(sOpt.get().path().toFile())); } catch (Exception e) { return this.fallbackAccountSkin; }
				});
			}
		}

		FastTex capeTex = null;
		if (capeId != null && !capeId.isEmpty()) {
			Optional<CapeEntry> cOpt = br.findCape(capeId);
			if (cOpt.isPresent()) {
				br.getOrRequestCapeTexture(cOpt.get());
				if (cOpt.get().localFile() != null && Files.isRegularFile(cOpt.get().localFile())) {
					capeTex = this.fastCapeCache.computeIfAbsent(capeId, k -> {
						try {
							byte[] norm = PngImageUtils.normalizeCapeTo2x1PngBytes(cOpt.get().localFile());
							return FastTex.fromBufferedImage(ImageIO.read(new ByteArrayInputStream(norm)));
						} catch (Exception e) { return null; }
					});
				}
			}
		}

		FastTex wingTex = null;
		WingStyle wingStyle = WingStyle.PIXEL_FEATHER;
		String wingKey = "";
		String wingRel = "";
		if (ws != null && !ws.isEmpty()) {
			String wid = ws.wingId();
			CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(wid);
			if (preset != null) {
				wingStyle = preset.style();
				wingKey = preset.id();
				wingRel = preset.assetRelPath();
				wingTex = this.fastWingCache.computeIfAbsent(wid, k -> FastTex.fromBufferedImage(PhotoStudioExporter.loadWingPresetImage(preset.assetRelPath())));
			} else {
				Optional<WingItem> wOpt = br.findWing(wid);
				if (wOpt.isPresent() && wOpt.get().customFile() != null && Files.isRegularFile(wOpt.get().customFile())) {
					wingKey = wid;
					wingTex = this.fastWingCache.computeIfAbsent(wid, k -> {
						try {
							byte[] bytes = Files.readAllBytes(wOpt.get().customFile());
							CommonWingMeshEngine.registerCustomSpriteBytes(wid, bytes);
							return FastTex.fromBufferedImage(ImageIO.read(new ByteArrayInputStream(bytes)));
						} catch (Exception e) { return null; }
					});
				}
			}
		}

		FastTex compSkinTex = null;
		if (cs != null && cs.usesCustomSkinTexture()) {
			Optional<CompanionItem> ce = br.findCompanion(cs.companionId());
			if (ce.isPresent() && ce.get().customFile() != null && Files.isRegularFile(ce.get().customFile())) {
				compSkinTex = this.fastCompCache.computeIfAbsent(cs.companionId(), k -> {
					try { return FastTex.fromBufferedImage(ImageIO.read(ce.get().customFile().toFile())); } catch (Exception e) { return null; }
				});
			}
		}

		return new CharacterVisualData(occupied, skinTex, slim, capeTex, ws, wingStyle, wingTex, wingKey, wingRel, cs, compSkinTex);
	}

	private FastTex loadAccountOrFallbackFastSkin() {
		if (this.minecraft != null && this.minecraft.player != null) {
			try {
				ResourceLocation vt = this.minecraft.player.getSkin().texture();
				Optional<Resource> res = this.minecraft.getResourceManager().getResource(vt);
				if (res.isPresent()) {
					try (InputStream in = res.get().open()) {
						BufferedImage img = ImageIO.read(in);
						if (img != null) return FastTex.fromBufferedImage(img);
					}
				}
			} catch (Exception ignored) {
			}
		}
		return FastTex.fromBufferedImage(PhotoStudioExporter.createFallbackSkin());
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		long nowNanos = System.nanoTime();
		float dt = this.lastFrameNanos == 0L ? 0.016F : Math.clamp((nowNanos - this.lastFrameNanos) * 1.0e-9F, 0.001F, 0.1F);
		this.lastFrameNanos = nowNanos;
		double timeSec = (nowNanos - this.startNanos) * 1.0e-9D;

		float lerp = Math.min(1.0F, dt * 8.5F);
		this.camFocusX += (this.targetFocusX - this.camFocusX) * lerp;
		this.camFocusY += (this.targetFocusY - this.camFocusY) * lerp;
		this.camFocusZ += (this.targetFocusZ - this.camFocusZ) * lerp;
		this.camYaw += (this.targetCamYaw - this.camYaw) * lerp;
		this.camPitch += (this.targetCamPitch - this.camPitch) * lerp;
		this.camDist += (this.targetCamDist - this.camDist) * lerp;

		float targetDoor = (this.hoveredStation == RoomStation.WARDROBE_CABINET || this.selectedStation == RoomStation.WARDROBE_CABINET) ? 1.0F : 0.05F;
		this.wardrobeDoorOpen += (targetDoor - this.wardrobeDoorOpen) * Math.min(1.0F, dt * 7.0F);

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		rebuildCharacterVisualsIfDirty();
		if (this.cachedPlayerVisual != null) {
			this.cachedPlayerVisual = new CharacterVisualData(
					true, this.cachedPlayerVisual.skinTex(), cfg.isSlimModel(), this.cachedPlayerVisual.capeTex(),
					cfg.buildLocalWingSettings(), this.cachedPlayerVisual.wingStyle(), this.cachedPlayerVisual.wingTex(),
					this.cachedPlayerVisual.wingCacheKey(), this.cachedPlayerVisual.wingPresetRelPath(),
					cfg.buildLocalCompanionSettings(), this.cachedPlayerVisual.customCompanionSkinTex()
			);
		}

		updateHovered3dStation(mouseX, mouseY);
		ensureGpuStreamAllocated();
		this.roomEngine.renderFrame(new RoomRenderInput(
				this.cachedPlayerVisual, this.cachedMannequins, this.playerTurntableYaw,
				this.camFocusX, this.camFocusY, this.camFocusZ, this.camYaw, this.camPitch, this.camDist,
				this.wardrobeDoorOpen, this.hoveredStation, this.selectedStation, timeSec
		));
		uploadRoomFrameToGpu();

		g.fill(0, 0, this.width, TOP_H, 0xCC080808);
		g.fill(0, TOP_H - 1, this.width, TOP_H, VanillaDraw121.COLOR_BEVEL_MID);

		VanillaDraw121.drawVanillaPanel(g, this.roomX, this.roomY, this.roomW, this.roomH);
		int vx = this.roomX + 4, vy = this.roomY + 4, vw = this.roomW - 8, vh = this.roomH - 8;
		VanillaDraw121.drawSunkenBox(g, vx - 1, vy - 1, vw + 2, vh + 2);
		if (this.streamTextureId != null) {
			VanillaDraw121.drawNormalizedBlit(g, this.streamTextureId, vx, vy, vw, vh, 0.0F, 1.0F, 0.0F, 1.0F, 0xFFFFFFFF);
		}

		if (this.hoveredStation != RoomStation.NONE) {
			String tag = "✦ " + Component.translatable(this.hoveredStation.translationKey()).getString();
			int tw = this.font.width(tag) + 12;
			int tx = vx + (vw - tw) / 2;
			int ty = vy + 6;
			g.fill(tx, ty, tx + tw, ty + 14, 0xD8101014);
			g.renderOutline(tx, ty, tw, 14, 0xFFFFD45C);
			g.drawCenteredString(this.font, tag, tx + tw / 2, ty + 3, 0xFFFFEA96);
		}

		String roomHint = Component.translatable("gui.cgrknshdskins.wardrobe.click_hint").getString();
		g.fill(vx, vy + vh - 14, vx + vw, vy + vh, 0xB8080808);
		g.drawCenteredString(this.font, this.font.plainSubstrByWidth(roomHint, vw - 8), vx + vw / 2, vy + vh - 11, VanillaDraw121.TEXT_GRAY);

		VanillaDraw121.drawVanillaPanel(g, this.drawX, this.drawY, this.drawW, this.drawH);
		String stationTitle = Component.translatable(this.selectedStation.translationKey()).getString();
		g.drawCenteredString(this.font, this.font.plainSubstrByWidth(stationTitle, this.drawW - 10), this.drawX + this.drawW / 2, this.drawY + 6, 0xFFFFE082);
		VanillaDraw121.drawSunkenBox(g, this.listX, this.listY, this.listW, this.listH);
		renderDrawerContents(g, mouseX, mouseY);

		if (this.selectedStation == RoomStation.WING_MOUNT || this.selectedStation == RoomStation.COMPANION_PEDESTAL) {
			renderCompactColorBar(g, this.listX, this.listY + this.listH + 3, this.listW, 13, this.selectedStation == RoomStation.COMPANION_PEDESTAL);
		}

		int fy = this.height - BOT_H;
		g.fill(0, fy, this.width, this.height, 0xCC080808);
		g.fill(0, fy, this.width, fy + 1, VanillaDraw121.COLOR_BEVEL_MID);
		String foot = !this.statusText.isEmpty() ? this.statusText : Component.translatable("gui.cgrknshdskins.wardrobe.title").getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(foot, Math.max(80, this.width - 110)), this.roomX, fy + 8, !this.statusText.isEmpty() ? this.statusColor : VanillaDraw121.TEXT_DARK_GRAY, true);

		super.render(g, mouseX, mouseY, partialTick);
	}

	private void uploadRoomFrameToGpu() {
		if (this.streamImage == null || this.streamDynamicTexture == null) return;
		int[] src = this.roomEngine.colorBuffer();
		int idx = 0;
		for (int y = 0; y < ROOM_FB_H; y++) {
			for (int x = 0; x < ROOM_FB_W; x++) {
				int argb = src[idx++]; this.streamImage.setPixelRGBA(x, y, (argb & 0xFF00FF00) | ((argb & 0x00FF0000) >>> 16) | ((argb & 0x000000FF) << 16));
			}
		}
		this.streamDynamicTexture.upload();
	}

	private void updateHovered3dStation(int mouseX, int mouseY) {
		int vx = this.roomX + 4, vy = this.roomY + 4, vw = this.roomW - 8, vh = this.roomH - 8;
		if (mouseX >= vx && mouseX < vx + vw && mouseY >= vy && mouseY < vy + vh) {
			int px = ((mouseX - vx) * ROOM_FB_W) / Math.max(1, vw);
			int py = ((mouseY - vy) * ROOM_FB_H) / Math.max(1, vh);
			this.hoveredStation = this.roomEngine.pickStationAt(px, py);
		} else {
			this.hoveredStation = RoomStation.NONE;
		}
	}

	private void renderDrawerContents(GuiGraphics g, int mouseX, int mouseY) {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		g.enableScissor(this.listX + 1, this.listY + 2, this.listX + this.listW - 1, this.listY + this.listH - 2);

		if (this.selectedStation.isMannequin()) {
			WardrobePreset slot = cfg.getWardrobePresets().get(this.selectedStation.mannequinIndex());
			int y = this.listY + 8;
			if (!slot.isOccupied()) {
				String empty = Component.translatable("gui.cgrknshdskins.wardrobe.mannequin.empty").getString();
				for (FormattedCharSequence line : this.font.split(Component.literal(empty), this.listW - 12)) {
					g.drawString(this.font, line, this.listX + 6, y, VanillaDraw121.TEXT_GRAY, true);
					y += 11;
				}
			} else {
				String skinSummary = slot.isSkinOverrideEnabled() && !slot.getSelectedSkinFile().isEmpty()
						? slot.getSelectedSkinFile()
						: Component.translatable("gui.cgrknshdskins.preview.default_skin").getString();
				String capeSummary = slot.getSelectedCapeId().isEmpty() ? "—" : slot.getSelectedCapeId();
				String wingSummary = slot.getSelectedWingId().isEmpty() ? "—" : slot.getSelectedWingId().replace("preset:", "");
				String compSummary = slot.getSelectedCompanionId().isEmpty() ? "—" : slot.getSelectedCompanionId().replace("preset:", "");

				g.drawString(this.font, "● Skin: " + this.font.plainSubstrByWidth(skinSummary, this.listW - 45), this.listX + 6, y, VanillaDraw121.TEXT_GREEN, true);
				g.drawString(this.font, "● Kol: " + (slot.isSlimModel() ? "Slim (3px)" : "Klasik (4px)"), this.listX + 6, y + 14, VanillaDraw121.TEXT_WHITE, true);
				g.drawString(this.font, "● Pelerin: " + this.font.plainSubstrByWidth(capeSummary, this.listW - 55), this.listX + 6, y + 28, VanillaDraw121.TEXT_YELLOW, true);
				g.drawString(this.font, "● Kanat: " + this.font.plainSubstrByWidth(wingSummary, this.listW - 50), this.listX + 6, y + 42, 0xFF5CE1FF, true);
				g.drawString(this.font, "● Yoldaş: " + this.font.plainSubstrByWidth(compSummary, this.listW - 52), this.listX + 6, y + 56, 0xFFFF9EE2, true);
			}
			g.disableScissor();
			return;
		}

		int rowH = 22;
		if (this.selectedStation == RoomStation.CAPE_STAND) {
			List<CapeEntry> capes = br.getAllCapes();
			for (int i = 0; i < capes.size(); i++) {
				int ry = this.listY + 3 + i * (rowH + 2) - (int) this.drawerScroll;
				if (ry + rowH < this.listY || ry > this.listY + this.listH) continue;
				CapeEntry c = capes.get(i);
				boolean eq = c.id().equals(cfg.getSelectedCapeId());
				g.fill(this.listX + 3, ry, this.listX + this.listW - 3, ry + rowH, eq ? 0xD01D2E1E : 0x88121212);
				g.renderOutline(this.listX + 3, ry, this.listW - 6, rowH, eq ? VanillaDraw121.TEXT_GREEN : VanillaDraw121.COLOR_BEVEL_DARK);
				g.drawString(this.font, this.font.plainSubstrByWidth(c.displayName(), this.listW - 44), this.listX + 8, ry + 7, VanillaDraw121.TEXT_WHITE, true);
				g.drawString(this.font, c.effectiveBadge(), this.listX + this.listW - 34, ry + 7, VanillaDraw121.TEXT_YELLOW, true);
			}
		} else if (this.selectedStation == RoomStation.WING_MOUNT) {
			List<WingItem> wings = br.getWings();
			for (int i = 0; i < wings.size(); i++) {
				int ry = this.listY + 3 + i * (rowH + 2) - (int) this.drawerScroll;
				if (ry + rowH < this.listY || ry > this.listY + this.listH) continue;
				WingItem w = wings.get(i);
				boolean eq = w.id().equals(cfg.getSelectedWingId());
				g.fill(this.listX + 3, ry, this.listX + this.listW - 3, ry + rowH, eq ? 0xD01D2E1E : 0x88121212);
				g.renderOutline(this.listX + 3, ry, this.listW - 6, rowH, eq ? VanillaDraw121.TEXT_GREEN : VanillaDraw121.COLOR_BEVEL_DARK);
				g.drawString(this.font, this.font.plainSubstrByWidth(w.displayName(), this.listW - 18), this.listX + 8, ry + 7, VanillaDraw121.TEXT_WHITE, true);
			}
		} else if (this.selectedStation == RoomStation.COMPANION_PEDESTAL) {
			List<CompanionItem> comps = br.getCompanions();
			for (int i = 0; i < comps.size(); i++) {
				int ry = this.listY + 3 + i * (rowH + 2) - (int) this.drawerScroll;
				if (ry + rowH < this.listY || ry > this.listY + this.listH) continue;
				CompanionItem c = comps.get(i);
				boolean eq = c.id().equals(cfg.getSelectedCompanionId());
				g.fill(this.listX + 3, ry, this.listX + this.listW - 3, ry + rowH, eq ? 0xD01D2E1E : 0x88121212);
				g.renderOutline(this.listX + 3, ry, this.listW - 6, rowH, eq ? VanillaDraw121.TEXT_GREEN : VanillaDraw121.COLOR_BEVEL_DARK);
				g.drawString(this.font, this.font.plainSubstrByWidth(c.effectiveName(), this.listW - 18), this.listX + 8, ry + 7, VanillaDraw121.TEXT_WHITE, true);
			}
		} else {
			List<SkinEntry> skins = br.getSkins();
			if (skins.isEmpty()) {
				g.drawCenteredString(this.font, Component.translatable("gui.cgrknshdskins.skins.empty_title"), this.listX + this.listW / 2, this.listY + this.listH / 2 - 6, VanillaDraw121.TEXT_GRAY);
			}
			for (int i = 0; i < skins.size(); i++) {
				int ry = this.listY + 3 + i * (rowH + 2) - (int) this.drawerScroll;
				if (ry + rowH < this.listY || ry > this.listY + this.listH) continue;
				SkinEntry s = skins.get(i);
				boolean eq = cfg.isSkinOverrideEnabled() && s.fileName().equals(cfg.getSelectedSkinFile());
				g.fill(this.listX + 3, ry, this.listX + this.listW - 3, ry + rowH, eq ? 0xD01D2E1E : 0x88121212);
				g.renderOutline(this.listX + 3, ry, this.listW - 6, rowH, eq ? VanillaDraw121.TEXT_GREEN : VanillaDraw121.COLOR_BEVEL_DARK);
				g.drawString(this.font, this.font.plainSubstrByWidth(s.displayName(), this.listW - 52), this.listX + 8, ry + 7, VanillaDraw121.TEXT_WHITE, true);
				g.drawString(this.font, s.resolutionBadge(), this.listX + this.listW - 44, ry + 7, VanillaDraw121.badgeColorForResolution(s.width()), true);
			}
		}
		g.disableScissor();
	}

	private void renderCompactColorBar(GuiGraphics g, int x, int y, int w, int h, boolean forCompanion) {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		int activeRgb = forCompanion ? cfg.getCompanionColorRgb() : cfg.getWingColorRgb();
		boolean activeChroma = forCompanion ? cfg.isCompanionChroma() : cfg.isWingChroma();
		int slots = COLOR_SWATCHES.length + 1;
		int bw = Math.max(8, (w - (slots - 1) * 2) / slots);

		for (int i = 0; i < slots; i++) {
			int bx = x + i * (bw + 2);
			boolean ch = (i == COLOR_SWATCHES.length);
			boolean sel = ch ? activeChroma : (!activeChroma && activeRgb == COLOR_SWATCHES[i]);
			if (ch) {
				int half = Math.max(1, bw / 2);
				g.fill(bx, y, bx + half, y + h, 0xFFFF3B5C);
				g.fill(bx + half, y, bx + bw, y + h, 0xFF38B8FF);
			} else {
				g.fill(bx, y, bx + bw, y + h, 0xFF000000 | COLOR_SWATCHES[i]);
			}
			g.renderOutline(bx - 1, y - 1, bw + 2, h + 2, sel ? 0xFFFFFFFF : VanillaDraw121.COLOR_BEVEL_DARK);
		}
	}

	@Override
	public boolean mouseClicked(double mx, double my, int button) {
		int vx = this.roomX + 4, vy = this.roomY + 4, vw = this.roomW - 8, vh = this.roomH - 8;
		if (mx >= vx && mx < vx + vw && my >= vy && my < vy + vh) {
			this.pressStartX = mx;
			this.pressStartY = my;
			if (button != 0 || this.hoveredStation == RoomStation.PLAYER_STAGE) {
				this.draggingTurntable = true;
			} else {
				this.draggingRoom = true;
			}
			long now = System.currentTimeMillis();
			if (now - this.lastClickMs < 280L) {
				this.playerTurntableYaw = 0.0F;
				focusOverview();
			}
			this.lastClickMs = now;
			return true;
		}

		if (button == 0 && (this.selectedStation == RoomStation.WING_MOUNT || this.selectedStation == RoomStation.COMPANION_PEDESTAL)) {
			int cy = this.listY + this.listH + 3;
			if (mx >= this.listX && mx <= this.listX + this.listW && my >= cy - 1 && my <= cy + 14) {
				int slots = COLOR_SWATCHES.length + 1;
				int bw = Math.max(8, (this.listW - (slots - 1) * 2) / slots);
				for (int i = 0; i < slots; i++) {
					int bx = this.listX + i * (bw + 2);
					if (mx >= bx - 1 && mx <= bx + bw + 1) {
						ModConfig cfg = ConfigManager.getInstance().getConfig();
						boolean forComp = (this.selectedStation == RoomStation.COMPANION_PEDESTAL);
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
						saveAndSyncVisuals();
						return true;
					}
				}
			}
		}

		if (button == 0 && !this.selectedStation.isMannequin()
				&& mx >= this.listX && mx < this.listX + this.listW && my >= this.listY && my < this.listY + this.listH) {
			int idx = (int) ((my - (this.listY + 3) + this.drawerScroll) / 24.0);
			if (idx >= 0) {
				VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
				ModConfig cfg = ConfigManager.getInstance().getConfig();
				if (this.selectedStation == RoomStation.CAPE_STAND) {
					List<CapeEntry> capes = br.getAllCapes();
					if (idx < capes.size()) {
						cfg.setSelectedCapeId(capes.get(idx).id());
						saveAndSyncVisuals();
						return true;
					}
				} else if (this.selectedStation == RoomStation.WING_MOUNT) {
					List<WingItem> wings = br.getWings();
					if (idx < wings.size()) {
						cfg.setSelectedWingId(wings.get(idx).id());
						saveAndSyncVisuals();
						return true;
					}
				} else if (this.selectedStation == RoomStation.COMPANION_PEDESTAL) {
					List<CompanionItem> comps = br.getCompanions();
					if (idx < comps.size()) {
						cfg.setSelectedCompanionId(comps.get(idx).id());
						saveAndSyncVisuals();
						return true;
					}
				} else {
					List<SkinEntry> skins = br.getSkins();
					if (idx < skins.size()) {
						cfg.setSelectedSkinFile(skins.get(idx).fileName());
						cfg.setSkinOverrideEnabled(true);
						saveAndSyncVisuals();
						return true;
					}
				}
			}
		}
		return super.mouseClicked(mx, my, button);
	}

	@Override
	public boolean mouseDragged(double mx, double my, int button, double dragX, double dragY) {
		if (this.draggingTurntable) {
			this.playerTurntableYaw = (this.playerTurntableYaw + (float) dragX * 2.2F) % 360.0F;
			return true;
		}
		if (this.draggingRoom) {
			this.targetCamYaw = Math.clamp(this.targetCamYaw - (float) dragX * 0.45F, -48.0F, 48.0F);
			this.targetCamPitch = Math.clamp(this.targetCamPitch + (float) dragY * 0.35F, 4.0F, 28.0F);
			return true;
		}
		return super.mouseDragged(mx, my, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mx, double my, int button) {
		if (this.draggingRoom || this.draggingTurntable) {
			double moved = Math.hypot(mx - this.pressStartX, my - this.pressStartY);
			this.draggingRoom = false;
			this.draggingTurntable = false;
			if (moved < 5.0 && button == 0 && this.hoveredStation != RoomStation.NONE) {
				selectStation(this.hoveredStation);
			}
			return true;
		}
		return super.mouseReleased(mx, my, button);
	}

	@Override
	public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
		int vx = this.roomX + 4, vy = this.roomY + 4, vw = this.roomW - 8, vh = this.roomH - 8;
		if (mx >= vx && mx < vx + vw && my >= vy && my < vy + vh) {
			this.targetCamDist = Math.clamp(this.targetCamDist - (float) scrollY * 0.28F, 2.3F, 5.2F);
			return true;
		}
		if (mx >= this.listX && mx < this.listX + this.listW && my >= this.listY && my < this.listY + this.listH) {
			this.drawerScroll = Math.max(0.0, this.drawerScroll - scrollY * 22.0);
			return true;
		}
		return super.mouseScrolled(mx, my, scrollX, scrollY);
	}

	@Override
	public void onFilesDrop(List<Path> paths) {
		if (paths == null || paths.isEmpty()) return;
		VersionCosmeticsBridge br = VersionCosmeticsBridge.getInstance();
		for (Path p : paths) {
			if (this.selectedStation == RoomStation.CAPE_STAND) br.importCustomCapeFile(p);
			else if (this.selectedStation == RoomStation.WING_MOUNT) br.importCustomWingFile(p);
			else if (this.selectedStation == RoomStation.COMPANION_PEDESTAL) br.importCustomCompanionFile(p);
			else br.importSkinFile(p);
		}
		this.visualsDirty = true;
		refreshDrawerButtons();
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (CgrknSHdSkinsClient.openCustomizationKey != null && CgrknSHdSkinsClient.openCustomizationKey.matches(keyCode, scanCode)) {
			if (this.minecraft != null) this.minecraft.setScreen(null);
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public void removed() {
		releaseGpuStream();
		super.removed();
	}

	@Override
	public void onClose() {
		releaseGpuStream();
		if (this.minecraft != null) {
			this.minecraft.setScreen(this.parent);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
