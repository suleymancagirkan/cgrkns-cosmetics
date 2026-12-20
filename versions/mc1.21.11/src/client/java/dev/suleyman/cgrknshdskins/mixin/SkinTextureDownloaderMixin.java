package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.skin.SkinValidator;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderMixin {
	/**
	 * Lifts Minecraft's hardcoded 64x64 check for square power-of-two HD skins up to 2048x2048,
	 * while letting standard 64x64 / legacy 64x32 skins proceed through vanilla processing untouched.
	 */
	@Inject(method = "processLegacySkin", at = @At("HEAD"), cancellable = true)
	private static void cgrknshdskins$allowSquareHdSkins(NativeImage image, String url, CallbackInfoReturnable<NativeImage> cir) {
		int width = image.getWidth();
		int height = image.getHeight();

		// Standard vanilla 64x64 or legacy 64x32 skin: keep vanilla code path untouched.
		if (width == 64 && (height == 32 || height == 64)) {
			return;
		}

		// Square power-of-two HD skin (128, 256, 512, 1024, 2048): process scaled opacity regions without downscaling.
		if (SkinValidator.isValidHdSkinDimensions(width, height)) {
			cir.setReturnValue(SkinValidator.processHdSkinImage(image));
			return;
		}

		// Reject non-power-of-two, non-square, or >2048x2048 textures immediately to prevent OOM.
		image.close();
		throw new IllegalStateException(
				"Invalid HD skin texture dimensions " + width + "x" + height + " from " + url + " (supported: square power-of-two up to 2048x2048)"
		);
	}
}
