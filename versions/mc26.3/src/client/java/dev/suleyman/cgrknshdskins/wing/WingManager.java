package dev.suleyman.cgrknshdskins.wing;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeTextureProcessor;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.CRC32;

public final class WingManager {
	private static final WingManager INSTANCE = new WingManager();
	private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

	private final List<WingEntry> customWings = new ArrayList<>();
	private final Set<Identifier> allocatedTextures = new HashSet<>();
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
			String displayName = PngImageUtils.stripExtension(fileName);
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
		if (!PngImageUtils.validateCapeOrWingPngBytes(pngBytes).valid()) {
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
		PngImageUtils.HeaderResult header = PngImageUtils.validateCapeOrWingPngFile(sourceFile);
		if (!header.valid()) {
			return UploadResult.fail(header.errorMessage());
		}
		try {
			Files.createDirectories(getCustomWingsDirectory());
			String baseName = PngImageUtils.sanitizeFileName(sourceFile.getFileName().toString(), "wing");
			Path target = PngImageUtils.resolveUniqueTarget(getCustomWingsDirectory(), baseName);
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

	public void selectAndImportWingAsync(Consumer<UploadResult> callback) {
		if (!DIALOG_OPEN.compareAndSet(false, true)) {
			callback.accept(UploadResult.fail("Dosya seçici zaten açık."));
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		CompletableFuture.runAsync(() -> {
			Path chosen = PngImageUtils.choosePngFileNative(getCustomWingsDirectory(), "Select Wing PNG");
			UploadResult res = chosen == null ? UploadResult.canceledResult() : importCustomWing(chosen);
			mc.execute(() -> {
				DIALOG_OPEN.set(false);
				callback.accept(res);
			});
		}, Util.nonCriticalIoPool());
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
			image = NativeImage.read(bytes);
			long gen = ++this.generation;
			Identifier id = buildSafeIdentifier(label, gen);
			DynamicTexture dyn = new DynamicTexture(id::toString, image);
			image = null;
			Minecraft.getInstance().getTextureManager().register(id, dyn);
			this.allocatedTextures.add(id);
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
		this.allocatedTextures.remove(id);
		try {
			Minecraft.getInstance().getTextureManager().release(id);
		} catch (Exception ignored) {
		}
	}

	private static Identifier buildSafeIdentifier(String label, long generation) {
		CRC32 crc = new CRC32();
		crc.update(label.getBytes(StandardCharsets.UTF_8));
		String hex = Long.toHexString(crc.getValue());
		return CgrknSHdSkins.id("wings/dyn_" + hex + "_" + generation + ".png");
	}
}
