package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.client.gui.VanillaDraw121;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.UUID;

@Mixin(GuiGraphics.class)
public abstract class GuiGraphicsChatHeadMixin {
	@Inject(
			method = "drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I",
			at = @At("HEAD")
	)
	private void cgrknshdskins$renderInline2dChatHead(Font font, FormattedCharSequence seq, int x, int y, int color, boolean dropShadow, CallbackInfoReturnable<Integer> cir) {
		UUID headUuid = VersionCosmeticsBridge.extractChatHeadUuid(seq);
		if (headUuid == null) {
			return;
		}
		PlayerSkin skin = VersionCosmeticsBridge.getInstance().findOnlineOrLocalSkinByUuid(headUuid);
		if (skin != null && skin.texture() != null) {
			int alpha = (color >>> 24) & 0xFF;
			if (alpha == 0) {
				alpha = 255;
			}
			int tint = (alpha << 24) | 0x00FFFFFF;
			GuiGraphics self = (GuiGraphics) (Object) this;
			VanillaDraw121.drawInlineChatHead(self, skin.texture(), x, y, 8, tint);
		}
	}
}
