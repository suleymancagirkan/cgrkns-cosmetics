package dev.suleyman.cgrknshdskins.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.suleyman.cgrknshdskins.client.chat.ChatHeadManager;
import net.minecraft.client.gui.ActiveTextCollector;
import net.minecraft.client.gui.TextAlignment;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "net.minecraft.client.gui.components.ChatComponent$ClickableTextOnlyGraphicsAccess")
public abstract class ChatClickableGraphicsAccessMixin {
	@WrapOperation(
			method = "handleMessage(IFLnet/minecraft/util/FormattedCharSequence;)Z",
			at = @At(
					value = "INVOKE",
					target = "Lnet/minecraft/client/gui/ActiveTextCollector;accept(Lnet/minecraft/client/gui/TextAlignment;IILnet/minecraft/util/FormattedCharSequence;)V"
			)
	)
	private void cgrknshdskins$indentClickableChatHitbox(
			ActiveTextCollector collector,
			TextAlignment alignment,
			int x,
			int y,
			FormattedCharSequence text,
			Operation<Void> original
	) {
		original.call(collector, alignment, x + ChatHeadManager.getCurrentLineIndent(), y, text);
	}
}
