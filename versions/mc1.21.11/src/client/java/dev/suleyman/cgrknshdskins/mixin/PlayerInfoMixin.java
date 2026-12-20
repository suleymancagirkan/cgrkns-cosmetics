package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.authlib.GameProfile;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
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
	private void cgrknshdskins$overrideLocalOrSyncedTabSkin(CallbackInfoReturnable<PlayerSkin> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || this.profile == null || this.profile.id() == null) {
			return;
		}
		if (mc.isLocalPlayer(this.profile.id())) {
			cir.setReturnValue(HdSkinManager.getInstance().resolveLocalPlayerSkin(cir.getReturnValue()));
		} else {
			cir.setReturnValue(CloudflareSyncManager.getInstance().resolveRemotePlayerSkin(this.profile.id(), cir.getReturnValue()));
		}
	}
}
