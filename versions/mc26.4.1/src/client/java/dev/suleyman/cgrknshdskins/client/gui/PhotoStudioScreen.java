package dev.suleyman.cgrknshdskins.client.gui;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioBackdrop;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioPose;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioResolution;
import dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.StudioSceneInput;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingEntry;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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

/**
 * In-game 3D Character Photo Studio & High-Res 2x-SSAA Transparent PNG Poster Exporter.
 */
public final class PhotoStudioScreen extends Screen {
	private final Screen parent;

	private StudioPose pose = StudioPose.HEROIC;
	private StudioBackdrop backdrop = StudioBackdrop.TRANSPARENT;
	private StudioResolution resolution = StudioResolution.QHD_1600;

	private float cameraYaw = 18.0F;
	private float cameraPitch = 8.0F;
	private boolean draggingPreview = false;
	private long lastDragRebuildMs = 0L;

	private BufferedImage cachedSkinImg;
	private BufferedImage cachedCapeImg;
	private BufferedImage cachedWingImg;
	private String cachedWingKey = "";
	private String cachedWingPresetRelPath = "";
	private WingStyle cachedWingStyle = WingStyle.PIXEL_FEATHER;

	private Identifier previewTextureId;
	private TextureResources previewResources;
	private long previewGen = 0L;
	private final AtomicBoolean previewRenderInFlight = new AtomicBoolean(false);
	private volatile boolean previewDirty = true;
	private boolean exporting = false;
	private String statusText = "";
	private int statusColor = VanillaUiDrawHelper.TEXT_GRAY;

	private int viewportX, viewportY, viewportW, viewportH;
	private int controlsX, controlsY, controlsW, controlsH;

	private Button poseButton;
	private Button backdropButton;
	private Button resolutionButton;
	private Button exportButton;

	public PhotoStudioScreen(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.studio.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		loadActiveCosmeticImages();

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

		int btnW = this.controlsW;
		int cy = this.controlsY + 4;

		this.poseButton = addRenderableWidget(Button.builder(getPoseLabel(), btn -> {
			this.pose = this.pose.next();
			if (this.pose == StudioPose.BACK_SHOWCASE) {
				this.cameraYaw = 16.0F;
			}
			this.poseButton.setMessage(getPoseLabel());
			requestPreviewRefresh();
		}).bounds(this.controlsX, cy, btnW, 20).build());
		cy += 24;

		this.backdropButton = addRenderableWidget(Button.builder(getBackdropLabel(), btn -> {
			this.backdrop = this.backdrop.next();
			this.backdropButton.setMessage(getBackdropLabel());
			requestPreviewRefresh();
		}).bounds(this.controlsX, cy, btnW, 20).build());
		cy += 24;

		this.resolutionButton = addRenderableWidget(Button.builder(getResolutionLabel(), btn -> {
			this.resolution = this.resolution.next();
			this.resolutionButton.setMessage(getResolutionLabel());
		}).bounds(this.controlsX, cy, btnW, 20).build());
		cy += 30;

		this.exportButton = addRenderableWidget(Button.builder(
				Component.translatable("gui.cgrknshdskins.studio.export"),
				btn -> triggerHighResExport()
		).bounds(this.controlsX, cy, btnW, 20).build());
		cy += 24;

		addRenderableWidget(Button.builder(
				Component.translatable("gui.cgrknshdskins.studio.open_folder"),
				btn -> PngImageUtils.openFolderInExplorer(PhotoStudioExporter.getStudioExportsDir())
		).bounds(this.controlsX, cy, btnW, 20).build());

		addRenderableWidget(Button.builder(
				CommonComponents.GUI_DONE,
				btn -> onClose()
		).bounds(this.controlsX, this.controlsY + this.controlsH - 20, btnW, 20).build());

		requestPreviewRefresh();
	}

	private void loadActiveCosmeticImages() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		this.cachedSkinImg = null;
		if (cfg.isSkinOverrideEnabled()) {
			Optional<SkinEntry> skinOpt = HdSkinManager.getInstance().findSkin(cfg.getSelectedSkinFile());
			if (skinOpt.isPresent() && Files.isRegularFile(skinOpt.get().path())) {
				try {
					this.cachedSkinImg = ImageIO.read(skinOpt.get().path().toFile());
				} catch (Exception ignored) {
				}
			}
		}
		if (this.cachedSkinImg == null && this.minecraft != null && this.minecraft.player != null) {
			try {
				Identifier vanillaTex = this.minecraft.player.getSkin().body().texturePath();
				Optional<Resource> res = this.minecraft.getResourceManager().getResource(vanillaTex);
				if (res.isPresent()) {
					try (InputStream in = res.get().open()) {
						this.cachedSkinImg = ImageIO.read(in);
					}
				}
			} catch (Exception ignored) {
			}
		}
		if (this.cachedSkinImg == null) {
			this.cachedSkinImg = PhotoStudioExporter.createFallbackSkin();
		}

		this.cachedCapeImg = null;
		Optional<CapeEntry> capeOpt = CapeManager.getInstance().findCape(cfg.getSelectedCapeId());
		if (capeOpt.isPresent() && capeOpt.get().localFile() != null && Files.isRegularFile(capeOpt.get().localFile())) {
			try {
				byte[] norm = PngImageUtils.normalizeCapeTo2x1PngBytes(capeOpt.get().localFile());
				this.cachedCapeImg = ImageIO.read(new ByteArrayInputStream(norm));
			} catch (Exception ignored) {
			}
		}

		this.cachedWingImg = null;
		this.cachedWingKey = "";
		this.cachedWingPresetRelPath = "";
		String wingId = cfg.getSelectedWingId();
		if (!wingId.isEmpty()) {
			CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(wingId);
			if (preset != null) {
				this.cachedWingStyle = preset.style();
				this.cachedWingKey = preset.id();
				this.cachedWingPresetRelPath = preset.assetRelPath();
				this.cachedWingImg = PhotoStudioExporter.loadWingPresetImage(preset.assetRelPath());
			} else {
				Optional<WingEntry> customOpt = WingManager.getInstance().findWingById(wingId);
				if (customOpt.isPresent() && customOpt.get().localFile() != null && Files.isRegularFile(customOpt.get().localFile())) {
					try {
						byte[] bytes = Files.readAllBytes(customOpt.get().localFile());
						this.cachedWingStyle = WingStyle.PIXEL_FEATHER;
						this.cachedWingKey = wingId;
						CommonWingMeshEngine.registerCustomSpriteBytes(wingId, bytes);
						this.cachedWingImg = ImageIO.read(new ByteArrayInputStream(bytes));
					} catch (Exception ignored) {
					}
				}
			}
		}
	}

	private StudioSceneInput buildSceneInput() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		String username = (this.minecraft != null && this.minecraft.getUser() != null)
				? this.minecraft.getUser().getName()
				: "Player";
		WingRenderSettings ws = cfg.buildLocalWingSettings();
		return new StudioSceneInput(
				username,
				this.cachedSkinImg,
				cfg.isSlimModel(),
				this.cachedCapeImg,
				ws,
				this.cachedWingStyle,
				this.cachedWingImg,
				this.cachedWingKey,
				this.cachedWingPresetRelPath,
				this.pose,
				this.backdrop,
				this.cameraYaw,
				this.cameraPitch
		);
	}

	private void requestPreviewRefresh() {
		this.previewDirty = true;
		pumpPreviewRenderIfNeeded();
	}

	private void pumpPreviewRenderIfNeeded() {
		if (!this.previewDirty || !this.previewRenderInFlight.compareAndSet(false, true)) {
			return;
		}
		this.previewDirty = false;
		final StudioSceneInput input = buildSceneInput();
		CompletableFuture.runAsync(() -> {
			try {
				byte[] png = PhotoStudioExporter.renderPreviewPngBytes(input, 200, 250);
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						uploadPreviewPng(png);
						this.previewRenderInFlight.set(false);
						if (this.previewDirty) {
							pumpPreviewRenderIfNeeded();
						}
					});
				} else {
					this.previewRenderInFlight.set(false);
				}
			} catch (Exception e) {
				this.previewRenderInFlight.set(false);
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	private void uploadPreviewPng(byte[] pngBytes) {
		if (this.minecraft == null) {
			return;
		}
		NativeImage img = null;
		try {
			img = NativeImage.read(pngBytes);
			Identifier newId = CgrknSHdSkins.id("studio/preview_" + (++this.previewGen) + ".png");
			TextureResources res = TextureResources.from2dImage(newId::toString, img);
			img = null;
			this.minecraft.getTextureManager().registerProvider(newId, new ExternalTextureProvider(res));
			releasePreviewTexture();
			this.previewTextureId = newId;
			this.previewResources = res;
		} catch (Exception e) {
			if (img != null) {
				img.close();
			}
		}
	}

	private void releasePreviewTexture() {
		if (this.previewTextureId != null && this.minecraft != null) {
			try {
				this.minecraft.getTextureManager().release(this.previewTextureId);
			} catch (Exception ignored) {
			}
			this.previewTextureId = null;
		}
		if (this.previewResources != null) {
			try {
				this.previewResources.close();
			} catch (Exception ignored) {
			}
			this.previewResources = null;
		}
	}

	private void triggerHighResExport() {
		if (this.exporting) {
			return;
		}
		this.exporting = true;
		if (this.exportButton != null) {
			this.exportButton.active = false;
		}
		this.statusText = Component.translatable("gui.cgrknshdskins.studio.exporting").getString();
		this.statusColor = VanillaUiDrawHelper.TEXT_YELLOW;

		final StudioSceneInput input = buildSceneInput();
		final StudioResolution res = this.resolution;
		CompletableFuture.runAsync(() -> {
			try {
				Path out = PhotoStudioExporter.exportHighResPoster(input, res);
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						this.exporting = false;
						if (this.exportButton != null) {
							this.exportButton.active = true;
						}
						this.statusText = Component.translatable("gui.cgrknshdskins.studio.saved", out.getFileName().toString()).getString();
						this.statusColor = VanillaUiDrawHelper.TEXT_GREEN;
					});
				}
			} catch (Exception e) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null) {
					mc.execute(() -> {
						this.exporting = false;
						if (this.exportButton != null) {
							this.exportButton.active = true;
						}
						this.statusText = "Hata: " + e.getMessage();
						this.statusColor = VanillaUiDrawHelper.TEXT_RED;
					});
				}
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	private Component getPoseLabel() {
		return Component.translatable("gui.cgrknshdskins.studio.pose", Component.translatable(this.pose.translationKey()));
	}

	private Component getBackdropLabel() {
		return Component.translatable("gui.cgrknshdskins.studio.backdrop", Component.translatable(this.backdrop.translationKey()));
	}

	private Component getResolutionLabel() {
		return Component.translatable("gui.cgrknshdskins.studio.resolution", this.resolution.label());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		int panelW = Math.min(430, this.width - 24);
		int panelH = Math.min(246, this.height - 36);
		int panelX = (this.width - panelW) / 2;
		int panelY = (this.height - panelH) / 2;

		VanillaUiDrawHelper.drawVanillaPanel(graphics, panelX, panelY, panelW, panelH);
		graphics.centeredText(this.font, this.title, panelX + panelW / 2, panelY + 6, VanillaUiDrawHelper.TEXT_WHITE);

		VanillaUiDrawHelper.drawSunkenBox(graphics, this.viewportX, this.viewportY, this.viewportW, this.viewportH);
		if (this.previewTextureId != null) {
			int innerW = this.viewportW - 2;
			int innerH = this.viewportH - 16;
			// Preserve 4:5 poster aspect ratio centered inside sunken studio box
			int drawH = innerH;
			int drawW = (drawH * 4) / 5;
			if (drawW > innerW) {
				drawW = innerW;
				drawH = (drawW * 5) / 4;
			}
			int dx = this.viewportX + 1 + (innerW - drawW) / 2;
			int dy = this.viewportY + 1 + (innerH - drawH) / 2;
			graphics.blit(this.previewTextureId, dx, dy, dx + drawW, dy + drawH, 0.0f, 1.0f, 0.0f, 1.0f);
		}

		Component hint = Component.translatable("gui.cgrknshdskins.studio.drag_hint");
		String clippedHint = this.font.plainSubstrByWidth(hint.getString(), this.viewportW - 6);
		graphics.centeredText(this.font, clippedHint, this.viewportX + this.viewportW / 2, this.viewportY + this.viewportH - 11, VanillaUiDrawHelper.TEXT_DARK_GRAY);

		if (!this.statusText.isEmpty()) {
			String clippedStatus = this.font.plainSubstrByWidth(this.statusText, this.controlsW);
			graphics.text(this.font, clippedStatus, this.controlsX, this.controlsY + this.controlsH - 36, this.statusColor, true);
		}

		super.extractRenderState(graphics);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (event.isLeftMouse()
				&& event.x() >= this.viewportX && event.x() < this.viewportX + this.viewportW
				&& event.y() >= this.viewportY && event.y() < this.viewportY + this.viewportH) {
			if (doubleClick) {
				this.cameraYaw = 18.0F;
				this.cameraPitch = 8.0F;
				requestPreviewRefresh();
			} else {
				this.draggingPreview = true;
			}
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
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
		return super.mouseDragged(event, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.draggingPreview) {
			this.draggingPreview = false;
			pumpPreviewRenderIfNeeded();
			return true;
		}
		return super.mouseReleased(event);
	}

	@Override
	public void removed() {
		releasePreviewTexture();
		super.removed();
	}

	@Override
	public void onClose() {
		releasePreviewTexture();
		if (this.minecraft != null) {
			this.minecraft.gui.setScreen(this.parent);
		}
	}
}
