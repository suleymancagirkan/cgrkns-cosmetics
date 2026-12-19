package dev.suleyman.cgrknshdskins.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets = {
		"net.minecraft.client.gui.components.ChatComponent$DrawingFocusedGraphicsAccess",
		"net.minecraft.client.gui.components.ChatComponent$DrawingBackgroundGraphicsAccess"
})
public abstract class ChatDrawingGraphicsAccessMixin {
	@Shadow
	@Final
	private GuiGraphicsExtractor graphics;

	@WrapOperation(
			method = "handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/client/gui/ActiveTextCollector$Parameters;Lnet/minecraft/util/FormattedCharSequence;)V"
			)
	)
	private void cgrknshdskins$indentChatMessageText(
			ActiveTextCollector collector,
			TextAlignment alignment,
			int x,
			int y,
			ActiveTextCollector.Parameters parameters,
			FormattedCharSequence text,
			Operation<Void> original
	) {
		original.call(collector, alignment, x + ChatHeadManager.getCurrentLineIndent(), y, parameters, text);
	}

	@Inject(method = "handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z", at = @At("RETURN"))
	private void cgrknshdskins$drawChatPlayerHead(int y, float opacity, FormattedCharSequence text, CallbackInfoReturnable<Boolean> cir) {
		ChatHeadManager.renderHeadIfFirstLine(this.graphics, y, opacity);
	}
}
