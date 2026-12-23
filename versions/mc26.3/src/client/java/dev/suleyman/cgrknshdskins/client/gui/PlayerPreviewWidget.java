package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.function.Supplier;

/**
 * Full 3D character & cosmetic showcase widget powered by Minecraft 26.4.1 AvatarRenderState.
 * Renders HD skins, 3D Skin Layers, waving 3D Capes, and Cape-textured 3D Elytras with
 * smooth auto-turn between Front (Skins) and Back (Capes) views plus 360-degree drag rotation.
 */
public final class PlayerPreviewWidget extends AbstractWidget {
	public static final float FRONT_SHOWCASE_YAW = 25.0f;
	public static final float BACK_CAPE_SHOWCASE_YAW = 205.0f;

	private static final float DEFAULT_ROTATION_X = -6.0f;
	private static final float ROTATION_X_LIMIT = 40.0f;
	private static final float ROTATION_SENSITIVITY = 2.4f;
	private static final int FULL_BRIGHT_LIGHT = 15728880;

	private final Font font;
	private final Supplier<PlayerSkin> skinSupplier;
	private final Supplier<String> captionSupplier;
	private Supplier<WingRenderSettings> wingSettingsSupplier = () -> WingRenderSettings.NONE;
	private Supplier<CompanionRenderSettings> companionSettingsSupplier = () -> CompanionRenderSettings.NONE;

	private final long startNanos = Util.getNanos();

	private float rotationX = DEFAULT_ROTATION_X;
	private float rotationY = FRONT_SHOWCASE_YAW;
	private Float targetRotationY = null;
	private boolean elytraPreviewMode = false;
	private long lastFrameNanos = 0L;

	public PlayerPreviewWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			Supplier<PlayerSkin> skinSupplier,
			Supplier<String> captionSupplier
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.skinSupplier = skinSupplier;
		this.captionSupplier = captionSupplier;
	}

	public void resetRotation(boolean faceBackForCape) {
		this.rotationX = DEFAULT_ROTATION_X;
		this.targetRotationY = faceBackForCape ? BACK_CAPE_SHOWCASE_YAW : FRONT_SHOWCASE_YAW;
	}

	public void animateToShowcaseAngle(float desiredYaw) {
		this.targetRotationY = desiredYaw;
	}

	public boolean isElytraPreviewMode() {
		return this.elytraPreviewMode;
	}

	public void setElytraPreviewMode(boolean elytraPreviewMode) {
		this.elytraPreviewMode = elytraPreviewMode;
	}

	public void setWingSettingsSupplier(Supplier<WingRenderSettings> wingSettingsSupplier) {
		this.wingSettingsSupplier = wingSettingsSupplier != null ? wingSettingsSupplier : () -> WingRenderSettings.NONE;
	}

	public void setCompanionSettingsSupplier(Supplier<CompanionRenderSettings> companionSettingsSupplier) {
		this.companionSettingsSupplier = companionSettingsSupplier != null ? companionSettingsSupplier : () -> CompanionRenderSettings.NONE;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		long nowNanos = Util.getNanos();
		float dt = this.lastFrameNanos == 0L
				? 0.016f
				: Math.clamp((nowNanos - this.lastFrameNanos) / 1_000_000_000.0f, 0.001f, 0.1f);
		this.lastFrameNanos = nowNanos;

		if (this.targetRotationY != null) {
			float diff = Mth.wrapDegrees(this.targetRotationY - this.rotationY);
			if (Math.abs(diff) < 0.5f) {
				this.rotationY = this.targetRotationY;
				this.targetRotationY = null;
			} else {
				this.rotationY = (this.rotationY + diff * Math.min(1.0f, dt * 10.0f)) % 360.0f;
			}
		}

		VanillaUiDrawHelper.drawSunkenBox(graphics, x, y, w, h);
		graphics.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xCC050505, 0xCC161616);

		PlayerSkin skin = this.skinSupplier.get();
		if (skin != null) {
			// Subtract startNanos in 64-bit long BEFORE dividing so 32-bit float never loses sub-frame precision!
			float timeSeconds = (float) ((nowNanos - this.startNanos) * 1.0e-9D);
			int footerHeight = 24;
			int viewportTop = y + 4;
			int viewportBottom = Math.max(viewportTop + 32, y + h - footerHeight);
			int viewportHeight = viewportBottom - viewportTop;

			AvatarRenderState state = buildShowcaseRenderState(skin, timeSeconds);
			float entityScale = viewportHeight * 0.42f;

			float pitchRad = this.rotationX * ((float) Math.PI / 180.0f);
			Quaternionf poseRotation = new Quaternionf().rotateZ((float) Math.PI);
			Quaternionf cameraAngle = new Quaternionf().rotateX(pitchRad);
			poseRotation.mul(cameraAngle);

			Vector3f translation = new Vector3f(0.0f, state.boundingBoxHeight / 2.0f + 0.0625f, 0.0f);
			graphics.entity(
					state,
					entityScale,
					translation,
					poseRotation,
					cameraAngle,
					x + 2,
					viewportTop,
					x + w - 2,
					viewportBottom
			);
		}

		// Footer info bar inside the 3D showcase viewport
		int footerY = y + h - 23;
		graphics.fill(x + 1, footerY, x + w - 1, y + h - 1, 0xBB0A0A0A);
		graphics.fill(x + 1, footerY, x + w - 1, footerY + 1, VanillaUiDrawHelper.COLOR_BEVEL_DARK);

		String caption = this.captionSupplier != null ? this.captionSupplier.get() : "";
		if (caption != null && !caption.isEmpty()) {
			String trimmed = this.font.plainSubstrByWidth(caption, w - 8);
			graphics.centeredText(this.font, trimmed, x + w / 2, footerY + 3, VanillaUiDrawHelper.TEXT_WHITE);
		}

		Component dragHint = Component.translatable("gui.cgrknshdskins.preview.drag_hint");
		graphics.centeredText(this.font, dragHint, x + w / 2, footerY + 13, VanillaUiDrawHelper.TEXT_DARK_GRAY);
	}

	private AvatarRenderState buildShowcaseRenderState(PlayerSkin skin, float timeSeconds) {
		AvatarRenderState state = new AvatarRenderState();
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.player != null) {
			state.entityType = mc.player.getType();
		}
		state.skin = skin;
		state.pose = Pose.STANDING;
		state.boundingBoxWidth = 0.6f;
		state.boundingBoxHeight = 1.8f;
		state.eyeHeight = 1.62f;
		state.scale = 1.0f;
		state.ageScale = 1.0f;
		state.lightCoords = FULL_BRIGHT_LIGHT;
		state.outlineColor = 0;

		// Subtle idle breathing, arm sway & natural head motion
		state.ageInTicks = timeSeconds * 20.0f;
		state.bodyRot = 180.0f - this.rotationY;
		state.yRot = Mth.sin(timeSeconds * 0.7f) * 3.5f;
		state.xRot = Mth.cos(timeSeconds * 0.5f) * 2.0f;

		// Enable all 3D skin layers + cape
		state.showHat = true;
		state.showJacket = true;
		state.showLeftSleeve = true;
		state.showRightSleeve = true;
		state.showLeftPants = true;
		state.showRightPants = true;
		state.showCape = (skin.cape() != null);

		// Gentle silk breeze wave on the 3D cape
		state.capeLean = 7.0f + Mth.sin(timeSeconds * 1.4f) * 3.0f;
		state.capeFlap = 2.5f + Mth.cos(timeSeconds * 1.9f) * 2.2f;
		state.capeLean2 = Mth.sin(timeSeconds * 0.9f) * 2.0f;

		// Equipment defaults + optional 3D Elytra showcase mode
		state.headEquipment = ItemStack.EMPTY;
		state.legsEquipment = ItemStack.EMPTY;
		state.feetEquipment = ItemStack.EMPTY;
		if (this.elytraPreviewMode) {
			state.chestEquipment = new ItemStack(Items.ELYTRA);
			state.elytraRotX = 0.2617994f + Mth.sin(timeSeconds * 1.3f) * 0.02f;
			state.elytraRotZ = -0.2617994f - Mth.cos(timeSeconds * 1.3f) * 0.025f;
			state.elytraRotY = 0.0f;
		} else {
			state.chestEquipment = ItemStack.EMPTY;
		}

		WingRenderSettings previewWing = this.wingSettingsSupplier != null
				? this.wingSettingsSupplier.get()
				: WingRenderSettings.NONE;
		CompanionRenderSettings previewComp = this.companionSettingsSupplier != null
				? this.companionSettingsSupplier.get()
				: CompanionRenderSettings.NONE;
		((AvatarRenderStateWingExt) state).cgrknshdskins$setWingSettings(previewWing);
		((AvatarRenderStateWingExt) state).cgrknshdskins$setCompanionSettings(previewComp);
		if (this.elytraPreviewMode && previewWing != null && !previewWing.isEmpty()) {
			state.fallFlyingTimeInTicks = 12.0f;
		}

		return state;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		this.targetRotationY = null;
		if (doubleClick) {
			this.rotationX = DEFAULT_ROTATION_X;
			this.rotationY = FRONT_SHOWCASE_YAW;
		}
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		this.targetRotationY = null;
		this.rotationX = Math.clamp(this.rotationX - (float) dragY * ROTATION_SENSITIVITY, -ROTATION_X_LIMIT, ROTATION_X_LIMIT);
		this.rotationY = (this.rotationY + (float) dragX * ROTATION_SENSITIVITY) % 360.0f;
	}

	@Override
	public void playDownSound(SoundManager soundManager) {
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}

	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}
}
