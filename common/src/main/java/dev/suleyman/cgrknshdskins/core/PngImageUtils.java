package dev.suleyman.cgrknshdskins.core;

import dev.suleyman.cgrknshdskins.CosmeticsCore;

import javax.imageio.ImageIO;
import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Pure Java 21 PNG header validator, HD cape 2:1 normalizer, SHA-256 helper,
 * and cross-version native file picker shared across Minecraft 1.21 through 26.4.1.
 */
public final class PngImageUtils {
	public static final long MAX_PNG_BYTES = 16L * 1024L * 1024L;

	private static final byte[] PNG_SIGNATURE = new byte[]{
			(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
	};

	public record HeaderResult(boolean valid, int width, int height, String errorMessage) {
		public static HeaderResult ok(int width, int height) {
			return new HeaderResult(true, width, height, "");
		}

		public static HeaderResult fail(String message) {
			return new HeaderResult(false, 0, 0, message);
		}
	}

	private PngImageUtils() {
	}

	public static boolean isPowerOfTwo(int v) {
		return v > 0 && (v & (v - 1)) == 0;
	}

	public static HeaderResult validateSkinPngFile(Path file) {
		HeaderResult raw = readPngHeaderFile(file);
		if (!raw.valid()) {
			return raw;
		}
		int w = raw.width();
		int h = raw.height();
		if (w != h || w < CosmeticsCore.MIN_SKIN_SIZE || w > CosmeticsCore.MAX_SKIN_SIZE || !isPowerOfTwo(w)) {
			return HeaderResult.fail("Unsupported skin resolution " + w + "x" + h + " (expected square 64..2048 power-of-two).");
		}
		return raw;
	}

	public static HeaderResult validateSkinPngBytes(byte[] bytes) {
		HeaderResult raw = readPngHeaderBytes(bytes);
		if (!raw.valid()) {
			return raw;
		}
		int w = raw.width();
		int h = raw.height();
		if (w != h || w < CosmeticsCore.MIN_SKIN_SIZE || w > CosmeticsCore.MAX_SKIN_SIZE || !isPowerOfTwo(w)) {
			return HeaderResult.fail("Unsupported skin resolution " + w + "x" + h + ".");
		}
		return raw;
	}

	public static HeaderResult validateCapeOrWingPngFile(Path file) {
		HeaderResult raw = readPngHeaderFile(file);
		if (!raw.valid()) {
			return raw;
		}
		if (raw.width() < 22 || raw.height() < 17 || raw.width() > 2048 || raw.height() > 2048) {
			return HeaderResult.fail("Unsupported PNG dimensions " + raw.width() + "x" + raw.height() + " (expected 22x17..2048x2048).");
		}
		return raw;
	}

	public static HeaderResult validateCapeOrWingPngBytes(byte[] bytes) {
		HeaderResult raw = readPngHeaderBytes(bytes);
		if (!raw.valid()) {
			return raw;
		}
		if (raw.width() < 22 || raw.height() < 17 || raw.width() > 2048 || raw.height() > 2048) {
			return HeaderResult.fail("Unsupported PNG dimensions " + raw.width() + "x" + raw.height() + ".");
		}
		return raw;
	}

	public static HeaderResult readPngHeaderFile(Path file) {
		if (file == null || !Files.isRegularFile(file)) {
			return HeaderResult.fail("Selected PNG file does not exist.");
		}
		if (!file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".png")) {
			return HeaderResult.fail("Only .png files are supported.");
		}
		try {
			long size = Files.size(file);
			if (size < 24L) {
				return HeaderResult.fail("File is too small to be a valid PNG.");
			}
			if (size > MAX_PNG_BYTES) {
				return HeaderResult.fail("PNG file is too large (max 16 MB).");
			}
			byte[] header = new byte[24];
			try (InputStream in = Files.newInputStream(file)) {
				int off = 0;
				while (off < 24) {
					int r = in.read(header, off, 24 - off);
					if (r < 0) {
						return HeaderResult.fail("Unexpected end of PNG header.");
					}
					off += r;
				}
			}
			return parse24ByteHeader(header);
		} catch (IOException e) {
			return HeaderResult.fail("Failed to read PNG: " + e.getMessage());
		}
	}

	public static HeaderResult readPngHeaderBytes(byte[] bytes) {
		if (bytes == null || bytes.length < 24) {
			return HeaderResult.fail("PNG data is too small.");
		}
		if (bytes.length > MAX_PNG_BYTES) {
			return HeaderResult.fail("PNG exceeds 16 MB limit.");
		}
		return parse24ByteHeader(bytes);
	}

	private static HeaderResult parse24ByteHeader(byte[] header) {
		for (int i = 0; i < PNG_SIGNATURE.length; i++) {
			if (header[i] != PNG_SIGNATURE[i]) {
				return HeaderResult.fail("Invalid PNG signature.");
			}
		}
		if (header[12] != 'I' || header[13] != 'H' || header[14] != 'D' || header[15] != 'R') {
			return HeaderResult.fail("Missing PNG IHDR chunk.");
		}
		ByteBuffer buf = ByteBuffer.wrap(header, 16, 8).order(ByteOrder.BIG_ENDIAN);
		int width = buf.getInt();
		int height = buf.getInt();
		if (width <= 0 || height <= 0) {
			return HeaderResult.fail("Invalid PNG dimensions.");
		}
		return HeaderResult.ok(width, height);
	}

	/**
	 * Normalizes any official, OptiFine (22x17 / 46x22 / 92x44), square, or HD 2:1 cape PNG
	 * into crisp 2:1 power-of-two ARGB PNG bytes ready for NativeImage.read across all MC versions.
	 */
	public static byte[] normalizeCapeTo2x1PngBytes(Path file) throws IOException {
		return normalizeCapeTo2x1PngBytes(Files.readAllBytes(file));
	}

	public static byte[] normalizeCapeTo2x1PngBytes(byte[] rawPng) throws IOException {
		BufferedImage src = ImageIO.read(new ByteArrayInputStream(rawPng));
		if (src == null) {
			throw new IOException("Could not decode cape PNG.");
		}
		int srcW = src.getWidth();
		int srcH = src.getHeight();

		int targetW = 64;
		int targetH = 32;
		while (targetW < srcW || targetH < srcH) {
			targetW *= 2;
			targetH *= 2;
			if (targetW >= 2048) {
				targetW = 2048;
				targetH = 1024;
				break;
			}
		}
		if (srcW == targetW && srcH == targetH) {
			return rawPng;
		}

		BufferedImage dst = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_ARGB);
		int copyW = Math.min(srcW, targetW);
		int copyH = Math.min(srcH, targetH);
		for (int y = 0; y < copyH; y++) {
			for (int x = 0; x < copyW; x++) {
				dst.setRGB(x, y, src.getRGB(x, y));
			}
		}
		ByteArrayOutputStream out = new ByteArrayOutputStream(rawPng.length + 1024);
		ImageIO.write(dst, "PNG", out);
		return out.toByteArray();
	}

	/**
	 * Opens a native OS file picker for .png files without coupling to SDL3 (used on 1.21 .. 26.3).
	 * Tries LWJGL TinyFileDialogs via reflection first, falling back to AWT FileDialog.
	 */
	public static Path choosePngFileNative(Path defaultDir, String dialogTitle) {
		String defPath = defaultDir != null ? (defaultDir.toAbsolutePath().toString() + java.io.File.separator) : "";
		try {
			Class<?> tinyFd = Class.forName("org.lwjgl.util.tinyfd.TinyFileDialogs");
			Class<?> memStackCls = Class.forName("org.lwjgl.system.MemoryStack");
			Class<?> ptrBufCls = Class.forName("org.lwjgl.PointerBuffer");
			try (AutoCloseable stack = (AutoCloseable) memStackCls.getMethod("stackPush").invoke(null)) {
				Object filters = memStackCls.getMethod("mallocPointer", int.class).invoke(stack, 1);
				Object extBuf = memStackCls.getMethod("UTF8", CharSequence.class).invoke(stack, "*.png");
				ptrBufCls.getMethod("put", java.nio.ByteBuffer.class).invoke(filters, extBuf);
				ptrBufCls.getMethod("flip").invoke(filters);

				Method openFn = tinyFd.getMethod(
						"tinyfd_openFileDialog",
						CharSequence.class,
						CharSequence.class,
						ptrBufCls,
						CharSequence.class,
						boolean.class
				);
				String selected = (String) openFn.invoke(null, dialogTitle, defPath, filters, "PNG Images (*.png)", false);
				if (selected == null || selected.isBlank()) {
					return null;
				}
				return Path.of(selected.trim());
			}
		} catch (Throwable ignored) {
			// Fall through to AWT FileDialog
		}

		if (!GraphicsEnvironment.isHeadless()) {
			FileDialog fd = new FileDialog((Frame) null, dialogTitle, FileDialog.LOAD);
			if (defaultDir != null) {
				fd.setDirectory(defaultDir.toAbsolutePath().toString());
			}
			fd.setFilenameFilter((dir, name) -> name != null && name.toLowerCase(Locale.ROOT).endsWith(".png"));
			fd.setVisible(true);
			String file = fd.getFile();
			String dir = fd.getDirectory();
			fd.dispose();
			if (file != null && dir != null) {
				return Path.of(dir, file);
			}
		}
		return null;
	}

	public static void openFolderInExplorer(Path dir) {
		if (dir == null) {
			return;
		}
		try {
			Files.createDirectories(dir);
			if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
				Desktop.getDesktop().open(dir.toFile());
				return;
			}
		} catch (Throwable ignored) {
		}
		try {
			String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
			if (os.contains("win")) {
				new ProcessBuilder("explorer.exe", dir.toAbsolutePath().toString()).start();
			} else if (os.contains("mac")) {
				new ProcessBuilder("open", dir.toAbsolutePath().toString()).start();
			} else {
				new ProcessBuilder("xdg-open", dir.toAbsolutePath().toString()).start();
			}
		} catch (Throwable e) {
			CosmeticsCore.LOGGER.warn("Could not open directory {}", dir, e);
		}
	}

	public static String sha256Hex(byte[] bytes) {
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest(bytes);
			StringBuilder sb = new StringBuilder(digest.length * 2);
			for (byte b : digest) {
				sb.append(String.format("%02x", b));
			}
			return sb.toString();
		} catch (Exception e) {
			return "";
		}
	}

	public static String sanitizeFileName(String rawName, String fallbackStem) {
		String fallback = (fallbackStem == null || fallbackStem.isBlank() ? "cosmetic" : fallbackStem) + ".png";
		String cleaned = rawName == null ? fallback : rawName.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
		if (cleaned.isEmpty() || cleaned.equals(".png")) {
			cleaned = fallback;
		}
		if (!cleaned.toLowerCase(Locale.ROOT).endsWith(".png")) {
			cleaned += ".png";
		}
		return cleaned;
	}

	public static String stripExtension(String fileName) {
		if (fileName == null) {
			return "";
		}
		int dot = fileName.lastIndexOf('.');
		return dot > 0 ? fileName.substring(0, dot) : fileName;
	}

	public static Path resolveUniqueTarget(Path dir, String baseName) {
		Path candidate = dir.resolve(baseName);
		if (!Files.exists(candidate)) {
			return candidate;
		}
		String stem = stripExtension(baseName);
		int index = 2;
		while (index < 1000) {
			Path next = dir.resolve(stem + "_" + index + ".png");
			if (!Files.exists(next)) {
				return next;
			}
			index++;
		}
		return dir.resolve(stem + "_" + System.currentTimeMillis() + ".png");
	}
}
