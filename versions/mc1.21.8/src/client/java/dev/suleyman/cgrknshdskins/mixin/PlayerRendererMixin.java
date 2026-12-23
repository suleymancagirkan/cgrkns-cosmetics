package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.client.render.CosmeticWingsLayer;
import dev.suleyman.cgrknshdskins.client.render.PlayerRenderStateWingExt;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("RETURN"))
	private void cgrknshdskins$addCosmeticWingsLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		RenderLayerParent<PlayerRenderState, PlayerModel> parent =
				(RenderLayerParent<PlayerRenderState, PlayerModel>) (Object) this;
		((LivingEntityRendererAccessor<AbstractClientPlayer, PlayerRenderState, PlayerModel>) (Object) this)
				.cgrknshdskins$addLayer(new CosmeticWingsLayer(parent));
	}

	@Inject(
			method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V",
			at = @At("RETURN")
	)
	private void cgrknshdskins$populateBadgeAndWings(AbstractClientPlayer player, PlayerRenderState state, float partialTick, CallbackInfo ci) {
		if (state.nameTag != null) {
			state.nameTag = VersionCosmeticsBridge.decorateNameWithBadge(player.getUUID(), state.nameTag);
		}
		PlayerRenderStateWingExt ext = (PlayerRenderStateWingExt) state;
		VersionCosmeticsBridge bridge = VersionCosmeticsBridge.getInstance();
		ext.cgrknshdskins$setWingSettings(bridge.resolvePlayerWingSettings(player.getUUID()));
		ext.cgrknshdskins$setCompanionSettings(bridge.resolvePlayerCompanionSettings(player.getUUID()));
	}
}
