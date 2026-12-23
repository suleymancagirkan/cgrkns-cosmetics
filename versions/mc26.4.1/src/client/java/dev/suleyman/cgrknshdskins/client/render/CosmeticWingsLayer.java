package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.companion.CompanionGeometryRenderer;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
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
 * Renders customizable 3D cosmetic wings AND floating animated 3D Mini-Figurine Companions
 * on players in-world and in the 3D GUI showcase.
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
		AvatarRenderStateWingExt ext = (AvatarRenderStateWingExt) state;
		WingRenderSettings wingSettings = ext.cgrknshdskins$getWingSettings();
		CompanionRenderSettings companionSettings = ext.cgrknshdskins$getCompanionSettings();

		boolean hasWing = wingSettings != null && !wingSettings.isEmpty();
		boolean hasCompanion = companionSettings != null && !companionSettings.isEmpty();
		if (!hasWing && !hasCompanion) {
			return;
		}

		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);

		if (hasWing) {
			WingManager manager = WingManager.getInstance();
			Identifier texture = manager.resolveWingTexture(wingSettings.wingId());
			if (texture != null) {
				WingStyle style = manager.resolveWingStyle(wingSettings.wingId());
				WingGeometryRenderer.submitWing(poseStack, submitNodeCollector, packedLight, state, style, texture, wingSettings);
			}
		}

		if (hasCompanion) {
			CompanionGeometryRenderer.submitCompanion(poseStack, submitNodeCollector, packedLight, state, companionSettings);
		}

		poseStack.popPose();
	}
}
