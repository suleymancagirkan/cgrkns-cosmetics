package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.wing.WingGeometryRenderer;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Renders 3D cosmetic wings (CraftRise 3D Voxel-Extruded Pixel-Art, 3D Sculpted Dragon Bones,
 * or 3D Layered Voxel Glider Feathers) on players both in-world and in the 3D GUI showcase.
 */
public final class CosmeticWingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
	public CosmeticWingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
		super(parent);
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
		WingManager manager = WingManager.getInstance();
		Identifier texture = manager.resolveWingTexture(wingId);
		if (texture == null) {
			return;
		}
		WingStyle style = manager.resolveWingStyle(wingId);

		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		WingGeometryRenderer.submitWing(poseStack, submitNodeCollector, packedLight, state, style, texture);
		poseStack.popPose();
	}
}
