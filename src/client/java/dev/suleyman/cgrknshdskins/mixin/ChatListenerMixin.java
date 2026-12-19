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
	private void cgrknshdskins$captureSenderUuid(
			ChatType.Bound boundChatType,
			PlayerChatMessage chatMessage,
			Component decoratedServerContent,
			GameProfile gameProfile,
			boolean onlyShowSecureChat,
			Instant receptionTimestamp,
			CallbackInfoReturnable<Boolean> cir
	) {
		ChatHeadManager.setPendingSender(gameProfile != null ? gameProfile.id() : null);
	}

	@Inject(method = "showMessageToPlayer", at = @At("RETURN"))
	private void cgrknshdskins$clearSenderUuid(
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
}
