package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.authlib.GameProfile;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerInfo.class)
public abstract class PlayerInfoMixin {
	@Shadow
	@Final
	private GameProfile profile;

	@Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overrideTabAndChatSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		if (this.profile == null || this.profile.getId() == null) {
			return;
		}
		PlayerSkin original = cir.getReturnValue();
		PlayerSkin resolved = VersionCosmeticsBridge.getInstance().resolvePlayerSkin(this.profile.getId(), original);
		if (resolved != original) {
			cir.setReturnValue(resolved);
		}
	}
}
