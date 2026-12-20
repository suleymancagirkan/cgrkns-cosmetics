package dev.suleyman.cgrknshdskins.skin;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import net.minecraft.util.ARGB;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public final class SkinValidator {
	// Hard compressed file size ceiling (16 MB) to block oversized files before decoding.
	public static final long MAX_PNG_BYTES = 16L * 1024L * 1024L;

	private static final byte[] PNG_SIGNATURE = new byte[]{
			(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
	};

	private SkinValidator() {
	}

	public record ValidationResult(boolean valid, int width, int height, String errorMessage) {
		public static ValidationResult ok(int width, int height) {
			return new ValidationResult(true, width, height, "");
		}

		public static ValidationResult fail(String message) {
			return new ValidationResult(false, 0, 0, message);
		}
	}

	public static boolean isPowerOfTwo(int value) {
		return value > 0 && (value & (value - 1)) == 0;
	}

	public static boolean isValidHdSkinDimensions(int width, int height) {
		return width == height
				&& width >= CgrknSHdSkins.MIN_SKIN_SIZE
				&& width <= CgrknSHdSkins.MAX_SKIN_SIZE
				&& isPowerOfTwo(width);
	}

	public static String describeDimensionError(int width, int height) {
		if (width <= 0 || height <= 0) {
			return "Invalid PNG dimensions (" + width + "x" + height + ").";
		}
		if (width > CgrknSHdSkins.MAX_SKIN_SIZE || height > CgrknSHdSkins.MAX_SKIN_SIZE) {
			return "Skin exceeds max resolution (" + width + "x" + height + " > 2048x2048).";
		}
		if (width != height) {
			return "Skin must be square (" + width + "x" + height + "). Supported: 64..2048.";
		}
		if (width < CgrknSHdSkins.MIN_SKIN_SIZE || !isPowerOfTwo(width)) {
			return "Unsupported resolution " + width + "x" + height + " (use 64, 128, 256, 512, 1024, or 2048).";
		}
		return "";
	}

	/**
	 * Reads only the 24-byte PNG + IHDR header first so oversized images (e.g. 16384x16384)
	 * are rejected immediately without allocating large native memory buffers.
	 */
	public static ValidationResult validatePngFile(Path file) {
		if (file == null || !Files.isRegularFile(file)) {
			return ValidationResult.fail("Selected skin file does not exist.");
		}

		String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
		if (!name.endsWith(".png")) {
			return ValidationResult.fail("Only .png skin files are supported.");
		}

		try {
			long fileSize = Files.size(file);
			if (fileSize < 24L) {
				return ValidationResult.fail("File is too small to be a valid PNG.");
			}
			if (fileSize > MAX_PNG_BYTES) {
				return ValidationResult.fail("PNG file is too large (max 16 MB).");
			}

			byte[] header = new byte[24];
			try (InputStream in = Files.newInputStream(file)) {
				int offset = 0;
				while (offset < header.length) {
					int read = in.read(header, offset, header.length - offset);
					if (read < 0) {
						return ValidationResult.fail("Unexpected end of PNG header.");
					}
					offset += read;
				}
			}

			for (int i = 0; i < PNG_SIGNATURE.length; i++) {
				if (header[i] != PNG_SIGNATURE[i]) {
					return ValidationResult.fail("File is not a valid PNG image.");
				}
			}

			// Verify IHDR chunk tag at bytes 12..15
			if (header[12] != 'I' || header[13] != 'H' || header[14] != 'D' || header[15] != 'R') {
				return ValidationResult.fail("Malformed PNG header (missing IHDR).");
			}

			ByteBuffer buf = ByteBuffer.wrap(header, 16, 8).order(ByteOrder.BIG_ENDIAN);
			int width = buf.getInt();
			int height = buf.getInt();

			if (!isValidHdSkinDimensions(width, height)) {
				return ValidationResult.fail(describeDimensionError(width, height));
			}

			return ValidationResult.ok(width, height);
		} catch (IOException e) {
			return ValidationResult.fail("Failed to read PNG file: " + e.getMessage());
		}
	}

	/**
	 * Applies Minecraft's inner-layer opacity rules scaled proportionally to the HD resolution
	 * while preserving crisp pixel fidelity and outer-layer alpha transparency.
	 */
	public static NativeImage processHdSkinImage(NativeImage image) {
		int width = image.getWidth();
		int height = image.getHeight();
		if (!isValidHdSkinDimensions(width, height)) {
			image.close();
			throw new IllegalStateException(describeDimensionError(width, height));
		}

		int scale = width / 64;
		setOpaqueRect(image, 0, 0, 32 * scale, 16 * scale);
		setOpaqueRect(image, 0, 16 * scale, 64 * scale, 32 * scale);
		setOpaqueRect(image, 16 * scale, 48 * scale, 48 * scale, 64 * scale);
		return image;
	}

	private static void setOpaqueRect(NativeImage image, int minX, int minY, int maxX, int maxY) {
		for (int x = minX; x < maxX; x++) {
			for (int y = minY; y < maxY; y++) {
				image.setPixel(x, y, ARGB.opaque(image.getPixel(x, y)));
			}
		}
	}
}
