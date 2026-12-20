package dev.suleyman.cgrknshdskins.wing;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeTextureProcessor;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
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
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.CRC32;

public final class WingManager {
	private static final WingManager INSTANCE = new WingManager();
	private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

	private final List<WingEntry> customWings = new ArrayList<>();
	private final Map<Identifier, TextureResources> allocatedTextures = new HashMap<>();
	private final Map<String, Identifier> customTextureIds = new HashMap<>();
	private final Map<String, Identifier> remoteTextureIds = new HashMap<>();
	private long generation = 0L;

	public record UploadResult(boolean success, boolean cancelled, WingEntry entry, String message) {
		public static UploadResult ok(WingEntry entry, String message) {
			return new UploadResult(true, false, entry, message);
		}

		public static UploadResult canceledResult() {
			return new UploadResult(false, true, null, "");
		}

		public static UploadResult fail(String message) {
			return new UploadResult(false, false, null, message);
		}
	}

	private WingManager() {
	}

	public static WingManager getInstance() {
		return INSTANCE;
	}

	public Path getCustomWingsDirectory() {
		return ConfigManager.getInstance().getWingsCustomDirectory();
	}

	public void initialize() {
		try {
			Files.createDirectories(getCustomWingsDirectory());
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to create custom wings directory", e);
		}
		reloadCustomWings();
	}

	public synchronized void reloadCustomWings() {
		this.customWings.clear();
		Path dir = getCustomWingsDirectory();
		if (!Files.isDirectory(dir)) {
			return;
		}
		List<Path> files = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
			for (Path path : stream) {
				if (Files.isRegularFile(path)) {
					files.add(path);
				}
			}
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.warn("Failed to scan custom wings directory", e);
			return;
		}
		files.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
		for (Path file : files) {
			CapeTextureProcessor.CapeHeaderResult header = CapeTextureProcessor.validateCapePngFile(file);
			if (!header.valid()) {
				continue;
			}
			String fileName = file.getFileName().toString();
			String displayName = stripExtension(fileName);
			String id = "custom:" + fileName;
			Identifier texId = buildSafeIdentifier("wings/custom/" + fileName, 0L);
			this.customWings.add(new WingEntry(
					id,
					displayName,
					WingEntry.Source.CUSTOM,
					WingStyle.PIXEL_FEATHER,
					texId,
					file,
					0xFF56C2FF,
					header.width(),
					header.height()
			));
		}
	}

	public synchronized List<WingEntry> getAllWings() {
		List<WingEntry> all = new ArrayList<>(WingPresetCatalog.getAll().size() + this.customWings.size());
		all.addAll(WingPresetCatalog.getAll());
		all.addAll(this.customWings);
		return Collections.unmodifiableList(all);
	}

	public Optional<WingEntry> findWingById(String wingId) {
		if (wingId == null || wingId.isBlank()) {
			return Optional.empty();
		}
		WingEntry preset = WingPresetCatalog.findById(wingId);
		if (preset != null) {
			return Optional.of(preset);
		}
		synchronized (this) {
			for (WingEntry custom : this.customWings) {
				if (custom.id().equals(wingId)) {
					return Optional.of(custom);
				}
			}
		}
		return Optional.empty();
	}

	public String getSelectedWingId() {
		return ConfigManager.getInstance().getConfig().getSelectedWingId();
	}

	public synchronized void selectWing(String wingId) {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setSelectedWingId(wingId == null ? "" : wingId.trim());
		ConfigManager.getInstance().save();
		CloudflareSyncManager.getInstance().notifyLocalCosmeticsChanged();
	}

	public void clearSelectedWing() {
		selectWing("");
	}

	public WingStyle resolveWingStyle(String wingId) {
		if (wingId == null || wingId.isBlank()) {
			return WingStyle.PIXEL_FEATHER;
		}
		WingEntry preset = WingPresetCatalog.findById(wingId);
		return preset != null ? preset.style() : WingStyle.PIXEL_FEATHER;
	}

	public synchronized Identifier resolveWingTexture(String wingId) {
		if (wingId == null || wingId.isBlank()) {
			return null;
		}
		WingEntry preset = WingPresetCatalog.findById(wingId);
		if (preset != null) {
			return preset.textureId();
		}
		if (wingId.startsWith("remote:")) {
			String sha = wingId.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			return this.remoteTextureIds.get(sha);
		}
		if (wingId.startsWith("custom:")) {
			Identifier cached = this.customTextureIds.get(wingId);
			if (cached != null) {
				return cached;
			}
			Optional<WingEntry> entryOpt = findWingById(wingId);
			if (entryOpt.isPresent() && entryOpt.get().localFile() != null) {
				Identifier uploaded = uploadPngFile(entryOpt.get().localFile(), "wings/custom/" + entryOpt.get().localFile().getFileName());
				if (uploaded != null) {
					this.customTextureIds.put(wingId, uploaded);
					return uploaded;
				}
			}
		}
		return null;
	}

	public byte[] readSelectedCustomWingBytes() {
		String id = getSelectedWingId();
		if (!id.startsWith("custom:")) {
			return null;
		}
		Optional<WingEntry> entryOpt = findWingById(id);
		if (entryOpt.isEmpty() || entryOpt.get().localFile() == null) {
			return null;
		}
		try {
			return Files.readAllBytes(entryOpt.get().localFile());
		} catch (IOException e) {
			return null;
		}
	}

	public synchronized void registerRemoteWingTexture(String sha256, byte[] pngBytes) {
		if (sha256 == null || sha256.isBlank() || pngBytes == null || pngBytes.length < 24) {
			return;
		}
		String key = sha256.toLowerCase(Locale.ROOT);
		if (this.remoteTextureIds.containsKey(key)) {
			return;
		}
		CapeTextureProcessor.CapeHeaderResult header = CapeTextureProcessor.validateCapePngBytes(pngBytes);
		if (!header.valid()) {
			return;
		}
		Identifier id = uploadPngBytes(pngBytes, "wings/remote/" + key);
		if (id != null) {
			this.remoteTextureIds.put(key, id);
		}
	}

	public UploadResult importCustomWing(Path sourceFile) {
		if (sourceFile == null || !Files.isRegularFile(sourceFile)) {
			return UploadResult.fail("Seçilen dosya bulunamadı.");
		}
		CapeTextureProcessor.CapeHeaderResult header = CapeTextureProcessor.validateCapePngFile(sourceFile);
		if (!header.valid()) {
			return UploadResult.fail(header.errorMessage());
		}

		try {
			Files.createDirectories(getCustomWingsDirectory());
			String baseName = sanitizeFileName(sourceFile.getFileName().toString());
			Path target = resolveUniqueTarget(getCustomWingsDirectory(), baseName);
			Files.copy(sourceFile, target, StandardCopyOption.REPLACE_EXISTING);

			synchronized (this) {
				String oldId = "custom:" + target.getFileName().toString();
				Identifier oldTex = this.customTextureIds.remove(oldId);
				if (oldTex != null) {
					releaseTexture(oldTex);
				}
			}
			reloadCustomWings();

			String newId = "custom:" + target.getFileName().toString();
			WingEntry entry = findWingById(newId).orElse(null);
			if (entry == null) {
				return UploadResult.fail("Kanat dosyası içe aktarıldı ancak yüklenemedi.");
			}
			selectWing(entry.id());
			return UploadResult.ok(entry, entry.displayName() + " (" + header.width() + "x" + header.height() + ")");
		} catch (IOException e) {
			return UploadResult.fail("Kanat kopyalanamadı: " + e.getMessage());
		}
	}

	public synchronized boolean deleteCustomWing(String wingId) {
		Optional<WingEntry> entryOpt = findWingById(wingId);
		if (entryOpt.isEmpty() || !entryOpt.get().isCustom() || entryOpt.get().localFile() == null) {
			return false;
		}
		try {
			Files.deleteIfExists(entryOpt.get().localFile());
		} catch (IOException e) {
			return false;
		}
		Identifier tex = this.customTextureIds.remove(wingId);
		if (tex != null) {
			releaseTexture(tex);
		}
		if (wingId.equals(getSelectedWingId())) {
			clearSelectedWing();
		}
		reloadCustomWings();
		return true;
	}

	public void openWingsFolder() {
		try {
			Files.createDirectories(getCustomWingsDirectory());
			if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
				Desktop.getDesktop().open(getCustomWingsDirectory().toFile());
			}
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to open custom wings folder", e);
		}
	}

	public void selectAndImportWingAsync(Consumer<UploadResult> callback) {
		if (!DIALOG_OPEN.compareAndSet(false, true)) {
			callback.accept(UploadResult.fail("Dosya seçici zaten açık."));
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		long windowHandle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;

		if (windowHandle != 0L) {
			CompletableFuture.runAsync(() -> {
				SDL_DialogFileFilter.Buffer filters = null;
				ByteBuffer nameBuf = null;
				ByteBuffer patternBuf = null;
				ByteBuffer defaultLocBuf = null;
				SDL_DialogFileCallback sdlCallback = null;
				try {
					filters = SDL_DialogFileFilter.calloc(1);
					nameBuf = MemoryUtil.memUTF8("PNG Wing Textures (*.png)");
					patternBuf = MemoryUtil.memUTF8("png");
					filters.get(0).name(nameBuf).pattern(patternBuf);

					String defaultLoc = getCustomWingsDirectory().toAbsolutePath() + File.separator;
					defaultLocBuf = MemoryUtil.memUTF8(defaultLoc);

					CompletableFuture<Path> selectedFuture = new CompletableFuture<>();
					sdlCallback = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
						if (filelist == 0L) {
							String err = SDLError.SDL_GetError();
							selectedFuture.completeExceptionally(new IOException(err != null && !err.isBlank() ? err : "SDL file dialog failed"));
							return;
						}
						PointerBuffer ptrs = MemoryUtil.memPointerBuffer(filelist, 1);
						long firstPtr = ptrs.get(0);
						if (firstPtr == 0L) {
							selectedFuture.complete(null);
						} else {
							selectedFuture.complete(Path.of(MemoryUtil.memUTF8(firstPtr)));
						}
					});

					SDLDialog.SDL_ShowOpenFileDialog(sdlCallback, 0L, windowHandle, filters, defaultLocBuf, false);
					Path chosen = selectedFuture.join();
					UploadResult result = chosen == null ? UploadResult.canceledResult() : importCustomWing(chosen);
					mc.execute(() -> {
						DIALOG_OPEN.set(false);
						callback.accept(result);
					});
				} catch (Throwable t) {
					if (!GraphicsEnvironment.isHeadless()) {
						UploadResult fallback = openAwtFileDialogFallback();
						mc.execute(() -> {
							DIALOG_OPEN.set(false);
							callback.accept(fallback);
						});
					} else {
						mc.execute(() -> {
							DIALOG_OPEN.set(false);
							callback.accept(UploadResult.fail("Dosya seçici açılamadı."));
						});
					}
				} finally {
					if (sdlCallback != null) sdlCallback.free();
					if (defaultLocBuf != null) MemoryUtil.memFree(defaultLocBuf);
					if (patternBuf != null) MemoryUtil.memFree(patternBuf);
					if (nameBuf != null) MemoryUtil.memFree(nameBuf);
					if (filters != null) filters.free();
				}
			}, Util.nonCriticalIoPool());
			return;
		}

		CompletableFuture.runAsync(() -> {
			UploadResult res = openAwtFileDialogFallback();
			mc.execute(() -> {
				DIALOG_OPEN.set(false);
				callback.accept(res);
			});
		}, Util.nonCriticalIoPool());
	}

	private UploadResult openAwtFileDialogFallback() {
		if (GraphicsEnvironment.isHeadless()) {
			return UploadResult.fail("Başlıksız ortamda dosya seçici açılamaz.");
		}
		FileDialog dialog = new FileDialog((Frame) null, "Select Wing PNG", FileDialog.LOAD);
		dialog.setFilenameFilter((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".png"));
		dialog.setVisible(true);
		String file = dialog.getFile();
		String dir = dialog.getDirectory();
		dialog.dispose();
		if (file == null || dir == null) {
			return UploadResult.canceledResult();
		}
		return importCustomWing(Path.of(dir, file));
	}

	private Identifier uploadPngFile(Path file, String label) {
		try {
			return uploadPngBytes(Files.readAllBytes(file), label);
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.warn("Failed to read wing texture {}", file, e);
			return null;
		}
	}

	private Identifier uploadPngBytes(byte[] bytes, String label) {
		NativeImage image = null;
		try {
			image = NativeImage.read(new ByteArrayInputStream(bytes));
			long gen = ++this.generation;
			Identifier id = buildSafeIdentifier(label, gen);
			TextureResources resources = TextureResources.from2dImage(() -> id.toString(), image);
			image = null;

			TextureManager textureManager = Minecraft.getInstance().getTextureManager();
			ExternalTextureProvider provider = new ExternalTextureProvider(resources);
			textureManager.registerProvider(id, provider);
			this.allocatedTextures.put(id, resources);
			WingGeometryRenderer.registerCustomWingBytes(id, bytes);
			return id;
		} catch (Exception e) {
			if (image != null) {
				image.close();
			}
			CgrknSHdSkins.LOGGER.warn("Failed to upload wing texture {}", label, e);
			return null;
		}
	}

	private void releaseTexture(Identifier id) {
		if (id == null) {
			return;
		}
		WingGeometryRenderer.evictTexture(id);
		try {
			Minecraft.getInstance().getTextureManager().release(id);
		} catch (Exception ignored) {
		}
		TextureResources res = this.allocatedTextures.remove(id);
		if (res != null) {
			try {
				res.close();
			} catch (Exception ignored) {
			}
		}
	}

	public synchronized void releaseAll() {
		for (Identifier id : new ArrayList<>(this.allocatedTextures.keySet())) {
			releaseTexture(id);
		}
		this.customTextureIds.clear();
		this.remoteTextureIds.clear();
	}

	private static Identifier buildSafeIdentifier(String label, long generation) {
		CRC32 crc = new CRC32();
		crc.update(label.getBytes(StandardCharsets.UTF_8));
		String hex = Long.toHexString(crc.getValue());
		return CgrknSHdSkins.id("wings/dyn_" + hex + "_" + generation + ".png");
	}

	private static Path resolveUniqueTarget(Path dir, String baseName) {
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

	private static String sanitizeFileName(String rawName) {
		String cleaned = rawName == null ? "wing.png" : rawName.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
		if (cleaned.isEmpty() || cleaned.equals(".png")) {
			cleaned = "wing.png";
		}
		if (!cleaned.toLowerCase(Locale.ROOT).endsWith(".png")) {
			cleaned += ".png";
		}
		return cleaned;
	}

	private static String stripExtension(String fileName) {
		int dot = fileName.lastIndexOf('.');
		return dot > 0 ? fileName.substring(0, dot) : fileName;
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
}
