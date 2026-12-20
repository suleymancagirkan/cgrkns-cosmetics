package dev.suleyman.cgrknshdskins.skin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

public final class HdSkinTextureLoader implements AutoCloseable {
	private final Set<Identifier> allocatedTextures = new HashSet<>();

	public ClientAsset.Texture uploadSkinTexture(Identifier textureId, Path pngFile) throws IOException {
		SkinValidator.ValidationResult headerCheck = SkinValidator.validatePngFile(pngFile);
		if (!headerCheck.valid()) {
			throw new IOException(headerCheck.errorMessage());
		}

		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		NativeImage rawImage = null;
		try (InputStream in = Files.newInputStream(pngFile)) {
			rawImage = NativeImage.read(in);
			if (!SkinValidator.isValidHdSkinDimensions(rawImage.getWidth(), rawImage.getHeight())) {
				rawImage.close();
				rawImage = null;
				throw new IOException(SkinValidator.describeDimensionError(headerCheck.width(), headerCheck.height()));
			}
			SkinValidator.processHdSkinImage(rawImage);
			DynamicTexture dyn = new DynamicTexture(textureId::toString, rawImage);
			rawImage = null; // Owned by DynamicTexture
			textureManager.register(textureId, dyn);
			this.allocatedTextures.add(textureId);
			return new ClientAsset.ResourceTexture(textureId, textureId);
		} catch (Exception e) {
			if (rawImage != null) {
				rawImage.close();
			}
			if (e instanceof IOException io) {
				throw io;
			}
			throw new IOException("Failed to upload HD skin texture", e);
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
			} catch (Exception e) {
				CgrknSHdSkins.LOGGER.debug("Failed to release texture {}", textureId, e);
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
