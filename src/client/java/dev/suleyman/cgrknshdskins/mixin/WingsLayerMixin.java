package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hides the vanilla bulky Elytra model when the player has 3D Cosmetic Wings equipped,
 * so Elytra flight seamlessly glides using the player's 3D Cosmetic Wings without clipping.
 */
@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
	@Inject(
			method = "submit(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private void cgrknshdskins$replaceElytraWithCosmeticWings(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			HumanoidRenderState state,
			float yRot,
			float xRot,
			CallbackInfo ci
	) {
		if (state instanceof AvatarRenderState avatarState) {
			String wingId = ((AvatarRenderStateWingExt) avatarState).cgrknshdskins$getWingId();
			if (wingId != null && !wingId.isBlank() && WingManager.getInstance().resolveWingTexture(wingId) != null) {
				ci.cancel();
			}
		}
	}
}
