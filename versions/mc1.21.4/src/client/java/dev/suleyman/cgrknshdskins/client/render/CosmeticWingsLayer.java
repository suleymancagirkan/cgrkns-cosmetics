package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

public final class CosmeticWingsLayer extends RenderLayer<PlayerRenderState, PlayerModel> {
	public CosmeticWingsLayer(RenderLayerParent<PlayerRenderState, PlayerModel> parent) {
		super(parent);
	}

	@Override
	public void render(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			PlayerRenderState state,
			float yRot,
			float xRot
	) {
		if (state.isInvisible) {
			return;
		}
		WingRenderSettings settings = ((PlayerRenderStateWingExt) state).cgrknshdskins$getWingSettings();
		if (settings == null || settings.isEmpty()) {
			return;
		}
		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
		ResourceLocation texture = bridge.resolveWingTexture(settings.wingId());
		if (texture == null) {
			return;
		}
		WingStyle style = bridge.resolveWingStyle(settings.wingId());
		String presetAssetPath = bridge.resolveWingPresetAssetPath(settings.wingId());

		boolean elytraEquipped = state.chestEquipment.is(Items.ELYTRA);
		boolean wearingChestArmor = !state.chestEquipment.isEmpty() && !elytraEquipped;

		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		PoseStack.Pose pose = poseStack.last();
		VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(texture));

		CommonWingMeshEngine.emitWingQuadsInBodySpace(
				style,
				settings.wingId(),
				presetAssetPath,
				settings,
				wearingChestArmor,
				state.isCrouching,
				state.walkAnimationSpeed,
				state.walkAnimationPos,
				state.fallFlyingTimeInTicks,
				elytraEquipped,
				null,
				(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
					vc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
					vc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
					vc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
					vc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
				}
		);

		poseStack.popPose();
	}
}
