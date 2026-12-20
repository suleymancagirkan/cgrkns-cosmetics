package dev.suleyman.cgrknshdskins.skin;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.PointerBuffer;
import org.lwjgl.sdl.SDLDialog;
import org.lwjgl.sdl.SDLError;
import org.lwjgl.sdl.SDL_DialogFileCallback;
import org.lwjgl.sdl.SDL_DialogFileFilter;
import org.lwjgl.system.MemoryUtil;

import java.awt.Desktop;
import java.awt.FileDialog;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

public final class SkinFileImporter {
	private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

	private SkinFileImporter() {
	}

	public record ImportResult(boolean success, boolean cancelled, SkinEntry entry, String message) {
		public static ImportResult ok(SkinEntry entry, String message) {
			return new ImportResult(true, false, entry, message);
		}

		public static ImportResult canceledResult() {
			return new ImportResult(false, true, null, "");
		}

		public static ImportResult fail(String message) {
			return new ImportResult(false, false, null, message);
		}
	}

	public static boolean isDialogOpen() {
		return DIALOG_OPEN.get();
	}

	/**
	 * Opens a native OS file dialog via SDL3 (non-blocking, parented to Minecraft's window),
	 * with a multi-tier fallback to AWT FileDialog or opening the skins folder in headless/unsupported OS setups.
	 */
	public static void openNativePngDialog(Consumer<ImportResult> onComplete) {
		if (!DIALOG_OPEN.compareAndSet(false, true)) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		Path skinsDir = ConfigManager.getInstance().getSkinsDir();
		ConfigManager.getInstance().ensureDirectoriesExist();

		try {
			long windowHandle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;
			ByteBuffer filterName = MemoryUtil.memUTF8("PNG Skin Files (*.png)");
			ByteBuffer filterPattern = MemoryUtil.memUTF8("png");
			SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
			filters.get(0).set(filterName, filterPattern);

			final SDL_DialogFileCallback[] callbackRef = new SDL_DialogFileCallback[1];
			callbackRef[0] = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
				try {
					if (filelist == 0L) {
						String sdlErr = SDLError.SDL_GetError();
						CgrknSHdSkins.LOGGER.warn("SDL file dialog unavailable ({}), attempting fallback", sdlErr);
						openFallbackDialog(skinsDir, onComplete);
						return;
					}

					PointerBuffer ptrBuf = MemoryUtil.memPointerBuffer(filelist, 1);
					long firstPathPtr = ptrBuf.get(0);
					if (firstPathPtr == 0L) {
						DIALOG_OPEN.set(false);
						mc.execute(() -> onComplete.accept(ImportResult.canceledResult()));
						return;
					}

					String selectedPathStr = MemoryUtil.memUTF8(firstPathPtr);
					DIALOG_OPEN.set(false);
					mc.execute(() -> {
						ImportResult result = importPngFile(Path.of(selectedPathStr));
						onComplete.accept(result);
					});
				} finally {
					filters.free();
					MemoryUtil.memFree(filterName);
					MemoryUtil.memFree(filterPattern);
					if (callbackRef[0] != null) {
						callbackRef[0].free();
					}
				}
			});

			String defaultLocation = skinsDir.toAbsolutePath().toString() + File.separator;
			SDLDialog.SDL_ShowOpenFileDialog(callbackRef[0], 0L, windowHandle, filters, defaultLocation, false);
		} catch (Throwable t) {
			CgrknSHdSkins.LOGGER.warn("Native SDL file dialog failed, using fallback", t);
			openFallbackDialog(skinsDir, onComplete);
		}
	}

	private static void openFallbackDialog(Path skinsDir, Consumer<ImportResult> onComplete) {
		Minecraft mc = Minecraft.getInstance();
		if (!GraphicsEnvironment.isHeadless()) {
			Thread dialogThread = new Thread(() -> {
				Frame dummyFrame = null;
				try {
					dummyFrame = new Frame();
					FileDialog dialog = new FileDialog(dummyFrame, "Import HD Skin (.png)", FileDialog.LOAD);
					dialog.setDirectory(skinsDir.toAbsolutePath().toString());
					dialog.setFilenameFilter((dir, name) -> name != null && name.toLowerCase(Locale.ROOT).endsWith(".png"));
					dialog.setVisible(true);

					String dir = dialog.getDirectory();
					String file = dialog.getFile();
					DIALOG_OPEN.set(false);
					if (dir == null || file == null) {
						mc.execute(() -> onComplete.accept(ImportResult.canceledResult()));
					} else {
						Path chosen = Path.of(dir, file);
						mc.execute(() -> onComplete.accept(importPngFile(chosen)));
					}
				} catch (Throwable awtErr) {
					DIALOG_OPEN.set(false);
					CgrknSHdSkins.LOGGER.warn("AWT FileDialog fallback unavailable", awtErr);
					tryOpenSkinsFolderFallback(skinsDir, mc, onComplete);
				} finally {
					if (dummyFrame != null) {
						dummyFrame.dispose();
					}
				}
			}, "CgrknsHdSkins-FileDialog");
			dialogThread.setDaemon(true);
			dialogThread.start();
		} else {
			DIALOG_OPEN.set(false);
			tryOpenSkinsFolderFallback(skinsDir, mc, onComplete);
		}
	}

	private static void tryOpenSkinsFolderFallback(Path skinsDir, Minecraft mc, Consumer<ImportResult> onComplete) {
		try {
			if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()) {
				Desktop.getDesktop().open(skinsDir.toFile());
			}
		} catch (Throwable ignored) {
		}
		mc.execute(() -> onComplete.accept(ImportResult.fail(
				"File dialog unsupported here. Drag & drop a .png onto this screen or copy to config/" + CgrknSHdSkins.MOD_ID + "/skins/."
		)));
	}

	public static ImportResult importPngFile(Path sourceFile) {
		if (sourceFile == null || !Files.isRegularFile(sourceFile)) {
			return ImportResult.fail("Selected file was not found.");
		}

		SkinValidator.ValidationResult validation = SkinValidator.validatePngFile(sourceFile);
		if (!validation.valid()) {
			return ImportResult.fail(validation.errorMessage());
		}

		ConfigManager configManager = ConfigManager.getInstance();
		configManager.ensureDirectoriesExist();
		Path skinsDir = configManager.getSkinsDir().toAbsolutePath().normalize();
		Path normalizedSource = sourceFile.toAbsolutePath().normalize();

		try {
			Path targetPath;
			if (normalizedSource.getParent() != null && normalizedSource.getParent().equals(skinsDir)) {
				targetPath = normalizedSource;
			} else {
				String sanitizedName = sanitizeFileName(sourceFile.getFileName().toString());
				targetPath = resolveUniqueTarget(skinsDir, sanitizedName);
				Files.copy(normalizedSource, targetPath, StandardCopyOption.REPLACE_EXISTING);
			}

			String fileName = targetPath.getFileName().toString();
			String displayName = stripPngExtension(fileName);
			long lastMod = Files.getLastModifiedTime(targetPath).toMillis();
			SkinEntry entry = new SkinEntry(fileName, displayName, targetPath, validation.width(), validation.height(), lastMod);
			return ImportResult.ok(entry, "Imported " + displayName + " (" + entry.resolutionBadge() + ")");
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to import skin file {}", sourceFile, e);
			return ImportResult.fail("Failed to copy PNG: " + e.getMessage());
		}
	}

	public static String stripPngExtension(String fileName) {
		if (fileName.toLowerCase(Locale.ROOT).endsWith(".png") && fileName.length() > 4) {
			return fileName.substring(0, fileName.length() - 4);
		}
		return fileName;
	}

	private static String sanitizeFileName(String rawName) {
		String base = stripPngExtension(rawName).trim();
		String cleaned = base.replaceAll("[^a-zA-Z0-9._ -]", "_").trim();
		if (cleaned.isEmpty()) {
			cleaned = "hd_skin";
		}
		if (cleaned.length() > 48) {
			cleaned = cleaned.substring(0, 48).trim();
		}
		return cleaned + ".png";
	}

	private static Path resolveUniqueTarget(Path skinsDir, String desiredFileName) {
		Path candidate = skinsDir.resolve(desiredFileName);
		if (!Files.exists(candidate)) {
			return candidate;
		}
		String stem = stripPngExtension(desiredFileName);
		int counter = 2;
		while (counter < 10_000) {
			Path numbered = skinsDir.resolve(stem + "_" + counter + ".png");
			if (!Files.exists(numbered)) {
				return numbered;
			}
			counter++;
		}
		return skinsDir.resolve(stem + "_" + System.currentTimeMillis() + ".png");
	}
}
