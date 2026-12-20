package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.client.render.CosmeticWingsLayer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("RETURN"))
	private void cgrknshdskins$addCosmeticWingsLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent =
				(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) (Object) this;
		((LivingEntityRendererAccessor<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) (Object) this)
				.cgrknshdskins$addLayer(new CosmeticWingsLayer(parent));
	}

	@ModifyVariable(
			method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
			at = @At("HEAD"),
			argsOnly = true
	)
	private Component cgrknshdskins$decorateNametagWithBadge(
			Component displayName,
			AbstractClientPlayer player,
			Component origName,
			PoseStack poseStack,
			MultiBufferSource bufferSource,
			int packedLight,
			float partialTick
	) {
		return VersionCosmeticsBridge.decorateNameWithBadge(player.getUUID(), displayName);
	}
}
