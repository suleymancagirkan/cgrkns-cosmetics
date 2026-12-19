package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.nametag.NametagBadgeHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("HEAD"), cancellable = true)
	private void cgrknshdskins$showOwnNametagInThirdPerson(Avatar avatar, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null
				&& avatar == mc.player
				&& NametagBadgeHelper.isOwnNametagEnabled()
				&& !mc.gui.hud.isHidden()
				&& !avatar.isInvisible()
				&& !avatar.isVehicle()) {
			cir.setReturnValue(true);
		}
	}

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("RETURN")
	)
	private void cgrknshdskins$prependModPixelBadgeToNametag(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (state.nameTag != null && avatar instanceof AbstractClientPlayer player) {
			state.nameTag = NametagBadgeHelper.decorateNameWithBadgeIfModUser(player.getUUID(), state.nameTag);
		}
	}
}
