package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$1")
public abstract class ChatLineConsumerMixin {
	@Inject(method = "accept(Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;IF)V", at = @At("HEAD"))
	private void cgrknshdskins$beforeAcceptLine(GuiMessage.Line line, int index, float fade, CallbackInfo ci) {
		ChatHeadManager.setCurrentRenderingLine(line);
	}

	@Inject(method = "accept(Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;IF)V", at = @At("RETURN"))
	private void cgrknshdskins$afterAcceptLine(GuiMessage.Line line, int index, float fade, CallbackInfo ci) {
		ChatHeadManager.setCurrentRenderingLine(null);
	}
}
