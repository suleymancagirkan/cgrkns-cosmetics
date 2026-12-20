package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.authlib.GameProfile;
import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.time.Instant;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
	@Inject(method = "showMessageToPlayer", at = @At("HEAD"))
	private void cgrknshdskins$captureSignedSender(
			ChatType.Bound bound,
			PlayerChatMessage msg,
			Component decorated,
			GameProfile profile,
			boolean onlySecure,
			Instant ts,
			CallbackInfoReturnable<Boolean> cir
	) {
		if (profile != null) {
			VersionCosmeticsBridge.setPendingChatSender(profile);
		} else {
			VersionCosmeticsBridge.setPendingChatSenderFromBound(bound);
		}
	}

	@Inject(method = "showMessageToPlayer", at = @At("RETURN"))
	private void cgrknshdskins$clearSignedSender(
			ChatType.Bound bound,
			PlayerChatMessage msg,
			Component decorated,
			GameProfile profile,
			boolean onlySecure,
			Instant ts,
			CallbackInfoReturnable<Boolean> cir
	) {
		VersionCosmeticsBridge.clearPendingChatSender();
	}

	@Inject(method = "handleDisguisedChatMessage", at = @At("HEAD"), require = 0)
	private void cgrknshdskins$captureDisguised(Component msg, ChatType.Bound bound, CallbackInfo ci) {
		VersionCosmeticsBridge.setPendingChatSenderFromBound(bound);
	}

	@Inject(method = "handleDisguisedChatMessage", at = @At("RETURN"), require = 0)
	private void cgrknshdskins$clearDisguised(Component msg, ChatType.Bound bound, CallbackInfo ci) {
		VersionCosmeticsBridge.clearPendingChatSender();
	}
}
