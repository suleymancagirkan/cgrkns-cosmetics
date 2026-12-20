package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.client.render.PlayerRenderStateWingExt;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WingsLayer.class)
public abstract class WingsLayerMixin {
	@Inject(
			method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/client/renderer/entity/state/HumanoidRenderState;FF)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private void cgrknshdskins$replaceElytraWithCosmeticWings(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			HumanoidRenderState state,
			float yRot,
			float xRot,
			CallbackInfo ci
	) {
		if (state instanceof PlayerRenderState playerState) {
			WingRenderSettings settings = ((PlayerRenderStateWingExt) playerState).cgrknshdskins$getWingSettings();
			if (settings != null && !settings.isEmpty() && VersionCosmeticsBridge.getInstance().resolveWingTexture(settings.wingId()) != null) {
				ci.cancel();
			}
		}
	}
}
