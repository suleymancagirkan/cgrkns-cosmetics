package dev.suleyman.cgrknshdskins.client.gui;

import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.navigation.FocusNavigationEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.function.Supplier;

/**
 * Interactive 3D player model preview widget inside a vanilla sunken viewport.
 * Supports click-and-drag rotation, double-click pose reset, subtle idle breathing pose,
 * and live switching between Classic (4px) and Slim (3px) player models.
 */
public final class PlayerPreviewWidget extends AbstractWidget {
	private static final float DEFAULT_ROTATION_X = -6.0f;
	private static final float DEFAULT_ROTATION_Y = 28.0f;
	private static final float ROTATION_X_LIMIT = 45.0f;
	private static final float ROTATION_SENSITIVITY = 2.4f;
	private static final float PIVOT_Y = -1.0625f;

	private final Font font;
	private final IdlePlayerModel wideModel;
	private final IdlePlayerModel slimModel;
	private final Supplier<PlayerSkin> skinSupplier;
	private final Supplier<String> captionSupplier;

	private float rotationX = DEFAULT_ROTATION_X;
	private float rotationY = DEFAULT_ROTATION_Y;

	public PlayerPreviewWidget(
			int x,
			int y,
			int width,
			int height,
			Font font,
			EntityModelSet entityModels,
			Supplier<PlayerSkin> skinSupplier,
			Supplier<String> captionSupplier
	) {
		super(x, y, width, height, CommonComponents.EMPTY);
		this.font = font;
		this.wideModel = new IdlePlayerModel(entityModels.bakeLayer(ModelLayers.PLAYER));
		this.slimModel = new IdlePlayerModel(entityModels.bakeLayer(ModelLayers.PLAYER_SLIM));
		this.skinSupplier = skinSupplier;
		this.captionSupplier = captionSupplier;
	}

	public void resetRotation() {
		this.rotationX = DEFAULT_ROTATION_X;
		this.rotationY = DEFAULT_ROTATION_Y;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics) {
		int x = getX();
		int y = getY();
		int w = getWidth();
		int h = getHeight();

		VanillaUiDrawHelper.drawSunkenBox(graphics, x, y, w, h);

		// Subtle vertical gradient inside the 3D viewport like the vanilla inventory player box
		graphics.fillGradient(x + 1, y + 1, x + w - 1, y + h - 1, 0xCC050505, 0xCC161616);

		PlayerSkin skin = this.skinSupplier.get();
		if (skin != null) {
			IdlePlayerModel activeModel = skin.model() == PlayerModelType.SLIM ? this.slimModel : this.wideModel;
			float timeSeconds = (Util.getNanos() / 1_000_000_000.0f);
			activeModel.setIdleTime(timeSeconds);

			int footerHeight = 24;
			int viewportTop = y + 4;
			int viewportBottom = Math.max(viewportTop + 32, y + h - footerHeight);
			int viewportHeight = viewportBottom - viewportTop;
			float fitScale = 0.88f * viewportHeight / 2.125f;

			graphics.skin(
					activeModel,
					skin.body().texturePath(),
					fitScale,
					this.rotationX,
					this.rotationY,
					PIVOT_Y,
					x + 2,
					viewportTop,
					x + w - 2,
					viewportBottom
			);
		}

		// Footer info bar inside the preview viewport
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

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (doubleClick) {
			resetRotation();
		}
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		this.rotationX = Math.clamp(this.rotationX - (float) dragY * ROTATION_SENSITIVITY, -ROTATION_X_LIMIT, ROTATION_X_LIMIT);
		this.rotationY = (this.rotationY + (float) dragX * ROTATION_SENSITIVITY) % 360.0f;
	}

	@Override
	public void playDownSound(SoundManager soundManager) {
		// Silent drag interaction just like vanilla PlayerSkinWidget
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
	}

	@Override
	public ComponentPath nextFocusPath(FocusNavigationEvent event) {
		return null;
	}

	/**
	 * Applies a subtle vanilla idle breathing & natural arm sway pose during setupAnim.
	 * Child sleeves/hat inherit parent rotations automatically in Minecraft 26.4.1's ModelPart hierarchy.
	 */
	private static final class IdlePlayerModel extends Model.Simple {
		private final ModelPart head;
		private final ModelPart rightArm;
		private final ModelPart leftArm;
		private float idleTimeSeconds;

		private IdlePlayerModel(ModelPart root) {
			super(root, RenderTypes::entityTranslucent);
			this.head = root.hasChild("head") ? root.getChild("head") : null;
			this.rightArm = root.hasChild("right_arm") ? root.getChild("right_arm") : null;
			this.leftArm = root.hasChild("left_arm") ? root.getChild("left_arm") : null;
		}

		private void setIdleTime(float idleTimeSeconds) {
			this.idleTimeSeconds = idleTimeSeconds;
		}

		@Override
		public void setupAnim(Unit state) {
			super.setupAnim(state);
			float t = this.idleTimeSeconds;
			if (this.head != null) {
				this.head.yRot = Mth.sin(t * 0.7f) * 0.04f;
				this.head.xRot = Mth.cos(t * 0.5f) * 0.025f;
			}
			if (this.rightArm != null) {
				this.rightArm.zRot = 0.055f + Mth.cos(t * 1.35f) * 0.03f;
				this.rightArm.xRot = Mth.sin(t * 1.05f) * 0.035f;
			}
			if (this.leftArm != null) {
				this.leftArm.zRot = -0.055f - Mth.cos(t * 1.35f) * 0.03f;
				this.leftArm.xRot = -Mth.sin(t * 1.05f) * 0.035f;
			}
		}
	}
}
