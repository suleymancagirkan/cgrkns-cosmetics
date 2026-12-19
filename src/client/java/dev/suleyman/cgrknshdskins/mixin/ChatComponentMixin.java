package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@ModifyVariable(method = "addMessage", at = @At("HEAD"), argsOnly = true, ordinal = 0)
	private Component cgrknshdskins$prependNativePlayerHeadSprite(Component content) {
		return ChatHeadManager.prependPlayerHeadIfApplicable(content);
	}
}
