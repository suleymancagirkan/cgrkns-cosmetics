package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.nametag.NametagBadgeHelper;
import net.minecraft.client.gui.components.PlayerTabOverlay;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerTabOverlay.class)
public abstract class PlayerTabOverlayMixin {
	@Inject(method = "getNameForDisplay", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$prependModBadgeInTabList(PlayerInfo playerInfo, CallbackInfoReturnable<Component> cir) {
		if (playerInfo != null && playerInfo.getProfile() != null) {
			cir.setReturnValue(NametagBadgeHelper.decorateNameWithBadgeIfModUser(
					playerInfo.getProfile().id(),
					cir.getReturnValue()
			));
		}
	}
}
