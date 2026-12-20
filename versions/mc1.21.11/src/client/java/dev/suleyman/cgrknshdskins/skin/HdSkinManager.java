package dev.suleyman.cgrknshdskins.skin;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.cosmetic.CosmeticRegistry;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.zip.CRC32;

public final class HdSkinManager {
	private static final HdSkinManager INSTANCE = new HdSkinManager();

	private final HdSkinTextureLoader textureLoader = new HdSkinTextureLoader();
	private final List<SkinEntry> skins = new ArrayList<>();
	private final Map<String, CachedPreviewTexture> previewTextures = new HashMap<>();

	private Identifier activeSkinTextureId;
	private ClientAsset.Texture activeBodyTexture;
	private long activeTextureGeneration = 0L;
	private String loadedActiveFileName = "";
	private long loadedActiveModifiedMillis = -1L;
	private boolean activeLoadAttempted = false;

	// Zero-allocation cache for local player's resolved PlayerSkin
	private PlayerSkin cachedVanillaBase;
	private ClientAsset.Texture cachedBodyAsset;
	private ClientAsset.Texture cachedCapeAsset;
	private PlayerModelType cachedModelType;
	private PlayerSkin cachedResolvedSkin;

	private record CachedPreviewTexture(Identifier textureId, long lastModifiedMillis) {
	}

	private HdSkinManager() {
	}

	public static HdSkinManager getInstance() {
		return INSTANCE;
	}

	public void initialize() {
		ConfigManager.getInstance().ensureDirectoriesExist();
		refreshSkins();
	}

	public synchronized void refreshSkins() {
		ConfigManager configManager = ConfigManager.getInstance();
		configManager.ensureDirectoriesExist();
		Path skinsDir = configManager.getSkinsDir();

		List<SkinEntry> discovered = new ArrayList<>();
		Set<String> validFileNames = new HashSet<>();

		try (DirectoryStream<Path> stream = Files.newDirectoryStream(skinsDir, "*.{png,PNG}")) {
			for (Path path : stream) {
				if (!Files.isRegularFile(path)) {
					continue;
				}
				SkinValidator.ValidationResult result = SkinValidator.validatePngFile(path);
				if (!result.valid()) {
					CgrknSHdSkins.LOGGER.warn("Skipping invalid skin {} in skins directory: {}", path.getFileName(), result.errorMessage());
					continue;
				}
				String fileName = path.getFileName().toString();
				if (!validFileNames.add(fileName)) {
					continue;
				}
				String displayName = SkinFileImporter.stripPngExtension(fileName);
				long lastMod = Files.getLastModifiedTime(path).toMillis();
				discovered.add(new SkinEntry(fileName, displayName, path, result.width(), result.height(), lastMod));
			}
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to scan skins directory {}", skinsDir, e);
		}

		discovered.sort(Comparator.comparing(entry -> entry.displayName().toLowerCase(Locale.ROOT)));
		this.skins.clear();
		this.skins.addAll(discovered);

		// Dispose stale preview textures whose files were deleted or modified
		Map<String, SkinEntry> byName = new HashMap<>();
		for (SkinEntry entry : this.skins) {
			byName.put(entry.fileName(), entry);
		}
		List<String> toEvict = new ArrayList<>();
		for (Map.Entry<String, CachedPreviewTexture> preview : this.previewTextures.entrySet()) {
			SkinEntry current = byName.get(preview.getKey());
			if (current == null || current.lastModifiedMillis() != preview.getValue().lastModifiedMillis()) {
				this.textureLoader.releaseTexture(preview.getValue().textureId());
				toEvict.add(preview.getKey());
			}
		}
		toEvict.forEach(this.previewTextures::remove);

		// Verify active configured skin still exists
		ModConfig cfg = configManager.getConfig();
		if (cfg.isSkinOverrideEnabled() && !cfg.getSelectedSkinFile().isEmpty() && !byName.containsKey(cfg.getSelectedSkinFile())) {
			CgrknSHdSkins.LOGGER.info("Configured skin '{}' no longer exists; reverting to default player skin.", cfg.getSelectedSkinFile());
			clearActiveSkin();
		} else {
			this.activeLoadAttempted = false;
		}
	}

	public synchronized List<SkinEntry> getSkins() {
		return Collections.unmodifiableList(new ArrayList<>(this.skins));
	}

	public synchronized Optional<SkinEntry> findSkin(String fileName) {
		if (fileName == null || fileName.isBlank()) {
			return Optional.empty();
		}
		return this.skins.stream().filter(s -> s.fileName().equals(fileName)).findFirst();
	}

	public synchronized boolean applySkin(SkinEntry entry) {
		if (entry == null) {
			return false;
		}
		try {
			Identifier nextTextureId = buildActiveIdentifier(entry.fileName(), ++this.activeTextureGeneration);
			ClientAsset.Texture uploaded = this.textureLoader.uploadSkinTexture(nextTextureId, entry.path());
			if (this.activeSkinTextureId != null && !this.activeSkinTextureId.equals(nextTextureId)) {
				this.textureLoader.releaseTexture(this.activeSkinTextureId);
			}
			this.activeSkinTextureId = nextTextureId;
			this.activeBodyTexture = uploaded;
			this.loadedActiveFileName = entry.fileName();
			this.loadedActiveModifiedMillis = entry.lastModifiedMillis();
			this.activeLoadAttempted = true;
			invalidateResolvedSkinCache();

			ModConfig cfg = ConfigManager.getInstance().getConfig();
			cfg.setSelectedSkinFile(entry.fileName());
			cfg.setSkinOverrideEnabled(true);
			ConfigManager.getInstance().save();
			CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
			return true;
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to apply HD skin {}", entry.fileName(), e);
			return false;
		}
	}

	public synchronized void clearActiveSkin() {
		if (this.activeSkinTextureId != null) {
			this.textureLoader.releaseTexture(this.activeSkinTextureId);
			this.activeSkinTextureId = null;
		}
		this.activeBodyTexture = null;
		this.loadedActiveFileName = "";
		this.loadedActiveModifiedMillis = -1L;
		this.activeLoadAttempted = true;
		invalidateResolvedSkinCache();

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		cfg.setSelectedSkinFile("");
		cfg.setSkinOverrideEnabled(false);
		ConfigManager.getInstance().save();
		CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
	}

	public synchronized boolean deleteSkin(SkinEntry entry) {
		if (entry == null) {
			return false;
		}
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		if (entry.fileName().equals(cfg.getSelectedSkinFile())) {
			clearActiveSkin();
		}

		CachedPreviewTexture cachedPreview = this.previewTextures.remove(entry.fileName());
		if (cachedPreview != null) {
			this.textureLoader.releaseTexture(cachedPreview.textureId());
		}

		try {
			Files.deleteIfExists(entry.path());
			this.skins.removeIf(s -> s.fileName().equals(entry.fileName()));
			return true;
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to delete skin file {}", entry.path(), e);
			return false;
		}
	}

	public synchronized void setSlimModel(boolean slim) {
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		if (cfg.isSlimModel() != slim) {
			cfg.setSlimModel(slim);
			invalidateResolvedSkinCache();
			ConfigManager.getInstance().save();
			CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
		}
	}

	public PlayerModelType getConfiguredModelType() {
		return ConfigManager.getInstance().getConfig().isSlimModel() ? PlayerModelType.SLIM : PlayerModelType.WIDE;
	}

	/**
	 * Lazily loads a preview texture for the GUI list & 3D preview widget.
	 */
	public synchronized Optional<Identifier> getOrLoadPreviewTexture(SkinEntry entry) {
		if (entry == null) {
			return Optional.empty();
		}
		CachedPreviewTexture cached = this.previewTextures.get(entry.fileName());
		if (cached != null && cached.lastModifiedMillis() == entry.lastModifiedMillis()) {
			return Optional.of(cached.textureId());
		}
		if (cached != null) {
			this.textureLoader.releaseTexture(cached.textureId());
		}

		Identifier previewId = buildPreviewIdentifier(entry.fileName());
		try {
			this.textureLoader.uploadSkinTexture(previewId, entry.path());
			this.previewTextures.put(entry.fileName(), new CachedPreviewTexture(previewId, entry.lastModifiedMillis()));
			return Optional.of(previewId);
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.warn("Failed to load preview texture for {}", entry.fileName(), e);
			return Optional.empty();
		}
	}

	/**
	 * Releases GUI-only preview textures when the Customization Screen closes
	 * while keeping the player's active equipped HD skin in VRAM.
	 */
	public synchronized void releasePreviewTextures() {
		for (CachedPreviewTexture preview : this.previewTextures.values()) {
			this.textureLoader.releaseTexture(preview.textureId());
		}
		this.previewTextures.clear();
	}

	public PlayerSkin buildPreviewPlayerSkin(SkinEntry previewEntry, CapeEntry previewCapeEntry, boolean forceHideCape, boolean slimModel) {
		Minecraft mc = Minecraft.getInstance();
		UUID uuid = mc.getUser() != null ? mc.getUser().getProfileId() : UUID.randomUUID();
		PlayerSkin baseSkin = mc.player != null ? mc.player.getSkin() : DefaultPlayerSkin.get(uuid);
		PlayerModelType modelType = slimModel ? PlayerModelType.SLIM : PlayerModelType.WIDE;

		ClientAsset.Texture bodyAsset = baseSkin.body();
		if (previewEntry != null) {
			Optional<Identifier> previewTexture = getOrLoadPreviewTexture(previewEntry);
			if (previewTexture.isPresent()) {
				Identifier texId = previewTexture.get();
				bodyAsset = new ClientAsset.ResourceTexture(texId, texId);
			}
		}

		ClientAsset.Texture capeAsset;
		ClientAsset.Texture elytraAsset = baseSkin.elytra();
		if (forceHideCape) {
			capeAsset = null;
			elytraAsset = null;
		} else if (previewCapeEntry != null) {
			Optional<Identifier> capePreviewTex = CapeManager.getInstance().getOrRequestPreviewTexture(previewCapeEntry);
			if (capePreviewTex.isPresent()) {
				Identifier cId = capePreviewTex.get();
				capeAsset = new ClientAsset.ResourceTexture(cId, cId);
				elytraAsset = null; // Let Elytra inherit our previewed cape texture cleanly!
			} else {
				capeAsset = CosmeticRegistry.getInstance().resolveActiveCapeTexture().orElse(baseSkin.cape());
			}
		} else {
			Optional<ClientAsset.Texture> activeCustomCape = CosmeticRegistry.getInstance().resolveActiveCapeTexture();
			capeAsset = activeCustomCape.orElse(baseSkin.cape());
			if (activeCustomCape.isPresent()) {
				elytraAsset = null;
			}
		}

		return new PlayerSkin(bodyAsset, capeAsset, elytraAsset, modelType, true);
	}

	public synchronized void onCosmeticUpdated() {
		invalidateResolvedSkinCache();
	}

	public synchronized PlayerSkin resolveLocalPlayerSkin(PlayerSkin vanillaSkin) {
		if (vanillaSkin == null) {
			return null;
		}

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		ensureActiveTextureLoadedOnRenderThread(cfg);
		CapeManager.getInstance().ensureActiveCapeLoadedOnRenderThread();

		Optional<ClientAsset.Texture> customCape = CosmeticRegistry.getInstance().resolveActiveCapeTexture();
		boolean hasActiveSkin = cfg.isSkinOverrideEnabled() && this.activeBodyTexture != null;

		if (!hasActiveSkin && customCape.isEmpty()) {
			return vanillaSkin;
		}

		ClientAsset.Texture body = hasActiveSkin ? this.activeBodyTexture : vanillaSkin.body();
		ClientAsset.Texture cape = customCape.orElse(vanillaSkin.cape());
		// When a custom/official mod cape is active, clear vanillaSkin.elytra() so WingsLayer uses the equipped cape texture on Elytras too
		ClientAsset.Texture elytra = customCape.isPresent() ? null : vanillaSkin.elytra();
		PlayerModelType model = hasActiveSkin
				? (cfg.isSlimModel() ? PlayerModelType.SLIM : PlayerModelType.WIDE)
				: vanillaSkin.model();

		if (this.cachedResolvedSkin != null
				&& this.cachedVanillaBase == vanillaSkin
				&& Objects.equals(this.cachedBodyAsset, body)
				&& Objects.equals(this.cachedCapeAsset, cape)
				&& this.cachedModelType == model) {
			return this.cachedResolvedSkin;
		}

		this.cachedVanillaBase = vanillaSkin;
		this.cachedBodyAsset = body;
		this.cachedCapeAsset = cape;
		this.cachedModelType = model;
		this.cachedResolvedSkin = new PlayerSkin(body, cape, elytra, model, true);
		return this.cachedResolvedSkin;
	}

	private void ensureActiveTextureLoadedOnRenderThread(ModConfig cfg) {
		if (!cfg.isSkinOverrideEnabled() || cfg.getSelectedSkinFile().isEmpty()) {
			return;
		}
		String wantedFile = cfg.getSelectedSkinFile();
		Optional<SkinEntry> entryOpt = findSkin(wantedFile);
		if (entryOpt.isEmpty()) {
			return;
		}
		SkinEntry entry = entryOpt.get();
		if (this.activeBodyTexture != null
				&& wantedFile.equals(this.loadedActiveFileName)
				&& entry.lastModifiedMillis() == this.loadedActiveModifiedMillis) {
			return;
		}
		if (this.activeLoadAttempted && wantedFile.equals(this.loadedActiveFileName)) {
			return;
		}

		Minecraft mc = Minecraft.getInstance();
		if (!mc.isSameThread()) {
			return;
		}

		this.activeLoadAttempted = true;
		this.loadedActiveFileName = wantedFile;
		try {
			Identifier nextTextureId = buildActiveIdentifier(entry.fileName(), ++this.activeTextureGeneration);
			ClientAsset.Texture uploaded = this.textureLoader.uploadSkinTexture(nextTextureId, entry.path());
			if (this.activeSkinTextureId != null && !this.activeSkinTextureId.equals(nextTextureId)) {
				this.textureLoader.releaseTexture(this.activeSkinTextureId);
			}
			this.activeSkinTextureId = nextTextureId;
			this.activeBodyTexture = uploaded;
			this.loadedActiveModifiedMillis = entry.lastModifiedMillis();
			invalidateResolvedSkinCache();
			CgrknSHdSkins.LOGGER.info("Loaded active HD skin '{}' ({})", entry.fileName(), entry.resolutionBadge());
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to load configured HD skin '{}'", wantedFile, e);
			this.activeBodyTexture = null;
		}
	}

	private void invalidateResolvedSkinCache() {
		this.cachedResolvedSkin = null;
		this.cachedVanillaBase = null;
	}

	private static Identifier buildActiveIdentifier(String fileName, long generation) {
		CRC32 crc = new CRC32();
		crc.update(fileName.getBytes(StandardCharsets.UTF_8));
		String safeSlug = fileName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
		return CgrknSHdSkins.id("active/" + Long.toHexString(crc.getValue()) + "_" + generation + "_" + safeSlug);
	}

	private static Identifier buildPreviewIdentifier(String fileName) {
		CRC32 crc = new CRC32();
		crc.update(fileName.getBytes(StandardCharsets.UTF_8));
		String safeSlug = fileName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
		return CgrknSHdSkins.id("preview/" + Long.toHexString(crc.getValue()) + "_" + safeSlug);
	}
}
