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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class CosmeticWingsLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
	public CosmeticWingsLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
		super(parent);
	}

	@Override
	public void render(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			AbstractClientPlayer player,
			float limbSwing,
			float limbSwingAmount,
			float partialTicks,
			float ageInTicks,
			float netHeadYaw,
			float headPitch
	) {
		if (player.isInvisible()) {
			return;
		}
		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
		WingRenderSettings wingSettings = bridge.resolvePlayerWingSettings(player.getUUID());
		CompanionRenderSettings compSettings = bridge.resolvePlayerCompanionSettings(player.getUUID());

		boolean hasWing = wingSettings != null && !wingSettings.isEmpty();
		boolean hasComp = compSettings != null && !compSettings.isEmpty();
		if (!hasWing && !hasComp) {
			return;
		}

		ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
		boolean elytraEquipped = chest.is(Items.ELYTRA);
		boolean wearingChestArmor = !chest.isEmpty() && !elytraEquipped;
		float fallFlyingTicks = player.isFallFlying() ? (player.getFallFlyingTicks() + partialTicks) : 0.0F;

		poseStack.pushPose();
		this.getParentModel().body.translateAndRotate(poseStack);
		PoseStack.Pose pose = poseStack.last();

		if (hasWing) {
			ResourceLocation texture = bridge.resolveWingTexture(wingSettings.wingId());
			if (texture != null) {
				WingStyle style = bridge.resolveWingStyle(wingSettings.wingId());
				String presetAssetPath = bridge.resolveWingPresetAssetPath(wingSettings.wingId());
				VertexConsumer vc = bufferSource.getBuffer(RenderType.entityTranslucent(texture));

				CommonWingMeshEngine.emitWingQuadsInBodySpace(
						style,
						wingSettings.wingId(),
						presetAssetPath,
						wingSettings,
						wearingChestArmor,
						player.isCrouching(),
						limbSwingAmount,
						limbSwing,
						fallFlyingTicks,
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
			float headYawRad = (float) Math.toRadians(netHeadYaw);
			float headPitchRad = (float) Math.toRadians(headPitch);
			CompanionStyle cStyle = CommonCompanionMeshEngine.resolveStyle(compSettings.companionId());
			PlayerSkin pSkin = player.getSkin();

			if (cStyle == CompanionStyle.MINI_PLAYER && pSkin != null) {
				ResourceLocation dollTex = bridge.resolveCompanionDollSkinTexture(compSettings.companionId(), pSkin.texture());
				boolean slim = compSettings.usesPlayerOwnSkin() && pSkin.model() == PlayerSkin.Model.SLIM;
				if (dollTex != null) {
					VertexConsumer dvc = bufferSource.getBuffer(RenderType.entityTranslucent(dollTex));
					CommonCompanionMeshEngine.emitMiniPlayerSkinQuadsInBodySpace(
							compSettings, slim, player.isCrouching(), limbSwingAmount, limbSwing, fallFlyingTicks,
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
					compSettings, player.isCrouching(), limbSwingAmount, limbSwing, fallFlyingTicks,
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
