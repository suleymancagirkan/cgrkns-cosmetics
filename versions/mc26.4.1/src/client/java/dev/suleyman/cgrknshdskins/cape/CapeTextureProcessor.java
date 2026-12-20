package dev.suleyman.cgrknshdskins.cape;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.skin.SkinValidator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Validates and uploads official and custom HD cape textures (up to 2048x1024 / 2048x2048)
 * into RenderPearl TextureResources, normalizing OptiFine/legacy/square cape layouts into
 * crisp 2:1 (width = 2 * height, e.g. 64x32 .. 2048x1024) textures with zero VRAM leaks.
 */
public final class CapeTextureProcessor implements AutoCloseable {
	public static final int MAX_CAPE_WIDTH = 2048;
	public static final int MAX_CAPE_HEIGHT = 2048;

	private static final byte[] PNG_SIGNATURE = new byte[]{
			(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
	};

	private final Map<Identifier, TextureResources> allocatedTextures = new HashMap<>();

	public record CapeHeaderResult(boolean valid, int width, int height, String errorMessage) {
		public static CapeHeaderResult ok(int width, int height) {
			return new CapeHeaderResult(true, width, height, "");
		}

		public static CapeHeaderResult fail(String errorMessage) {
			return new CapeHeaderResult(false, 0, 0, errorMessage);
		}
	}

	public static CapeHeaderResult validateCapePngBytes(byte[] bytes) {
		if (bytes == null || bytes.length < 24) {
			return CapeHeaderResult.fail("Cape data is too small to be a valid PNG.");
		}
		if (bytes.length > SkinValidator.MAX_PNG_BYTES) {
			return CapeHeaderResult.fail("Cape PNG is too large (max 16 MB).");
		}
		return parseAndValidatePngHeader(bytes);
	}

	public static CapeHeaderResult validateCapePngFile(Path file) {
		if (file == null || !Files.isRegularFile(file)) {
			return CapeHeaderResult.fail("Selected cape file does not exist.");
		}
		String lower = file.getFileName().toString().toLowerCase(Locale.ROOT);
		if (!lower.endsWith(".png")) {
			return CapeHeaderResult.fail("Only .png cape files are supported.");
		}

		try {
			long size = Files.size(file);
			if (size < 24L) {
				return CapeHeaderResult.fail("Cape file is too small to be a valid PNG.");
			}
			if (size > SkinValidator.MAX_PNG_BYTES) {
				return CapeHeaderResult.fail("Cape PNG is too large (max 16 MB).");
			}

			byte[] header = new byte[24];
			try (InputStream in = Files.newInputStream(file)) {
				int off = 0;
				while (off < header.length) {
					int r = in.read(header, off, header.length - off);
					if (r < 0) {
						return CapeHeaderResult.fail("Unexpected end of PNG header.");
					}
					off += r;
				}
			}

			return parseAndValidatePngHeader(header);
		} catch (IOException e) {
			return CapeHeaderResult.fail("Failed to read cape PNG: " + e.getMessage());
		}
	}

	private static CapeHeaderResult parseAndValidatePngHeader(byte[] header) {
		for (int i = 0; i < PNG_SIGNATURE.length; i++) {
			if (header[i] != PNG_SIGNATURE[i]) {
				return CapeHeaderResult.fail("File is not a valid PNG image.");
			}
		}
		if (header[12] != 'I' || header[13] != 'H' || header[14] != 'D' || header[15] != 'R') {
			return CapeHeaderResult.fail("Malformed PNG header (missing IHDR).");
		}

		ByteBuffer buf = ByteBuffer.wrap(header, 16, 8).order(ByteOrder.BIG_ENDIAN);
		int w = buf.getInt();
		int h = buf.getInt();

		if (w < 22 || h < 17) {
			return CapeHeaderResult.fail("Cape texture is too small (" + w + "x" + h + ", min 22x17 or 64x32).");
		}
		if (w > MAX_CAPE_WIDTH || h > MAX_CAPE_HEIGHT) {
			return CapeHeaderResult.fail("Cape exceeds max HD resolution (" + w + "x" + h + ", max 2048x1024).");
		}

		return CapeHeaderResult.ok(w, h);
	}

	public ClientAsset.Texture uploadCapeTexture(Identifier textureId, Path pngFile) throws IOException {
		CapeHeaderResult check = validateCapePngFile(pngFile);
		if (!check.valid()) {
			throw new IOException(check.errorMessage());
		}

		TextureManager textureManager = Minecraft.getInstance().getTextureManager();
		try (InputStream in = Files.newInputStream(pngFile);
			 NativeImage raw = NativeImage.read(in);
			 NativeImage normalized = normalizeToTwoByOneCanvas(raw)) {

			TextureResources newResources = TextureResources.from2dImage(textureId::toString, normalized);
			textureManager.registerProvider(textureId, new ExternalTextureProvider(newResources));

			TextureResources previous = this.allocatedTextures.put(textureId, newResources);
			if (previous != null) {
				safeClose(textureId, previous);
			}

			return new ClientAsset.ResourceTexture(textureId, textureId);
		}
	}

	/**
	 * Normalizes standard 2:1 capes (64x32 .. 2048x1024), cropped OptiFine/classic capes (22x17, 46x22),
	 * or square-canvas capes (64x64 .. 2048x2048) onto a clean power-of-two 2:1 canvas so Minecraft's
	 * PlayerCapeModel and ElytraModel map UVs without stretching.
	 */
	private static NativeImage normalizeToTwoByOneCanvas(NativeImage src) {
		int srcW = src.getWidth();
		int srcH = src.getHeight();

		int targetW = 64;
		int targetH = 32;

		if (srcW == srcH && SkinValidator.isPowerOfTwo(srcW) && srcW >= 64 && srcW <= MAX_CAPE_WIDTH) {
			// Square canvas (e.g. 64x64, 512x512): extract top 2:1 half
			targetW = srcW;
			targetH = srcW / 2;
		} else {
			while ((targetW < srcW || targetH < srcH) && targetW < MAX_CAPE_WIDTH) {
				targetW *= 2;
				targetH *= 2;
			}
		}

		NativeImage out = new NativeImage(targetW, targetH, true);
		out.fillRect(0, 0, targetW, targetH, 0);
		int copyW = Math.min(srcW, targetW);
		int copyH = Math.min(srcH, targetH);
		for (int x = 0; x < copyW; x++) {
			for (int y = 0; y < copyH; y++) {
				out.setPixel(x, y, src.getPixel(x, y));
			}
		}
		return out;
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
			safeClose(textureId, removed);
		}
	}

	public void releaseAll() {
		Minecraft mc = Minecraft.getInstance();
		TextureManager tm = mc != null ? mc.getTextureManager() : null;
		for (Map.Entry<Identifier, TextureResources> e : this.allocatedTextures.entrySet()) {
			if (tm != null) {
				tm.release(e.getKey());
			}
			safeClose(e.getKey(), e.getValue());
		}
		this.allocatedTextures.clear();
	}

	private static void safeClose(Identifier id, TextureResources res) {
		try {
			res.close();
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to close cape GPU texture {}", id, e);
		}
	}

	@Override
	public void close() {
		releaseAll();
	}
}
