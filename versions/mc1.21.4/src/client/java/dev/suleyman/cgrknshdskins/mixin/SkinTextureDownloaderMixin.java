package dev.suleyman.cgrknshdskins.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import net.minecraft.client.renderer.texture.SkinTextureDownloader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SkinTextureDownloader.class)
public abstract class SkinTextureDownloaderMixin {
	@Inject(method = "processLegacySkin", at = @At("HEAD"), cancellable = true)
	private static void cgrknshdskins$allowHdSkinsUpTo2048(NativeImage image, String url, CallbackInfoReturnable<NativeImage> cir) {
		if (image == null) {
			return;
		}
		int w = image.getWidth();
		int h = image.getHeight();
		if (w == h && w > 64 && w <= 2048 && PngImageUtils.isPowerOfTwo(w)) {
			int scale = w / 64;
			for (int y = 0; y < 16 * scale; y++) {
				for (int x = 0; x < 32 * scale; x++) {
					image.setPixel(x, y, image.getPixel(x, y) | 0xFF000000);
				}
			}
			for (int y = 16 * scale; y < 32 * scale; y++) {
				for (int x = 0; x < 64 * scale; x++) {
					image.setPixel(x, y, image.getPixel(x, y) | 0xFF000000);
				}
			}
			for (int y = 48 * scale; y < 64 * scale; y++) {
				for (int x = 16 * scale; x < 48 * scale; x++) {
					image.setPixel(x, y, image.getPixel(x, y) | 0xFF000000);
				}
			}
			cir.setReturnValue(image);
		}
	}
}
