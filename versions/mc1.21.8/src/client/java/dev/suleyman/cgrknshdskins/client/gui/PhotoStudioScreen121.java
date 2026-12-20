package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioBackdrop;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioPose;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioResolution;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioSceneInput;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PhotoStudioScreen121 extends Screen {
	private final Screen parent;
	private StudioPose pose = StudioPose.HEROIC;
	private StudioBackdrop backdrop = StudioBackdrop.TRANSPARENT;
	private StudioResolution resolution = StudioResolution.QHD_1600;

	private float cameraYaw = 18.0F;
	private float cameraPitch = 8.0F;
	private boolean draggingPreview = false;
	private long lastClickMs = 0L;
	private long lastDragRebuildMs = 0L;

	private BufferedImage cachedSkinImg;
	private BufferedImage cachedCapeImg;
	private BufferedImage cachedWingImg;
	private String cachedWingKey = "";
	private String cachedWingPresetRelPath = "";
	private WingStyle cachedWingStyle = WingStyle.PIXEL_FEATHER;

	private ResourceLocation previewTextureId;
	private long previewGen = 0L;
	private final AtomicBoolean previewInFlight = new AtomicBoolean(false);
	private volatile boolean previewDirty = true;
	private boolean exporting = false;
	private String statusText = "";
	private int statusColor = VanillaDraw121.TEXT_GRAY;

	private int viewportX, viewportY, viewportW, viewportH;
	private int controlsX, controlsY, controlsW, controlsH;
	private Button poseBtn, backdropBtn, resBtn, exportBtn;

	public PhotoStudioScreen121(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.studio.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		loadCosmeticImages();

		int panelW = Math.min(430, this.width - 24);
		int panelH = Math.min(246, this.height - 36);
		int panelX = (this.width - panelW) / 2;
		int panelY = (this.height - panelH) / 2;

		this.viewportW = Math.clamp((int) (panelW * 0.44F), 140, 188);
		this.viewportH = panelH - 28;
		this.viewportX = panelX + 10;
		this.viewportY = panelY + 20;

		this.controlsX = this.viewportX + this.viewportW + 10;
		this.controlsW = panelX + panelW - 10 - this.controlsX;
		this.controlsY = this.viewportY;
		this.controlsH = this.viewportH;

		int cy = this.controlsY + 4;
		this.poseBtn = addRenderableWidget(Button.builder(poseLabel(), b -> {
			this.pose = this.pose.next();
			b.setMessage(poseLabel());
			requestPreviewRefresh();
		}).bounds(this.controlsX, cy, this.controlsW, 20).build());
		cy += 24;

		this.backdropBtn = addRenderableWidget(Button.builder(backdropLabel(), b -> {
			this.backdrop = this.backdrop.next();
			b.setMessage(backdropLabel());
			requestPreviewRefresh();
		}).bounds(this.controlsX, cy, this.controlsW, 20).build());
		cy += 24;

		this.resBtn = addRenderableWidget(Button.builder(resLabel(), b -> {
			this.resolution = this.resolution.next();
			b.setMessage(resLabel());
		}).bounds(this.controlsX, cy, this.controlsW, 20).build());
		cy += 30;

		this.exportBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.studio.export"), b -> triggerExport()).bounds(this.controlsX, cy, this.controlsW, 20).build());
		cy += 24;

		addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.studio.open_folder"), b -> PngImageUtils.openFolderInExplorer(PhotoStudioExporter.getStudioExportsDir())).bounds(this.controlsX, cy, this.controlsW, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(this.controlsX, this.controlsY + this.controlsH - 20, this.controlsW, 20).build());

		requestPreviewRefresh();
	}

	private void loadCosmeticImages() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();

		this.cachedSkinImg = null;
		if (cfg.isSkinOverrideEnabled()) {
			Optional<SkinEntry> s = bridge.findSkin(cfg.getSelectedSkinFile());
			if (s.isPresent() && Files.isRegularFile(s.get().path())) {
				try { this.cachedSkinImg = ImageIO.read(s.get().path().toFile()); } catch (Exception ignored) {}
			}
		}
		if (this.cachedSkinImg == null && this.minecraft != null && this.minecraft.player != null) {
			try {
				ResourceLocation vt = this.minecraft.player.getSkin().texture();
				Optional<Resource> res = this.minecraft.getResourceManager().getResource(vt);
				if (res.isPresent()) {
					try (InputStream in = res.get().open()) { this.cachedSkinImg = ImageIO.read(in); }
				}
			} catch (Exception ignored) {}
		}
		if (this.cachedSkinImg == null) {
			this.cachedSkinImg = PhotoStudioExporter.createFallbackSkin();
		}

		this.cachedCapeImg = null;
		Optional<CapeEntry> c = bridge.findCape(cfg.getSelectedCapeId());
		if (c.isPresent() && c.get().localFile() != null && Files.isRegularFile(c.get().localFile())) {
			try {
				byte[] norm = PngImageUtils.normalizeCapeTo2x1PngBytes(c.get().localFile());
				this.cachedCapeImg = ImageIO.read(new ByteArrayInputStream(norm));
			} catch (Exception ignored) {}
		}

		this.cachedWingImg = null;
		this.cachedWingKey = "";
		this.cachedWingPresetRelPath = "";
		String wid = cfg.getSelectedWingId();
		if (!wid.isEmpty()) {
			CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(wid);
			if (preset != null) {
				this.cachedWingStyle = preset.style();
				this.cachedWingKey = preset.id();
				this.cachedWingPresetRelPath = preset.assetRelPath();
				this.cachedWingImg = PhotoStudioExporter.loadWingPresetImage(preset.assetRelPath());
			} else {
				Optional<VersionCosmeticsBridge.WingItem> wi = bridge.findWing(wid);
				if (wi.isPresent() && wi.get().customFile() != null && Files.isRegularFile(wi.get().customFile())) {
					try {
						byte[] bytes = Files.readAllBytes(wi.get().customFile());
						this.cachedWingStyle = WingStyle.PIXEL_FEATHER;
						this.cachedWingKey = wid;
						CommonWingMeshEngine.registerCustomSpriteBytes(wid, bytes);
						this.cachedWingImg = ImageIO.read(new ByteArrayInputStream(bytes));
					} catch (Exception ignored) {}
				}
			}
		}
	}

	private StudioSceneInput buildSceneInput() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		String user = (this.minecraft != null && this.minecraft.getUser() != null) ? this.minecraft.getUser().getName() : "Player";
		return new StudioSceneInput(
				user, this.cachedSkinImg, cfg.isSlimModel(), this.cachedCapeImg,
				cfg.buildLocalWingSettings(), this.cachedWingStyle, this.cachedWingImg,
				this.cachedWingKey, this.cachedWingPresetRelPath,
				this.pose, this.backdrop, this.cameraYaw, this.cameraPitch
		);
	}

	private void requestPreviewRefresh() {
		this.previewDirty = true;
		pumpPreview();
	}

	private void pumpPreview() {
		if (!this.previewDirty || !this.previewInFlight.compareAndSet(false, true)) return;
		this.previewDirty = false;
		StudioSceneInput input = buildSceneInput();
		CompletableFuture.runAsync(() -> {
			try {
				byte[] png = PhotoStudioExporter.renderPreviewPngBytes(input, 200, 250);
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						uploadPreview(png);
						this.previewInFlight.set(false);
						if (this.previewDirty) pumpPreview();
					});
				} else {
					this.previewInFlight.set(false);
				}
			} catch (Exception e) {
				this.previewInFlight.set(false);
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	private void uploadPreview(byte[] png) {
		if (this.minecraft == null) return;
		NativeImage img = null;
		try {
			img = NativeImage.read(png);
			ResourceLocation id = CgrknSHdSkins.id("studio/prev_" + (++this.previewGen) + ".png");
			DynamicTexture dyn = new DynamicTexture(id::toString, img);
			img = null;
			this.minecraft.getTextureManager().register(id, dyn);
			releasePreview();
			this.previewTextureId = id;
		} catch (Exception e) {
			if (img != null) img.close();
		}
	}

	private void releasePreview() {
		if (this.previewTextureId != null && this.minecraft != null) {
			try { this.minecraft.getTextureManager().release(this.previewTextureId); } catch (Exception ignored) {}
			this.previewTextureId = null;
		}
	}

	private void triggerExport() {
		if (this.exporting) return;
		this.exporting = true;
		if (this.exportBtn != null) this.exportBtn.active = false;
		this.statusText = Component.translatable("gui.cgrknshdskins.studio.exporting").getString();
		this.statusColor = VanillaDraw121.TEXT_YELLOW;

		StudioSceneInput input = buildSceneInput();
		StudioResolution res = this.resolution;
		CompletableFuture.runAsync(() -> {
			try {
				Path out = PhotoStudioExporter.exportHighResPoster(input, res);
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						this.exporting = false;
						if (this.exportBtn != null) this.exportBtn.active = true;
						this.statusText = Component.translatable("gui.cgrknshdskins.studio.saved", out.getFileName().toString()).getString();
						this.statusColor = VanillaDraw121.TEXT_GREEN;
					});
				}
			} catch (Exception e) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						this.exporting = false;
						if (this.exportBtn != null) this.exportBtn.active = true;
						this.statusText = "Error: " + e.getMessage();
						this.statusColor = VanillaDraw121.TEXT_RED;
					});
				}
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	private Component poseLabel() { return Component.translatable("gui.cgrknshdskins.studio.pose", Component.translatable(this.pose.translationKey())); }
	private Component backdropLabel() { return Component.translatable("gui.cgrknshdskins.studio.backdrop", Component.translatable(this.backdrop.translationKey())); }
	private Component resLabel() { return Component.translatable("gui.cgrknshdskins.studio.resolution", this.resolution.label()); }

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		int panelW = Math.min(430, this.width - 24);
		int panelH = Math.min(246, this.height - 36);
		int panelX = (this.width - panelW) / 2;
		int panelY = (this.height - panelH) / 2;

		VanillaDraw121.drawVanillaPanel(g, panelX, panelY, panelW, panelH);
		g.drawCenteredString(this.font, this.title, panelX + panelW / 2, panelY + 6, VanillaDraw121.TEXT_WHITE);

		VanillaDraw121.drawSunkenBox(g, this.viewportX, this.viewportY, this.viewportW, this.viewportH);
		if (this.previewTextureId != null) {
			int innerW = this.viewportW - 2;
			int innerH = this.viewportH - 16;
			int drawH = innerH;
			int drawW = (drawH * 4) / 5;
			if (drawW > innerW) { drawW = innerW; drawH = (drawW * 5) / 4; }
			int dx = this.viewportX + 1 + (innerW - drawW) / 2;
			int dy = this.viewportY + 1 + (innerH - drawH) / 2;
			VanillaDraw121.drawNormalizedBlit(g, this.previewTextureId, dx, dy, drawW, drawH, 0.0F, 1.0F, 0.0F, 1.0F, 0xFFFFFFFF);
		}
		g.drawCenteredString(this.font, this.font.plainSubstrByWidth(Component.translatable("gui.cgrknshdskins.studio.drag_hint").getString(), this.viewportW - 6), this.viewportX + this.viewportW / 2, this.viewportY + this.viewportH - 11, VanillaDraw121.TEXT_DARK_GRAY);

		if (!this.statusText.isEmpty()) {
			g.drawString(this.font, this.font.plainSubstrByWidth(this.statusText, this.controlsW), this.controlsX, this.controlsY + this.controlsH - 36, this.statusColor, true);
		}
		super.render(g, mouseX, mouseY, partialTick);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (button == 0 && mouseX >= this.viewportX && mouseX < this.viewportX + this.viewportW && mouseY >= this.viewportY && mouseY < this.viewportY + this.viewportH) {
			long now = System.currentTimeMillis();
			if (now - this.lastClickMs < 280L) {
				this.cameraYaw = 18.0F;
				this.cameraPitch = 8.0F;
				requestPreviewRefresh();
			} else {
				this.draggingPreview = true;
			}
			this.lastClickMs = now;
			return true;
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
		if (this.draggingPreview) {
			this.cameraYaw = (this.cameraYaw - (float) dragX * 1.35F) % 360.0F;
			this.cameraPitch = Math.clamp(this.cameraPitch + (float) dragY * 0.95F, -35.0F, 40.0F);
			long now = System.currentTimeMillis();
			if (now - this.lastDragRebuildMs >= 45L) {
				this.lastDragRebuildMs = now;
				requestPreviewRefresh();
			} else {
				this.previewDirty = true;
			}
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		if (this.draggingPreview) {
			this.draggingPreview = false;
			pumpPreview();
			return true;
		}
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public void removed() {
		releasePreview();
		super.removed();
	}

	@Override
	public void onClose() {
		releasePreview();
		if (this.minecraft != null) {
			this.minecraft.setScreen(this.parent);
		}
	}
}
