package dev.suleyman.cgrknshdskins.cape;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticDefinition;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticRegistry;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticType;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.SkinFileImporter;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.core.ClientAsset;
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
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.ByteBuffer;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.zip.CRC32;

public final class CapeManager {
	private static final CapeManager INSTANCE = new CapeManager();
	private static final AtomicBoolean DIALOG_OPEN = new AtomicBoolean(false);

	private final CapeTextureProcessor textureProcessor = new CapeTextureProcessor();
	private final List<CapeEntry> officialCapes = new ArrayList<>();
	private final List<CapeEntry> customCapes = new ArrayList<>();
	private final Map<String, Identifier> previewTextures = new HashMap<>();
	private final Set<String> activeDownloads = ConcurrentHashMap.newKeySet();
	private final Set<String> failedDownloads = ConcurrentHashMap.newKeySet();

	private Identifier activeCapeTextureId;
	private ClientAsset.Texture activeCapeAsset;
	private String loadedActiveCapeId = "";
	private long activeGeneration = 0L;

	public record UploadResult(boolean success, boolean cancelled, CapeEntry entry, String message) {
		public static UploadResult ok(CapeEntry entry, String message) {
			return new UploadResult(true, false, entry, message);
		}

		public static UploadResult canceledResult() {
			return new UploadResult(false, true, null, "");
		}

		public static UploadResult fail(String message) {
			return new UploadResult(false, false, null, message);
		}
	}

	private CapeManager() {
	}

	public static CapeManager getInstance() {
		return INSTANCE;
	}

	public static boolean isDialogOpen() {
		return DIALOG_OPEN.get();
	}

	public void initialize() {
		ConfigManager.getInstance().ensureDirectoriesExist();
		refreshCapes();

		// Pre-warm active configured cape in background if it's an uncached official cape
		String selectedId = ConfigManager.getInstance().getConfig().getSelectedCapeId();
		if (!selectedId.isEmpty()) {
			findCape(selectedId).ifPresent(entry -> {
				if (entry.official() && !Files.isRegularFile(entry.localFile())) {
					ensureOfficialCapeCachedAsync(entry, () -> equipCape(entry));
				}
			});
		}
	}

	public synchronized void refreshCapes() {
		this.failedDownloads.clear();
		ConfigManager cfgManager = ConfigManager.getInstance();
		cfgManager.ensureDirectoriesExist();
		Path cacheDir = cfgManager.getCapesCacheDir();
		Path customDir = cfgManager.getCustomCapesDir();

		this.officialCapes.clear();
		for (OfficialCapeCatalog.OfficialCapeSpec spec : OfficialCapeCatalog.ALL) {
			this.officialCapes.add(spec.toEntry(cacheDir));
		}

		List<CapeEntry> discoveredCustom = new ArrayList<>();
		Set<String> seenNames = new HashSet<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(customDir, "*.{png,PNG}")) {
			for (Path path : stream) {
				if (!Files.isRegularFile(path)) {
					continue;
				}
				CapeTextureProcessor.CapeHeaderResult check = CapeTextureProcessor.validateCapePngFile(path);
				if (!check.valid()) {
					CgrknSHdSkins.LOGGER.warn("Skipping invalid custom cape {}: {}", path.getFileName(), check.errorMessage());
					continue;
				}
				String fileName = path.getFileName().toString();
				if (!seenNames.add(fileName)) {
					continue;
				}
				String display = SkinFileImporter.stripPngExtension(fileName);
				discoveredCustom.add(new CapeEntry(
						CapeEntry.CUSTOM_PREFIX + fileName,
						display,
						check.width() + "x" + check.height(),
						false,
						null,
						path,
						check.width(),
						check.height()
				));
			}
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to scan custom capes directory {}", customDir, e);
		}

		discoveredCustom.sort(Comparator.comparing(c -> c.displayName().toLowerCase(Locale.ROOT)));
		this.customCapes.clear();
		this.customCapes.addAll(discoveredCustom);

		// Verify active custom cape still exists on disk
		ModConfig cfg = cfgManager.getConfig();
		String selectedId = cfg.getSelectedCapeId();
		if (selectedId.startsWith(CapeEntry.CUSTOM_PREFIX) && findCape(selectedId).isEmpty()) {
			unequipCape();
		}
	}

	public synchronized List<CapeEntry> getAllCapes() {
		List<CapeEntry> combined = new ArrayList<>(this.customCapes.size() + this.officialCapes.size());
		combined.addAll(this.customCapes);
		combined.addAll(this.officialCapes);
		return Collections.unmodifiableList(combined);
	}

	public synchronized List<CapeEntry> getOfficialCapes() {
		return Collections.unmodifiableList(new ArrayList<>(this.officialCapes));
	}

	public synchronized List<CapeEntry> getCustomCapes() {
		return Collections.unmodifiableList(new ArrayList<>(this.customCapes));
	}

	public synchronized Optional<CapeEntry> findCape(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		for (CapeEntry c : this.customCapes) {
			if (c.id().equals(id)) {
				return Optional.of(c);
			}
		}
		for (CapeEntry c : this.officialCapes) {
			if (c.id().equals(id)) {
				return Optional.of(c);
			}
		}
		return Optional.empty();
	}

	public boolean isDownloading(CapeEntry entry) {
		return entry != null && this.activeDownloads.contains(entry.id());
	}

	public boolean hasDownloadFailed(CapeEntry entry) {
		return entry != null && this.failedDownloads.contains(entry.id());
	}

	/**
	 * Returns the GUI preview texture if ready, or kicks off a background download for official capes.
	 */
	public synchronized Optional<Identifier> getOrRequestPreviewTexture(CapeEntry entry) {
		if (entry == null) {
			return Optional.empty();
		}
		Identifier existing = this.previewTextures.get(entry.id());
		if (existing != null) {
			return Optional.of(existing);
		}

		if (entry.official() && !Files.isRegularFile(entry.localFile())) {
			ensureOfficialCapeCachedAsync(entry, null);
			return Optional.empty();
		}

		if (!Files.isRegularFile(entry.localFile())) {
			return Optional.empty();
		}

		Identifier previewId = buildCapeIdentifier("cape_preview", entry.id(), 0L);
		try {
			this.textureProcessor.uploadCapeTexture(previewId, entry.localFile());
			this.previewTextures.put(entry.id(), previewId);
			return Optional.of(previewId);
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.warn("Failed to load cape preview texture for {}", entry.id(), e);
			return Optional.empty();
		}
	}

	public synchronized void releasePreviewTextures() {
		for (Identifier id : this.previewTextures.values()) {
			this.textureProcessor.releaseTexture(id);
		}
		this.previewTextures.clear();
	}

	public synchronized boolean equipCape(CapeEntry entry) {
		if (entry == null) {
			return false;
		}
		if (entry.official() && !Files.isRegularFile(entry.localFile())) {
			ModConfig cfg = ConfigManager.getInstance().getConfig();
			cfg.setSelectedCapeId(entry.id());
			ConfigManager.getInstance().save();
			ensureOfficialCapeCachedAsync(entry, () -> equipCape(entry));
			return true;
		}

		if (!Files.isRegularFile(entry.localFile())) {
			return false;
		}

		try {
			Identifier nextId = buildCapeIdentifier("cape_active", entry.id(), ++this.activeGeneration);
			ClientAsset.Texture uploaded = this.textureProcessor.uploadCapeTexture(nextId, entry.localFile());
			if (this.activeCapeTextureId != null && !this.activeCapeTextureId.equals(nextId)) {
				this.textureProcessor.releaseTexture(this.activeCapeTextureId);
			}
			this.activeCapeTextureId = nextId;
			this.activeCapeAsset = uploaded;
			this.loadedActiveCapeId = entry.id();

			registerActiveInCosmeticRegistry(entry, uploaded);

			ModConfig cfg = ConfigManager.getInstance().getConfig();
			cfg.setSelectedCapeId(entry.id());
			ConfigManager.getInstance().save();
			HdSkinManager.getInstance().onCosmeticUpdated();
			CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
			return true;
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to equip cape {}", entry.id(), e);
			return false;
		}
	}

	public synchronized void unequipCape() {
		String prevId = ConfigManager.getInstance().getConfig().getSelectedCapeId();
		if (!prevId.isEmpty()) {
			CosmeticRegistry.getInstance().unregister(prevId);
		}
		if (!this.loadedActiveCapeId.isEmpty()) {
			CosmeticRegistry.getInstance().unregister(this.loadedActiveCapeId);
		}
		if (this.activeCapeTextureId != null) {
			this.textureProcessor.releaseTexture(this.activeCapeTextureId);
			this.activeCapeTextureId = null;
		}
		this.activeCapeAsset = null;
		this.loadedActiveCapeId = "";

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setSelectedCapeId("");
		ConfigManager.getInstance().save();
		HdSkinManager.getInstance().onCosmeticUpdated();
		CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
	}

	public synchronized boolean deleteCustomCape(CapeEntry entry) {
		if (entry == null || entry.official()) {
			return false;
		}
		if (entry.id().equals(ConfigManager.getInstance().getConfig().getSelectedCapeId())) {
			unequipCape();
		}
		Identifier preview = this.previewTextures.remove(entry.id());
		if (preview != null) {
			this.textureProcessor.releaseTexture(preview);
		}
		try {
			Files.deleteIfExists(entry.localFile());
			this.customCapes.removeIf(c -> c.id().equals(entry.id()));
			return true;
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to delete custom cape {}", entry.localFile(), e);
			return false;
		}
	}

	public synchronized void ensureActiveCapeLoadedOnRenderThread() {
		String selectedId = ConfigManager.getInstance().getConfig().getSelectedCapeId();
		if (selectedId.isEmpty()) {
			return;
		}
		if (this.activeCapeAsset != null && selectedId.equals(this.loadedActiveCapeId)) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || !mc.isSameThread()) {
			return;
		}
		Optional<CapeEntry> entryOpt = findCape(selectedId);
		if (entryOpt.isEmpty()) {
			return;
		}
		CapeEntry entry = entryOpt.get();
		if (Files.isRegularFile(entry.localFile())) {
			equipCape(entry);
		} else if (entry.official()) {
			ensureOfficialCapeCachedAsync(entry, () -> equipCape(entry));
		}
	}

	private void registerActiveInCosmeticRegistry(CapeEntry entry, ClientAsset.Texture asset) {
		CosmeticRegistry.getInstance().register(new CosmeticDefinition() {
			@Override
			public String id() {
				return entry.id();
			}

			@Override
			public String displayName() {
				return entry.displayName();
			}

			@Override
			public CosmeticType type() {
				return CosmeticType.CAPE;
			}

			@Override
			public int width() {
				return entry.width();
			}

			@Override
			public int height() {
				return entry.height();
			}

			@Override
			public ClientAsset.Texture textureAsset() {
				return asset;
			}
		});
	}

	private void ensureOfficialCapeCachedAsync(CapeEntry entry, Runnable onCachedMainThread) {
		if (entry == null || !entry.official() || entry.remoteUrl() == null) {
			return;
		}
		if (this.failedDownloads.contains(entry.id()) || !this.activeDownloads.add(entry.id())) {
			return;
		}

		CompletableFuture.runAsync(() -> {
			HttpURLConnection conn = null;
			try {
				Files.createDirectories(entry.localFile().getParent());
				conn = (HttpURLConnection) URI.create(entry.remoteUrl()).toURL().openConnection();
				conn.setConnectTimeout(6000);
				conn.setReadTimeout(8000);
				conn.setDoInput(true);
				conn.setDoOutput(false);
				conn.connect();

				int code = conn.getResponseCode();
				if (code / 100 != 2) {
					throw new IOException("HTTP " + code + " from " + entry.remoteUrl());
				}

				byte[] bytes;
				try (InputStream in = conn.getInputStream()) {
					bytes = in.readAllBytes();
				}

				CapeTextureProcessor.CapeHeaderResult check = CapeTextureProcessor.validateCapePngBytes(bytes);
				if (!check.valid()) {
					throw new IOException(check.errorMessage());
				}

				Path tmp = entry.localFile().resolveSibling("~" + entry.localFile().getFileName().toString());
				Files.write(tmp, bytes);
				Files.move(tmp, entry.localFile(), StandardCopyOption.REPLACE_EXISTING);

				Minecraft mc = Minecraft.getInstance();
				if (mc != null && onCachedMainThread != null) {
					mc.execute(onCachedMainThread);
				}
			} catch (Exception e) {
				this.failedDownloads.add(entry.id());
				CgrknSHdSkins.LOGGER.warn("Failed to download official cape {} from {}", entry.id(), entry.remoteUrl(), e);
			} finally {
				if (conn != null) {
					conn.disconnect();
				}
				this.activeDownloads.remove(entry.id());
			}
		}, Util.nonCriticalIoPool());
	}

	public static void openNativeCapeUploadDialog(Consumer<UploadResult> onComplete) {
		if (!DIALOG_OPEN.compareAndSet(false, true)) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		Path customDir = ConfigManager.getInstance().getCustomCapesDir();
		ConfigManager.getInstance().ensureDirectoriesExist();

		try {
			long windowHandle = mc.getWindow() != null ? mc.getWindow().handle() : 0L;
			ByteBuffer filterName = MemoryUtil.memUTF8("PNG Cape Files (*.png)");
			ByteBuffer filterPattern = MemoryUtil.memUTF8("png");
			SDL_DialogFileFilter.Buffer filters = SDL_DialogFileFilter.calloc(1);
			filters.get(0).set(filterName, filterPattern);

			final SDL_DialogFileCallback[] callbackRef = new SDL_DialogFileCallback[1];
			callbackRef[0] = SDL_DialogFileCallback.create((userdata, filelist, filter) -> {
				try {
					if (filelist == 0L) {
						CgrknSHdSkins.LOGGER.warn("SDL cape dialog unavailable ({}), falling back", SDLError.SDL_GetError());
						openFallbackCapeDialog(customDir, onComplete);
						return;
					}
					PointerBuffer ptrBuf = MemoryUtil.memPointerBuffer(filelist, 1);
					long firstPtr = ptrBuf.get(0);
					if (firstPtr == 0L) {
						DIALOG_OPEN.set(false);
						mc.execute(() -> onComplete.accept(UploadResult.canceledResult()));
						return;
					}
					String chosenPath = MemoryUtil.memUTF8(firstPtr);
					DIALOG_OPEN.set(false);
					mc.execute(() -> onComplete.accept(importCustomCapePng(Path.of(chosenPath))));
				} finally {
					filters.free();
					MemoryUtil.memFree(filterName);
					MemoryUtil.memFree(filterPattern);
					if (callbackRef[0] != null) {
						callbackRef[0].free();
					}
				}
			});

			String defaultLoc = customDir.toAbsolutePath().toString() + File.separator;
			SDLDialog.SDL_ShowOpenFileDialog(callbackRef[0], 0L, windowHandle, filters, defaultLoc, false);
		} catch (Throwable t) {
			openFallbackCapeDialog(customDir, onComplete);
		}
	}

	private static void openFallbackCapeDialog(Path customDir, Consumer<UploadResult> onComplete) {
		Minecraft mc = Minecraft.getInstance();
		if (!GraphicsEnvironment.isHeadless()) {
			Thread t = new Thread(() -> {
				Frame dummy = null;
				try {
					dummy = new Frame();
					FileDialog dialog = new FileDialog(dummy, "Upload Custom HD Cape (.png)", FileDialog.LOAD);
					dialog.setDirectory(customDir.toAbsolutePath().toString());
					dialog.setFilenameFilter((d, name) -> name != null && name.toLowerCase(Locale.ROOT).endsWith(".png"));
					dialog.setVisible(true);
					String dir = dialog.getDirectory();
					String file = dialog.getFile();
					DIALOG_OPEN.set(false);
					if (dir == null || file == null) {
						mc.execute(() -> onComplete.accept(UploadResult.canceledResult()));
					} else {
						Path chosen = Path.of(dir, file);
						mc.execute(() -> onComplete.accept(importCustomCapePng(chosen)));
					}
				} catch (Throwable err) {
					DIALOG_OPEN.set(false);
					openFolderFallback(customDir, mc, onComplete);
				} finally {
					if (dummy != null) {
						dummy.dispose();
					}
				}
			}, "CgrknsHdSkins-CapeDialog");
			t.setDaemon(true);
			t.start();
		} else {
			DIALOG_OPEN.set(false);
			openFolderFallback(customDir, mc, onComplete);
		}
	}

	private static void openFolderFallback(Path customDir, Minecraft mc, Consumer<UploadResult> onComplete) {
		try {
			if (!GraphicsEnvironment.isHeadless() && Desktop.isDesktopSupported()) {
				Desktop.getDesktop().open(customDir.toFile());
			}
		} catch (Throwable ignored) {
		}
		mc.execute(() -> onComplete.accept(UploadResult.fail(
				"File dialog unavailable. Drag & drop a .png cape here or copy to config/" + CgrknSHdSkins.MOD_ID + "/capes/custom/."
		)));
	}

	public static UploadResult importCustomCapePng(Path sourceFile) {
		if (sourceFile == null || !Files.isRegularFile(sourceFile)) {
			return UploadResult.fail("Selected cape file does not exist.");
		}
		CapeTextureProcessor.CapeHeaderResult validation = CapeTextureProcessor.validateCapePngFile(sourceFile);
		if (!validation.valid()) {
			return UploadResult.fail(validation.errorMessage());
		}

		ConfigManager cfgManager = ConfigManager.getInstance();
		cfgManager.ensureDirectoriesExist();
		Path customDir = cfgManager.getCustomCapesDir().toAbsolutePath().normalize();
		Path normalizedSrc = sourceFile.toAbsolutePath().normalize();

		try {
			Path target;
			if (normalizedSrc.getParent() != null && normalizedSrc.getParent().equals(customDir)) {
				target = normalizedSrc;
			} else {
				String base = SkinFileImporter.stripPngExtension(sourceFile.getFileName().toString())
						.replaceAll("[^a-zA-Z0-9._ -]", "_").trim();
				if (base.isEmpty()) {
					base = "custom_cape";
				}
				if (base.length() > 48) {
					base = base.substring(0, 48).trim();
				}
				target = customDir.resolve(base + ".png");
				int counter = 2;
				while (Files.exists(target) && counter < 10_000) {
					target = customDir.resolve(base + "_" + counter + ".png");
					counter++;
				}
				Files.copy(normalizedSrc, target, StandardCopyOption.REPLACE_EXISTING);
			}

			String fileName = target.getFileName().toString();
			String display = SkinFileImporter.stripPngExtension(fileName);
			CapeEntry entry = new CapeEntry(
					CapeEntry.CUSTOM_PREFIX + fileName,
					display,
					validation.width() + "x" + validation.height(),
					false,
					null,
					target,
					validation.width(),
					validation.height()
			);
			return UploadResult.ok(entry, "Uploaded cape '" + display + "' (" + entry.effectiveBadge() + ")");
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to copy custom cape {}", sourceFile, e);
			return UploadResult.fail("Failed to copy cape PNG: " + e.getMessage());
		}
	}

	private static Identifier buildCapeIdentifier(String folder, String capeId, long generation) {
		CRC32 crc = new CRC32();
		crc.update(capeId.getBytes(StandardCharsets.UTF_8));
		String slug = capeId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
		String genPart = generation > 0 ? ("_" + generation) : "";
		return CgrknSHdSkins.id(folder + "/" + Long.toHexString(crc.getValue()) + genPart + "_" + slug);
	}
}
