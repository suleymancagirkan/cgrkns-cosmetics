package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingModel;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Renders the 3D articulated cosmetic wings on players (both in-world and in the 3D GUI showcase).
 */
public final class CosmeticWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	private WingModel wingModel;

	public CosmeticWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
	}

	private WingModel getOrCreateModel() {
		if (this.wingModel == null) {
			this.wingModel = new WingModel(WingModel.createWingLayer().bakeRoot());
		}
		return this.wingModel;
	}

	@Override
	public void submit(
			PoseStack poseStack,
			SubmitNodeCollector submitNodeCollector,
			int packedLight,
			AvatarRenderState state,
			float yRot,
			float xRot
	) {
		if (state.isInvisible) {
			return;
		}
		String wingId = ((AvatarRenderStateWingExt) state).cgrknshdskins$getWingId();
		if (wingId == null || wingId.isBlank()) {
			return;
		}
		Identifier texture = WingManager.getInstance().resolveWingTexture(wingId);
		if (texture == null) {
			return;
		}

		WingModel model = getOrCreateModel();
		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		submitNodeCollector.submitModel(
				model,
				state,
				poseStack,
				RenderTypes.entityTranslucent(texture),
				packedLight,
				OverlayTexture.NO_OVERLAY,
				state.outlineColor
		);
		poseStack.popPose();
	}
}
