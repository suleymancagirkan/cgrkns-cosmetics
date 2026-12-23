package dev.suleyman.cgrknshdskins.companion;

import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.zip.CRC32;

public final class CompanionManager {
	public static final Identifier CREATURES_ATLAS_TEXTURE = CgrknSHdSkins.id(CommonCompanionMeshEngine.CREATURES_ATLAS_REL_PATH);
	private static final CompanionManager INSTANCE = new CompanionManager();

	private final List<CompanionEntry> customCompanions = new ArrayList<>();
	private final Map<String, Identifier> customTextures = new HashMap<>();
	private final Map<String, Identifier> remoteTextures = new HashMap<>();
	private long texGen = 0L;

	public record UploadResult(boolean success, boolean cancelled, CompanionEntry entry, String message) {
	}

	private CompanionManager() {
	}

	public static CompanionManager getInstance() {
		return INSTANCE;
	}

	public void initialize() {
		reloadCustomCompanions();
	}

	public synchronized void reloadCustomCompanions() {
		this.customCompanions.clear();
		Path dir = ConfigManager.getInstance().getCompanionsCustomDirectory();
		if (!Files.isDirectory(dir)) {
			return;
		}
		List<Path> files = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir, "*.png")) {
			for (Path p : stream) {
				if (Files.isRegularFile(p)) {
					files.add(p);
				}
			}
		} catch (IOException ignored) {
			return;
		}
		files.sort(Comparator.comparing(p -> p.getFileName().toString().toLowerCase(Locale.ROOT)));
		for (Path file : files) {
			PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(file);
			if (!h.valid()) {
				continue;
			}
			String fn = file.getFileName().toString();
			this.customCompanions.add(new CompanionEntry(
					"custom:" + fn,
					PngImageUtils.stripExtension(fn),
					"",
					false,
					CompanionStyle.MINI_PLAYER,
					-1,
					file,
					h.width(),
					h.height()
			));
		}
	}

	public synchronized List<CompanionEntry> getAllCompanions() {
		List<CompanionEntry> all = new ArrayList<>(CommonCompanionMeshEngine.PRESETS.size() + this.customCompanions.size());
		for (CommonCompanionMeshEngine.PresetCompanionSpec p : CommonCompanionMeshEngine.PRESETS) {
			all.add(new CompanionEntry(p.id(), p.displayName(), p.translationKey(), true, p.style(), p.iconTileIndex(), null, 64, 64));
		}
		all.addAll(this.customCompanions);
		return Collections.unmodifiableList(all);
	}

	public Optional<CompanionEntry> findById(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		String trimmed = id.trim();
		for (CompanionEntry e : getAllCompanions()) {
			if (e.id().equals(trimmed)) {
				return Optional.of(e);
			}
		}
		return Optional.empty();
	}

	public synchronized Identifier resolveDollSkinTexture(String companionId, Identifier fallbackPlayerSkin) {
		if (companionId == null || companionId.isBlank() || "preset:mini_me".equals(companionId)) {
			return fallbackPlayerSkin;
		}
		if (companionId.startsWith("remote:")) {
			String sha = companionId.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			Identifier remote = this.remoteTextures.get(sha);
			return remote != null ? remote : fallbackPlayerSkin;
		}
		if (companionId.startsWith("custom:")) {
			Identifier cached = this.customTextures.get(companionId);
			if (cached != null) {
				return cached;
			}
			Optional<CompanionEntry> opt = findById(companionId);
			if (opt.isPresent() && opt.get().localFile() != null && Files.isRegularFile(opt.get().localFile())) {
				try (InputStream in = Files.newInputStream(opt.get().localFile())) {
					NativeImage img = NativeImage.read(in);
					stripAlphaOnSolidSkinZones(img);
					Identifier id = registerGpuTexture("companions/custom_" + crcHex(companionId), img);
					this.customTextures.put(companionId, id);
					return id;
				} catch (Exception e) {
					CgrknSHdSkins.LOGGER.warn("Failed to load custom companion skin {}", companionId, e);
				}
			}
		}
		return fallbackPlayerSkin;
	}

	public synchronized void registerRemoteCompanionTexture(String sha256, byte[] pngBytes) {
		if (sha256 == null || pngBytes == null || this.remoteTextures.containsKey(sha256)) {
			return;
		}
		try {
			NativeImage img = NativeImage.read(pngBytes);
			stripAlphaOnSolidSkinZones(img);
			Identifier id = registerGpuTexture("companions/remote_" + crcHex(sha256), img);
			this.remoteTextures.put(sha256, id);
		} catch (Exception ignored) {
		}
	}

	public void selectCompanion(String companionId) {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setSelectedCompanionId(companionId == null ? "" : companionId);
		ConfigManager.getInstance().save();
		CloudflareSyncManager.getInstance().notifyLocalCosmeticsChanged();
	}

	public void clearSelectedCompanion() {
		selectCompanion("");
	}

	public byte[] readSelectedCustomCompanionBytes() {
		String id = ConfigManager.getInstance().getConfig().getSelectedCompanionId();
		if (!id.startsWith("custom:")) {
			return null;
		}
		Optional<CompanionEntry> opt = findById(id);
		if (opt.isPresent() && opt.get().localFile() != null && Files.isRegularFile(opt.get().localFile())) {
			try {
				return Files.readAllBytes(opt.get().localFile());
			} catch (IOException ignored) {
			}
		}
		return null;
	}

	public void selectAndImportCompanionAsync(Consumer<UploadResult> callback) {
		Minecraft mc = Minecraft.getInstance();
		Path dir = ConfigManager.getInstance().getCompanionsCustomDirectory();
		CompletableFuture.runAsync(() -> {
			Path chosen = PngImageUtils.choosePngFileNative(dir, "Select Mini Companion Skin PNG (64x64 - 2048x2048)");
			UploadResult res = (chosen == null)
					? new UploadResult(false, true, null, "")
					: importCustomCompanion(chosen);
			if (mc != null) {
				mc.execute(() -> callback.accept(res));
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	public synchronized UploadResult importCustomCompanion(Path sourceFile) {
		PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(sourceFile);
		if (!h.valid()) {
			return new UploadResult(false, false, null, h.errorMessage());
		}
		try {
			Path dir = ConfigManager.getInstance().getCompanionsCustomDirectory();
			Files.createDirectories(dir);
			Path dst = PngImageUtils.resolveUniqueTarget(dir, PngImageUtils.sanitizeFileName(sourceFile.getFileName().toString(), "mini_doll"));
			Files.copy(sourceFile, dst, StandardCopyOption.REPLACE_EXISTING);
			reloadCustomCompanions();
			String id = "custom:" + dst.getFileName().toString();
			this.customTextures.remove(id);
			selectCompanion(id);
			CompanionEntry entry = findById(id).orElse(null);
			return new UploadResult(true, false, entry, dst.getFileName().toString());
		} catch (IOException e) {
			return new UploadResult(false, false, null, e.getMessage());
		}
	}

	public synchronized boolean deleteCustomCompanion(String companionId) {
		if (companionId == null || !companionId.startsWith("custom:")) {
			return false;
		}
		Optional<CompanionEntry> opt = findById(companionId);
		if (opt.isEmpty() || opt.get().localFile() == null) {
			return false;
		}
		try {
			Files.deleteIfExists(opt.get().localFile());
			Identifier tex = this.customTextures.remove(companionId);
			if (tex != null && Minecraft.getInstance() != null) {
				Minecraft.getInstance().getTextureManager().release(tex);
			}
			if (companionId.equals(ConfigManager.getInstance().getConfig().getSelectedCompanionId())) {
				clearSelectedCompanion();
			}
			reloadCustomCompanions();
			return true;
		} catch (IOException e) {
			return false;
		}
	}

	private Identifier registerGpuTexture(String prefix, NativeImage image) {
		Identifier id = CgrknSHdSkins.id(prefix + "_" + (++this.texGen) + ".png");
		TextureResources res = TextureResources.from2dImage(id::toString, image);
		Minecraft.getInstance().getTextureManager().registerProvider(id, new ExternalTextureProvider(res));
		return id;
	}

	private static void stripAlphaOnSolidSkinZones(NativeImage image) {
		int w = image.getWidth();
		int h = image.getHeight();
		if (w != h || w < 64) return;
		int s = w / 64;
		forceOpaque(image, 0, 0, 32 * s, 16 * s);
		forceOpaque(image, 0, 16 * s, 64 * s, 32 * s);
		forceOpaque(image, 16 * s, 48 * s, 48 * s, 64 * s);
	}

	private static void forceOpaque(NativeImage img, int x0, int y0, int x1, int y1) {
		for (int y = y0; y < y1; y++) {
			for (int x = x0; x < x1; x++) {
				img.setPixel(x, y, img.getPixel(x, y) | 0xFF000000);
			}
		}
	}

	private static String crcHex(String s) {
		CRC32 crc = new CRC32();
		crc.update(s.getBytes(StandardCharsets.UTF_8));
		return Long.toHexString(crc.getValue());
	}
}
