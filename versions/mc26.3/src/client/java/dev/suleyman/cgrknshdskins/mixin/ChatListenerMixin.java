package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.authlib.GameProfile;
import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.multiplayer.chat.ChatListener;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.PlayerChatMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.time.Instant;

@Mixin(ChatListener.class)
public abstract class ChatListenerMixin {
	@Inject(method = "showMessageToPlayer", at = @At("HEAD"))
	private void cgrknshdskins$captureSignedSender(
			ChatType.Bound boundChatType,
			PlayerChatMessage chatMessage,
			Component decoratedServerContent,
			GameProfile gameProfile,
			boolean onlyShowSecureChat,
			Instant receptionTimestamp,
			CallbackInfoReturnable<Boolean> cir
	) {
		if (gameProfile != null) {
			ChatHeadManager.setPendingSenderProfile(gameProfile);
		} else {
			ChatHeadManager.setPendingSenderFromBoundChat(boundChatType);
		}
	}

	@Inject(method = "showMessageToPlayer", at = @At("RETURN"))
	private void cgrknshdskins$clearSignedSender(
			ChatType.Bound boundChatType,
			PlayerChatMessage chatMessage,
			Component decoratedServerContent,
			GameProfile gameProfile,
			boolean onlyShowSecureChat,
			Instant receptionTimestamp,
			CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeadManager.clearPendingSender();
	}

	@Inject(method = "lambda$handleDisguisedChatMessage$0", at = @At("HEAD"), require = 0)
	private void cgrknshdskins$captureDisguisedSender(
			ChatType.Bound boundChatType,
			Component message,
			Instant timestamp,
			CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeadManager.setPendingSenderFromBoundChat(boundChatType);
	}

	@Inject(method = "lambda$handleDisguisedChatMessage$0", at = @At("RETURN"), require = 0)
	private void cgrknshdskins$clearDisguisedSender(
			ChatType.Bound boundChatType,
			Component message,
			Instant timestamp,
			CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeadManager.clearPendingSender();
	}
}
