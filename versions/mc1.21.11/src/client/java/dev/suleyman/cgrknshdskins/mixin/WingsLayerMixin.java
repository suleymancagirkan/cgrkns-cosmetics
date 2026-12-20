package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.WingsLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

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
			WingRenderSettings settings = ((AvatarRenderStateWingExt) avatarState).cgrknshdskins$getWingSettings();
			if (settings != null && !settings.isEmpty() && WingManager.getInstance().resolveWingTexture(settings.wingId()) != null) {
				ci.cancel();
			}
		}
	}
}
