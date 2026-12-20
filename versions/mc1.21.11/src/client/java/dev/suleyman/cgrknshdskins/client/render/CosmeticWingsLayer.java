package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.wing.WingGeometryRenderer;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.resources.Identifier;

/**
 * Renders customizable 3D cosmetic wings (3D Voxel-Extruded Pixel-Art, 3D Sculpted Dragon Bones,
 * 3D Layered Voxel Feathers, and 3D Floating Crystal Shards) on players in-world and in the GUI.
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
		WingRenderSettings settings = ((AvatarRenderStateWingExt) state).cgrknshdskins$getWingSettings();
		if (settings == null || settings.isEmpty()) {
			return;
		}
		WingManager manager = WingManager.getInstance();
		Identifier texture = manager.resolveWingTexture(settings.wingId());
		if (texture == null) {
			return;
		}
		WingStyle style = manager.resolveWingStyle(settings.wingId());

		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		WingGeometryRenderer.submitWing(poseStack, submitNodeCollector, packedLight, state, style, texture, settings);
		poseStack.popPose();
	}
}
