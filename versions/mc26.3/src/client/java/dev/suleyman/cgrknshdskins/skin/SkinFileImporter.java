package dev.suleyman.cgrknshdskins.skin;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.concurrent.CompletableFuture;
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

	public static String stripPngExtension(String fileName) {
		return PngImageUtils.stripExtension(fileName);
	}

	public static void openNativePngDialog(Consumer<ImportResult> onComplete) {
		if (!DIALOG_OPEN.compareAndSet(false, true)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		Path skinsDir = ConfigManager.getInstance().getSkinsDir();
		ConfigManager.getInstance().ensureDirectoriesExist();

		CompletableFuture.runAsync(() -> {
			try {
				Path chosen = PngImageUtils.choosePngFileNative(skinsDir, "Select HD Skin PNG (64x64 - 2048x2048)");
				ImportResult res = (chosen == null) ? ImportResult.canceledResult() : importPngFile(chosen);
				mc.execute(() -> {
					DIALOG_OPEN.set(false);
					onComplete.accept(res);
				});
			} catch (Throwable t) {
				mc.execute(() -> {
					DIALOG_OPEN.set(false);
					onComplete.accept(ImportResult.fail("Could not open file picker: " + t.getMessage()));
				});
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	public static ImportResult importPngFile(Path sourcePath) {
		if (sourcePath == null || !Files.isRegularFile(sourcePath)) {
			return ImportResult.fail("Selected file does not exist.");
		}
		SkinValidator.ValidationResult check = SkinValidator.validatePngFile(sourcePath);
		if (!check.valid()) {
			return ImportResult.fail(check.errorMessage());
		}
		ConfigManager.getInstance().ensureDirectoriesExist();
		Path skinsDir = ConfigManager.getInstance().getSkinsDir();
		String safeName = PngImageUtils.sanitizeFileName(sourcePath.getFileName().toString(), "skin");
		Path destination = PngImageUtils.resolveUniqueTarget(skinsDir, safeName);

		try {
			Files.copy(sourcePath, destination, StandardCopyOption.REPLACE_EXISTING);
			long lastMod = Files.getLastModifiedTime(destination).toMillis();
			String fileName = destination.getFileName().toString();
			SkinEntry entry = new SkinEntry(
					fileName,
					PngImageUtils.stripExtension(fileName),
					destination,
					check.width(),
					check.height(),
					lastMod
			);
			return ImportResult.ok(entry, "Imported '" + entry.displayName() + "' (" + entry.resolutionBadge() + ")");
		} catch (IOException e) {
			return ImportResult.fail("Failed to copy skin file: " + e.getMessage());
		}
	}
}
