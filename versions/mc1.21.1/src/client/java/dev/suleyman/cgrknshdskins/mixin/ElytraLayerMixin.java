package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ElytraLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ElytraLayer.class)
public abstract class ElytraLayerMixin {
	@Inject(
			method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
			at = @At("HEAD"),
			cancellable = true
	)
	private void cgrknshdskins$replaceElytraWithCosmeticWings(
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			LivingEntity entity,
			float limbSwing,
			float limbSwingAmount,
			float partialTicks,
			float ageInTicks,
			float netHeadYaw,
			float headPitch,
			CallbackInfo ci
	) {
		if (entity instanceof AbstractClientPlayer player) {
			VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
			WingRenderSettings settings = bridge.resolvePlayerWingSettings(player.getUUID());
			if (settings != null && !settings.isEmpty() && bridge.resolveWingTexture(settings.wingId()) != null) {
				ci.cancel();
			}
		}
	}
}
