package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import net.minecraft.client.GuiMessageTag;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@ModifyVariable(
			method = "addMessage(Lnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/GuiMessageTag;)V",
			at = @At("HEAD"),
			argsOnly = true
	)
	private Component cgrknshdskins$prependChatHeadMarker(Component chatComponent, Component original, MessageSignature sig, GuiMessageTag tag) {
		return VersionCosmeticsBridge.prependChatHeadMarkerIfPlayer(chatComponent);
	}
}
