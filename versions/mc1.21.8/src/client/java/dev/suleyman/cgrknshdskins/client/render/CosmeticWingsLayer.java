package dev.suleyman.cgrknshdskins.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.companion.CommonCompanionMeshEngine;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.companion.CompanionStyle;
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
import net.minecraft.client.resources.PlayerSkin;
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
		PlayerRenderStateWingExt ext = (PlayerRenderStateWingExt) state;
		WingRenderSettings wingSettings = ext.cgrknshdskins$getWingSettings();
		CompanionRenderSettings compSettings = ext.cgrknshdskins$getCompanionSettings();

		boolean hasWing = wingSettings != null && !wingSettings.isEmpty();
		boolean hasComp = compSettings != null && !compSettings.isEmpty();
		if (!hasWing && !hasComp) {
			return;
		}

		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		PoseStack.Pose pose = poseStack.last();

		if (hasWing) {
			ResourceLocation wingTex = bridge.resolveWingTexture(wingSettings.wingId());
			if (wingTex != null) {
				WingStyle style = bridge.resolveWingStyle(wingSettings.wingId());
				String presetAssetPath = bridge.resolveWingPresetAssetPath(wingSettings.wingId());
				boolean elytraEquipped = state.chestEquipment.is(Items.ELYTRA);
				boolean wearingChestArmor = !state.chestEquipment.isEmpty() && !elytraEquipped;
				VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(wingTex));

				CommonWingMeshEngine.emitWingQuadsInBodySpace(
						style,
						wingSettings.wingId(),
						presetAssetPath,
						wingSettings,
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
			}
		}

		if (hasComp) {
			float headYawRad = (float) Math.toRadians(state.yRot);
			float headPitchRad = (float) Math.toRadians(state.xRot);
			CompanionStyle cStyle = CommonCompanionMeshEngine.resolveStyle(compSettings.companionId());

			if (cStyle == CompanionStyle.MINI_PLAYER && state.skin != null) {
				ResourceLocation dollTex = bridge.resolveCompanionDollSkinTexture(compSettings.companionId(), state.skin.texture());
				boolean slim = compSettings.usesPlayerOwnSkin() && state.skin.model() == PlayerSkin.Model.SLIM;
				if (dollTex != null) {
					VertexConsumer dvc = bufferSource.getBuffer(RenderType.entityTranslucent(dollTex));
					CommonCompanionMeshEngine.emitMiniPlayerSkinQuadsInBodySpace(
							compSettings, slim, state.isCrouching, state.walkAnimationSpeed, state.walkAnimationPos, state.fallFlyingTimeInTicks,
							headYawRad, headPitchRad, null,
							(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
								dvc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
								dvc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
								dvc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
								dvc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
							}
					);
				}
			}

			VertexConsumer cvc = bufferSource.getBuffer(RenderType.entityTranslucent(VersionCosmeticsBridge.CREATURES_ATLAS));
			CommonCompanionMeshEngine.emitCreatureOrAccentQuadsInBodySpace(
					compSettings, state.isCrouching, state.walkAnimationSpeed, state.walkAnimationPos, state.fallFlyingTimeInTicks,
					headYawRad, headPitchRad, null,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
						cvc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
						cvc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
						cvc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
						cvc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
					}
			);
		}

		poseStack.popPose();
	}
}
