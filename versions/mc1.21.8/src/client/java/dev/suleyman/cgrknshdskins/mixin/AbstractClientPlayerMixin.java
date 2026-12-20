package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayer.class)
public abstract class AbstractClientPlayerMixin {
	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overridePlayerSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
		PlayerSkin original = cir.getReturnValue();
		PlayerSkin resolved = VersionCosmeticsBridge.getInstance().resolvePlayerSkin(self.getUUID(), original);
		if (resolved != original) {
			cir.setReturnValue(resolved);
		}
	}
}
