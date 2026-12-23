package dev.suleyman.cgrknshdskins.companion;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;

/**
 * Submits floating animated 3D Mini-Figurine Companion quads via {@link SubmitNodeCollector}.
 */
public final class CompanionGeometryRenderer {
	private CompanionGeometryRenderer() {
	}

	public static void submitCompanion(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			AvatarRenderState state,
			CompanionRenderSettings settings
	) {
		if (settings == null || settings.isEmpty()) {
			return;
		}
		float headYawRad = (float) Math.toRadians(state.yRot);
		float headPitchRad = (float) Math.toRadians(state.xRot);
		CompanionStyle style = CommonCompanionMeshEngine.resolveStyle(settings.companionId());

		// Pass 1: Chibi Mini-Player HD Skin + 3D Outer Layers (for Mini-Me or Custom Skin Doll)
		if (style == CompanionStyle.MINI_PLAYER && state.skin != null && state.skin.body() != null) {
			Identifier playerSkinId = state.skin.body().texturePath();
			Identifier dollSkinId = CompanionManager.getInstance().resolveDollSkinTexture(settings.companionId(), playerSkinId);
			boolean slim = settings.usesPlayerOwnSkin() && state.skin.model() == PlayerModelType.SLIM;
			if (dollSkinId != null) {
				collector.submitCustomGeometry(
						poseStack,
						RenderTypes.entityTranslucent(dollSkinId),
						(pose, vc) -> CommonCompanionMeshEngine.emitMiniPlayerSkinQuadsInBodySpace(
								settings,
								slim,
								state.isCrouching,
								state.walkAnimationSpeed,
								state.walkAnimationPos,
								state.fallFlyingTimeInTicks,
								headYawRad,
								headPitchRad,
								null,
								(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
									vc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
									vc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
									vc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
									vc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
								}
						)
				);
			}
		}

		// Pass 2: 3D Creature Mesh (Dragon / Phoenix / Arcane Orb / Axolotl) OR Mini-Me's Fairy Wings & Halo
		collector.submitCustomGeometry(
				poseStack,
				RenderTypes.entityTranslucent(CompanionManager.CREATURES_ATLAS_TEXTURE),
				(pose, vc) -> CommonCompanionMeshEngine.emitCreatureOrAccentQuadsInBodySpace(
						settings,
						state.isCrouching,
						state.walkAnimationSpeed,
						state.walkAnimationPos,
						state.fallFlyingTimeInTicks,
						headYawRad,
						headPitchRad,
						null,
						(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
							vc.addVertex(pose, x0, y0, z0).setColor(argb).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
							vc.addVertex(pose, x1, y1, z1).setColor(argb).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
							vc.addVertex(pose, x2, y2, z2).setColor(argb).setUv(u2, v2).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
							vc.addVertex(pose, x3, y3, z3).setColor(argb).setUv(u3, v3).setOverlay(OverlayTexture.NO_OVERLAY).setLight(packedLight).setNormal(pose, nx, ny, nz);
						}
				)
		);
	}
}
