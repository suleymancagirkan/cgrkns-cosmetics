package dev.suleyman.cgrknshdskins.cape;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public final class CapeTextureProcessor implements AutoCloseable {
	private final Set<Identifier> allocatedTextures = new HashSet<>();

	public record CapeHeaderResult(boolean valid, int width, int height, String errorMessage) {
	}

	public static CapeHeaderResult validateCapePngBytes(byte[] bytes) {
		PngImageUtils.HeaderResult r = PngImageUtils.validateCapeOrWingPngBytes(bytes);
		return new CapeHeaderResult(r.valid(), r.width(), r.height(), r.errorMessage());
	}

	public static CapeHeaderResult validateCapePngFile(Path file) {
		PngImageUtils.HeaderResult r = PngImageUtils.validateCapeOrWingPngFile(file);
		return new CapeHeaderResult(r.valid(), r.width(), r.height(), r.errorMessage());
	}

	public ClientAsset.Texture uploadCapeTexture(Identifier textureId, Path pngFile) throws IOException {
		byte[] normalizedBytes = PngImageUtils.normalizeCapeTo2x1PngBytes(pngFile);
		NativeImage image = null;
		try {
			image = NativeImage.read(normalizedBytes);
			DynamicTexture dyn = new DynamicTexture(textureId::toString, image);
			image = null;
			Minecraft.getInstance().getTextureManager().register(textureId, dyn);
			this.allocatedTextures.add(textureId);
			return new ClientAsset.ResourceTexture(textureId, textureId);
		} catch (Exception e) {
			if (image != null) {
				image.close();
			}
			if (e instanceof IOException io) {
				throw io;
			}
			throw new IOException("Failed to upload cape texture", e);
		}
	}

	public void releaseTexture(Identifier textureId) {
		if (textureId == null) {
			return;
		}
		this.allocatedTextures.remove(textureId);
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getTextureManager() != null) {
			try {
				mc.getTextureManager().release(textureId);
			} catch (Exception ignored) {
			}
		}
	}

	public void releaseAll() {
		Minecraft mc = Minecraft.getInstance();
		TextureManager tm = mc != null ? mc.getTextureManager() : null;
		if (tm != null) {
			for (Identifier id : this.allocatedTextures) {
				try {
					tm.release(id);
				} catch (Exception ignored) {
				}
			}
		}
		this.allocatedTextures.clear();
	}

	@Override
	public void close() {
		releaseAll();
	}
}
