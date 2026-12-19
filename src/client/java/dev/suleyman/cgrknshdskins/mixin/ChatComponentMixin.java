package dev.suleyman.cgrknshdskins.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.multiplayer.chat.GuiMessageSource;
import net.minecraft.client.multiplayer.chat.GuiMessageTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MessageSignature;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(ChatComponent.class)
public abstract class ChatComponentMixin {
	@WrapOperation(
			method = "addMessage",
			at = @At(
					value = "NEW",
					target = "(ILnet/minecraft/network/chat/Component;Lnet/minecraft/network/chat/MessageSignature;Lnet/minecraft/client/multiplayer/chat/GuiMessageSource;Lnet/minecraft/client/multiplayer/chat/GuiMessageTag;)Lnet/minecraft/client/multiplayer/chat/GuiMessage;"
			)
	)
	private GuiMessage cgrknshdskins$attachSenderToGuiMessage(
			int addedTime,
			Component content,
			MessageSignature signature,
			GuiMessageSource source,
			GuiMessageTag tag,
			Operation<GuiMessage> original
	) {
		GuiMessage message = original.call(addedTime, content, signature, source, tag);
		ChatHeadManager.onGuiMessageCreated(message);
		return message;
	}

	@Inject(method = "addMessageToDisplayQueue", at = @At("HEAD"))
	private void cgrknshdskins$beginSplitMessage(GuiMessage message, CallbackInfo ci) {
		ChatHeadManager.beginSplittingMessage(message);
	}

	@Inject(method = "addMessageToDisplayQueue", at = @At("RETURN"))
	private void cgrknshdskins$endSplitMessage(GuiMessage message, CallbackInfo ci) {
		ChatHeadManager.endSplittingMessage();
	}

	@WrapOperation(
			method = "addMessageToDisplayQueue",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/multiplayer/chat/GuiMessage;splitLines(Lnet/minecraft/client/gui/Font;I)Ljava/util/List;"
			)
	)
	private List<FormattedCharSequence> cgrknshdskins$adjustSplitWidthForChatHead(
			GuiMessage message,
			Font font,
			int maxWidth,
			Operation<List<FormattedCharSequence>> original
	) {
		int adjustedWidth = ChatHeadManager.hasHead(message)
				? Math.max(40, maxWidth - ChatHeadManager.HEAD_INDENT)
				: maxWidth;
		return original.call(message, font, adjustedWidth);
	}

	@WrapOperation(
			method = "addMessageToDisplayQueue",
			at = @At(
					value = "NEW",
					target = "(Lnet/minecraft/client/multiplayer/chat/GuiMessage;Lnet/minecraft/util/FormattedCharSequence;Z)Lnet/minecraft/client/multiplayer/chat/GuiMessage$Line;"
			)
	)
	private GuiMessage.Line cgrknshdskins$recordFirstLineOfMessage(
			GuiMessage parent,
			FormattedCharSequence content,
			boolean endOfEntry,
			Operation<GuiMessage.Line> original
	) {
		GuiMessage.Line line = original.call(parent, content, endOfEntry);
		ChatHeadManager.onLineCreated(line);
		return line;
	}
}
