package dev.suleyman.cgrknshdskins.skin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * Handles crisp GPU texture uploads via Minecraft 26.4.1 RenderPearl TextureResources
 * and strictly disposes replaced or unused GPU textures to prevent VRAM leaks.
 */
public final class HdSkinTextureLoader implements AutoCloseable {
	private final Map<Identifier, TextureResources> allocatedTextures = new HashMap<>();

	public ClientAsset.Texture uploadSkinTexture(Identifier textureId, Path pngFile) throws IOException {
		SkinValidator.ValidationResult headerCheck = SkinValidator.validatePngFile(pngFile);
		if (!headerCheck.valid()) {
			throw new IOException(headerCheck.errorMessage());
		}

		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		try (InputStream in = Files.newInputStream(pngFile);
			 NativeImage rawImage = NativeImage.read(in)) {
			if (!SkinValidator.isValidHdSkinDimensions(rawImage.getWidth(), rawImage.getHeight())) {
				throw new IOException(SkinValidator.describeDimensionError(rawImage.getWidth(), rawImage.getHeight()));
			}

			SkinValidator.processHdSkinImage(rawImage);

			// TextureResources.from2dImage defaults to FilterMode.NEAREST so HD pixel details stay razor-sharp.
			TextureResources newResources = TextureResources.from2dImage(textureId::toString, rawImage);
			textureManager.registerProvider(textureId, new ExternalTextureProvider(newResources));

			TextureResources previous = this.allocatedTextures.put(textureId, newResources);
			if (previous != null) {
				safeCloseResources(textureId, previous);
			}

			return new ClientAsset.ResourceTexture(textureId, textureId);
		}
	}

	public void releaseTexture(Identifier textureId) {
		if (textureId == null) {
			return;
		}
		TextureResources removed = this.allocatedTextures.remove(textureId);
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getTextureManager() != null) {
			mc.getTextureManager().release(textureId);
		}
		if (removed != null) {
			safeCloseResources(textureId, removed);
		}
	}

	public void releaseAll() {
		Minecraft mc = Minecraft.getInstance();
		TextureManager textureManager = mc != null ? mc.getTextureManager() : null;
		for (Map.Entry<Identifier, TextureResources> entry : this.allocatedTextures.entrySet()) {
			if (textureManager != null) {
				textureManager.release(entry.getKey());
			}
			safeCloseResources(entry.getKey(), entry.getValue());
		}
		this.allocatedTextures.clear();
	}

	private static void safeCloseResources(Identifier id, TextureResources resources) {
		try {
			resources.close();
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to close GPU texture resources for {}", id, e);
		}
	}

	@Override
	public void close() {
		releaseAll();
	}
}
