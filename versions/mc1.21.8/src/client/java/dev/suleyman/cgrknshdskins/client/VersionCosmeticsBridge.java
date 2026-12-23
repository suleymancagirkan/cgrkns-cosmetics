package dev.suleyman.cgrknshdskins.client;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.OfficialCapeCatalog;
import dev.suleyman.cgrknshdskins.companion.CommonCompanionMeshEngine;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.companion.CompanionStyle;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import dev.suleyman.cgrknshdskins.sync.SyncProfileManifest;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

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
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.zip.CRC32;

/**
 * Unified GPU Texture, Skin, Cape, 3D Wing, Nametag Badge, Chat Head, and Cloudflare R2 Sync
 * bridge for Minecraft 1.21.x versions.
 */
public final class VersionCosmeticsBridge {
	public static final String CHAT_HEAD_MARKER_PREFIX = "\uFEFFcgrknhead:";
	public static final ResourceLocation CREATURES_ATLAS = CgrknSHdSkins.id(CommonCompanionMeshEngine.CREATURES_ATLAS_REL_PATH);

	private static final VersionCosmeticsBridge INSTANCE = new VersionCosmeticsBridge();
	private static final ResourceLocation BADGE_FONT = CgrknSHdSkins.id("badge");
	private static final Style BADGE_STYLE = Style.EMPTY
			.withFont(BADGE_FONT)
			.withColor(ChatFormatting.WHITE)
			.withBold(false)
			.withItalic(false);

	public record WingItem(
			String id,
			String displayName,
			boolean preset,
			WingStyle style,
			ResourceLocation presetTex,
			Path customFile,
			int width,
			int height
	) {
	}

	public record CompanionItem(
			String id,
			String displayName,
			String translationKey,
			boolean preset,
			CompanionStyle style,
			int iconTileIndex,
			Path customFile,
			int width,
			int height
	) {
		public boolean isMiniMe() {
			return "preset:mini_me".equals(this.id);
		}

		public String effectiveName() {
			if (this.preset && this.translationKey != null && !this.translationKey.isEmpty()) {
				return Component.translatable(this.translationKey).getString();
			}
			return this.displayName;
		}

		public String badgeText() {
			if (isMiniMe()) {
				return Component.translatable("gui.cgrknshdskins.companions.badge.clone").getString();
			}
			if (this.preset) {
				return Component.translatable("gui.cgrknshdskins.companions.badge.animated").getString();
			}
			return this.width + "x" + this.height;
		}
	}

	private final List<SkinEntry> skins = new ArrayList<>();
	private final List<CapeEntry> officialCapes = new ArrayList<>();
	private final List<CapeEntry> customCapes = new ArrayList<>();
	private final List<WingItem> wings = new ArrayList<>();
	private final List<CompanionItem> companions = new ArrayList<>();

	private final Set<ResourceLocation> allocatedTextures = new HashSet<>();
	private final Map<String, ResourceLocation> skinTextures = new HashMap<>();
	private final Map<String, ResourceLocation> capeTextures = new HashMap<>();
	private final Map<String, ResourceLocation> wingTextures = new HashMap<>();
	private final Map<String, ResourceLocation> companionTextures = new HashMap<>();
	private final Map<String, ResourceLocation> remoteSkinTextures = new HashMap<>();
	private final Map<String, ResourceLocation> remoteCapeTextures = new HashMap<>();
	private final Map<String, ResourceLocation> remoteWingTextures = new HashMap<>();
	private final Map<String, ResourceLocation> remoteCompanionTextures = new HashMap<>();

	private long texGen = 0L;
	private int syncTickCounter = 0;

	private static final ThreadLocal<GameProfile> PENDING_CHAT_SENDER = new ThreadLocal<>();

	private VersionCosmeticsBridge() {
	}

	public static VersionCosmeticsBridge getInstance() {
		return INSTANCE;
	}

	public void initialize() {
		refreshAllCatalogs();

		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			CommonCloudflareSyncService.getInstance().resetThrottleTimers();
			publishLocalProfile();
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(() -> {
			CommonCloudflareSyncService.getInstance().clearSession();
			clearRemoteGpuTextures();
		}));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (++this.syncTickCounter >= 100) {
				this.syncTickCounter = 0;
				if (client.getConnection() != null && client.getUser() != null) {
					List<UUID> online = new ArrayList<>();
					for (PlayerInfo info : client.getConnection().getOnlinePlayers()) {
						if (info.getProfile() != null && info.getProfile().getId() != null) {
							online.add(info.getProfile().getId());
						}
					}
					CommonCloudflareSyncService.getInstance().pollOnlineUuidsAsync(client.getUser().getProfileId(), online);
				}
			}
		});
	}

	public synchronized void refreshAllCatalogs() {
		refreshSkins();
		refreshCapes();
		refreshWings();
		refreshCompanions();
	}

	public synchronized void refreshSkins() {
		this.skins.clear();
		Path dir = ConfigManager.getInstance().getSkinsDir();
		if (!Files.isDirectory(dir)) {
			return;
		}
		try (DirectoryStream<Path> ds = Files.newDirectoryStream(dir, "*.png")) {
			for (Path p : ds) {
				PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(p);
				if (h.valid()) {
					String fn = p.getFileName().toString();
					this.skins.add(new SkinEntry(fn, PngImageUtils.stripExtension(fn), p, h.width(), h.height(), Files.getLastModifiedTime(p).toMillis()));
				}
			}
		} catch (IOException ignored) {
		}
		this.skins.sort(Comparator.comparing(s -> s.displayName().toLowerCase(Locale.ROOT)));
	}

	public synchronized void refreshCapes() {
		this.officialCapes.clear();
		Path cacheDir = ConfigManager.getInstance().getCapesCacheDir();
		for (OfficialCapeCatalog.OfficialCapeSpec spec : OfficialCapeCatalog.ALL) {
			this.officialCapes.add(spec.toEntry(cacheDir));
		}

		this.customCapes.clear();
		Path customDir = ConfigManager.getInstance().getCustomCapesDir();
		if (Files.isDirectory(customDir)) {
			try (DirectoryStream<Path> ds = Files.newDirectoryStream(customDir, "*.png")) {
				for (Path p : ds) {
					PngImageUtils.HeaderResult h = PngImageUtils.validateCapeOrWingPngFile(p);
					if (h.valid()) {
						String fn = p.getFileName().toString();
						this.customCapes.add(new CapeEntry(
								CapeEntry.CUSTOM_PREFIX + fn,
								PngImageUtils.stripExtension(fn),
								h.width() + "x" + h.height(),
								false,
								"",
								p,
								h.width(),
								h.height()
						));
					}
				}
			} catch (IOException ignored) {
			}
			this.customCapes.sort(Comparator.comparing(c -> c.displayName().toLowerCase(Locale.ROOT)));
		}
	}

	public synchronized void refreshWings() {
		this.wings.clear();
		for (CommonWingMeshEngine.PresetWingSpec p : CommonWingMeshEngine.PRESETS) {
			this.wings.add(new WingItem(p.id(), p.displayName(), true, p.style(), CgrknSHdSkins.id(p.assetRelPath()), null, 64, 64));
		}
		Path customDir = ConfigManager.getInstance().getWingsCustomDirectory();
		if (Files.isDirectory(customDir)) {
			List<WingItem> customs = new ArrayList<>();
			try (DirectoryStream<Path> ds = Files.newDirectoryStream(customDir, "*.png")) {
				for (Path p : ds) {
					PngImageUtils.HeaderResult h = PngImageUtils.validateCapeOrWingPngFile(p);
					if (h.valid()) {
						String fn = p.getFileName().toString();
						customs.add(new WingItem("custom:" + fn, PngImageUtils.stripExtension(fn), false, WingStyle.PIXEL_FEATHER, null, p, h.width(), h.height()));
					}
				}
			} catch (IOException ignored) {
			}
			customs.sort(Comparator.comparing(w -> w.displayName().toLowerCase(Locale.ROOT)));
			this.wings.addAll(customs);
		}
	}

	public synchronized void refreshCompanions() {
		this.companions.clear();
		for (CommonCompanionMeshEngine.PresetCompanionSpec p : CommonCompanionMeshEngine.PRESETS) {
			this.companions.add(new CompanionItem(p.id(), p.displayName(), p.translationKey(), true, p.style(), p.iconTileIndex(), null, 64, 64));
		}
		Path customDir = ConfigManager.getInstance().getCompanionsCustomDirectory();
		if (Files.isDirectory(customDir)) {
			List<CompanionItem> customs = new ArrayList<>();
			try (DirectoryStream<Path> ds = Files.newDirectoryStream(customDir, "*.png")) {
				for (Path p : ds) {
					PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(p);
					if (h.valid()) {
						String fn = p.getFileName().toString();
						customs.add(new CompanionItem("custom:" + fn, PngImageUtils.stripExtension(fn), "", false, CompanionStyle.MINI_PLAYER, -1, p, h.width(), h.height()));
					}
				}
			} catch (IOException ignored) {
			}
			customs.sort(Comparator.comparing(c -> c.displayName().toLowerCase(Locale.ROOT)));
			this.companions.addAll(customs);
		}
	}

	public synchronized List<SkinEntry> getSkins() {
		return Collections.unmodifiableList(new ArrayList<>(this.skins));
	}

	public synchronized List<CapeEntry> getAllCapes() {
		List<CapeEntry> all = new ArrayList<>(this.officialCapes.size() + this.customCapes.size());
		all.addAll(this.officialCapes);
		all.addAll(this.customCapes);
		return all;
	}

	public synchronized List<WingItem> getWings() {
		return Collections.unmodifiableList(new ArrayList<>(this.wings));
	}

	public synchronized List<CompanionItem> getCompanions() {
		return Collections.unmodifiableList(new ArrayList<>(this.companions));
	}

	public Optional<SkinEntry> findSkin(String fileName) {
		if (fileName == null || fileName.isBlank()) return Optional.empty();
		for (SkinEntry s : getSkins()) {
			if (s.fileName().equals(fileName)) return Optional.of(s);
		}
		return Optional.empty();
	}

	public Optional<CapeEntry> findCape(String id) {
		if (id == null || id.isBlank()) return Optional.empty();
		for (CapeEntry c : getAllCapes()) {
			if (c.id().equals(id)) return Optional.of(c);
		}
		return Optional.empty();
	}

	public Optional<WingItem> findWing(String id) {
		String norm = CosmeticsCore.normalizeWingId(id);
		if (norm.isEmpty()) return Optional.empty();
		for (WingItem w : getWings()) {
			if (w.id().equals(norm)) return Optional.of(w);
		}
		return Optional.empty();
	}

	public Optional<CompanionItem> findCompanion(String id) {
		if (id == null || id.isBlank()) return Optional.empty();
		String trimmed = id.trim();
		for (CompanionItem c : getCompanions()) {
			if (c.id().equals(trimmed)) return Optional.of(c);
		}
		return Optional.empty();
	}

	// =========================================================================
	// GPU Texture Resolution (Skins, Capes, Wings)
	// =========================================================================

	public synchronized ResourceLocation getOrUploadSkinTexture(SkinEntry entry) {
		if (entry == null || !Files.isRegularFile(entry.path())) return null;
		String key = entry.fileName() + ":" + entry.lastModifiedMillis();
		ResourceLocation cached = this.skinTextures.get(key);
		if (cached != null) return cached;

		try (InputStream in = Files.newInputStream(entry.path())) {
			NativeImage img = NativeImage.read(in);
			stripAlphaOnSolidSkinZones(img);
			ResourceLocation id = registerDynamicTexture("skins/local_" + crcHex(key), img);
			this.skinTextures.put(key, id);
			return id;
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to load HD skin {}", entry.fileName(), e);
			return null;
		}
	}

	public synchronized ResourceLocation getOrRequestCapeTexture(CapeEntry entry) {
		if (entry == null) return null;
		ResourceLocation cached = this.capeTextures.get(entry.id());
		if (cached != null) return cached;

		if (entry.localFile() != null && Files.isRegularFile(entry.localFile())) {
			try {
				byte[] norm = PngImageUtils.normalizeCapeTo2x1PngBytes(entry.localFile());
				NativeImage img = NativeImage.read(norm);
				ResourceLocation id = registerDynamicTexture("capes/local_" + crcHex(entry.id()), img);
				this.capeTextures.put(entry.id(), id);
				return id;
			} catch (Exception e) {
				CgrknSHdSkins.LOGGER.debug("Failed to upload cape {}", entry.id(), e);
				return null;
			}
		}

		if (entry.official()) {
			for (OfficialCapeCatalog.OfficialCapeSpec spec : OfficialCapeCatalog.ALL) {
				if (spec.id().equals(entry.id())) {
					CommonCloudflareSyncService.getInstance().downloadOfficialCapeToCacheAsync(spec, entry.localFile());
					break;
				}
			}
		}
		return null;
	}

	public synchronized ResourceLocation resolveWingTexture(String wingId) {
		String norm = CosmeticsCore.normalizeWingId(wingId);
		if (norm.isEmpty()) return null;
		CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(norm);
		if (preset != null) {
			return CgrknSHdSkins.id(preset.assetRelPath());
		}
		if (norm.startsWith("remote:")) {
			String sha = norm.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			return this.remoteWingTextures.get(sha);
		}
		if (norm.startsWith("custom:")) {
			ResourceLocation cached = this.wingTextures.get(norm);
			if (cached != null) return cached;
			Optional<WingItem> item = findWing(norm);
			if (item.isPresent() && item.get().customFile() != null && Files.isRegularFile(item.get().customFile())) {
				try {
					byte[] bytes = Files.readAllBytes(item.get().customFile());
					CommonWingMeshEngine.registerCustomSpriteBytes(norm, bytes);
					NativeImage img = NativeImage.read(bytes);
					ResourceLocation id = registerDynamicTexture("wings/custom_" + crcHex(norm), img);
					this.wingTextures.put(norm, id);
					return id;
				} catch (Exception ignored) {
				}
			}
		}
		return null;
	}

	public WingStyle resolveWingStyle(String wingId) {
		CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(wingId);
		return preset != null ? preset.style() : WingStyle.PIXEL_FEATHER;
	}

	public String resolveWingPresetAssetPath(String wingId) {
		CommonWingMeshEngine.PresetWingSpec preset = CommonWingMeshEngine.findPreset(wingId);
		return preset != null ? preset.assetRelPath() : null;
	}

	public synchronized ResourceLocation resolveCompanionDollSkinTexture(String companionId, ResourceLocation fallbackPlayerSkin) {
		if (companionId == null || companionId.isBlank() || "preset:mini_me".equals(companionId)) {
			return fallbackPlayerSkin;
		}
		if (companionId.startsWith("remote:")) {
			String sha = companionId.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			ResourceLocation rem = this.remoteCompanionTextures.get(sha);
			return rem != null ? rem : fallbackPlayerSkin;
		}
		if (companionId.startsWith("custom:")) {
			ResourceLocation cached = this.companionTextures.get(companionId);
			if (cached != null) return cached;
			Optional<CompanionItem> item = findCompanion(companionId);
			if (item.isPresent() && item.get().customFile() != null && Files.isRegularFile(item.get().customFile())) {
				try (InputStream in = Files.newInputStream(item.get().customFile())) {
					NativeImage img = NativeImage.read(in);
					stripAlphaOnSolidSkinZones(img);
					ResourceLocation id = registerDynamicTexture("companions/custom_" + crcHex(companionId), img);
					this.companionTextures.put(companionId, id);
					return id;
				} catch (Exception ignored) {
				}
			}
		}
		return fallbackPlayerSkin;
	}

	public PlayerSkin resolvePlayerSkin(UUID playerUuid, PlayerSkin vanilla) {
		if (playerUuid == null || vanilla == null) {
			return vanilla;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && isLocalPlayer(mc, playerUuid)) {
			ModConfig cfg = ConfigManager.getInstance().getConfig();
			ResourceLocation bodyTex = vanilla.texture();
			PlayerSkin.Model model = vanilla.model();

			if (cfg.isSkinOverrideEnabled()) {
				Optional<SkinEntry> sOpt = findSkin(cfg.getSelectedSkinFile());
				if (sOpt.isPresent()) {
					ResourceLocation up = getOrUploadSkinTexture(sOpt.get());
					if (up != null) {
						bodyTex = up;
						model = cfg.isSlimModel() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
					}
				}
			}

			ResourceLocation capeTex = vanilla.capeTexture();
			ResourceLocation elytraTex = vanilla.elytraTexture();
			if (!cfg.getSelectedCapeId().isEmpty()) {
				Optional<CapeEntry> cOpt = findCape(cfg.getSelectedCapeId());
				if (cOpt.isPresent()) {
					ResourceLocation cUp = getOrRequestCapeTexture(cOpt.get());
					if (cUp != null) {
						capeTex = cUp;
						elytraTex = cUp;
					}
				}
			}

			if (bodyTex == vanilla.texture() && capeTex == vanilla.capeTexture() && model == vanilla.model()) {
				return vanilla;
			}
			return new PlayerSkin(bodyTex, vanilla.textureUrl(), capeTex, elytraTex, model, true);
		}

		// Remote Cloudflare R2 Synced Player
		if (!ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return vanilla;
		}
		CommonCloudflareSyncService sync = CommonCloudflareSyncService.getInstance();
		SyncProfileManifest m = sync.getRemoteManifest(playerUuid);
		if (m == null) {
			return vanilla;
		}

		ResourceLocation bodyTex = vanilla.texture();
		PlayerSkin.Model model = vanilla.model();
		Path remoteSkinFile = sync.resolveRemoteSkinFileIfReady(playerUuid);
		if (remoteSkinFile != null && mc != null && mc.isSameThread()) {
			String key = remoteSkinFile.getFileName().toString();
			ResourceLocation rTex = this.remoteSkinTextures.get(key);
			if (rTex == null) {
				try (InputStream in = Files.newInputStream(remoteSkinFile)) {
					NativeImage img = NativeImage.read(in);
					stripAlphaOnSolidSkinZones(img);
					rTex = registerDynamicTexture("skins/remote_" + crcHex(key), img);
					this.remoteSkinTextures.put(key, rTex);
				} catch (Exception ignored) {
				}
			}
			if (rTex != null) {
				bodyTex = rTex;
				model = m.slimModel ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
			}
		}

		ResourceLocation capeTex = vanilla.capeTexture();
		ResourceLocation elytraTex = vanilla.elytraTexture();
		Path remoteCapeFile = sync.resolveRemoteCapeFileIfReady(playerUuid);
		if (remoteCapeFile != null && mc != null && mc.isSameThread()) {
			String key = remoteCapeFile.getFileName().toString();
			ResourceLocation cTex = this.remoteCapeTextures.get(key);
			if (cTex == null) {
				try {
					byte[] norm = PngImageUtils.normalizeCapeTo2x1PngBytes(remoteCapeFile);
					NativeImage img = NativeImage.read(norm);
					cTex = registerDynamicTexture("capes/remote_" + crcHex(key), img);
					this.remoteCapeTextures.put(key, cTex);
				} catch (Exception ignored) {
				}
			}
			if (cTex != null) {
				capeTex = cTex;
				elytraTex = cTex;
			}
		}

		if (bodyTex == vanilla.texture() && capeTex == vanilla.capeTexture() && model == vanilla.model()) {
			return vanilla;
		}
		return new PlayerSkin(bodyTex, vanilla.textureUrl(), capeTex, elytraTex, model, true);
	}

	public WingRenderSettings resolvePlayerWingSettings(UUID playerUuid) {
		if (playerUuid == null) return WingRenderSettings.NONE;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && isLocalPlayer(mc, playerUuid)) {
			return ConfigManager.getInstance().getConfig().buildLocalWingSettings();
		}
		return CommonCloudflareSyncService.getInstance().resolveRemoteWingSettings(playerUuid, (sha, bytes) -> {
			if (mc != null && mc.isSameThread() && !this.remoteWingTextures.containsKey(sha)) {
				try {
					CommonWingMeshEngine.registerCustomSpriteBytes("remote:" + sha, bytes);
					NativeImage img = NativeImage.read(bytes);
					ResourceLocation id = registerDynamicTexture("wings/remote_" + crcHex(sha), img);
					this.remoteWingTextures.put(sha, id);
				} catch (Exception ignored) {
				}
			}
		});
	}

	public CompanionRenderSettings resolvePlayerCompanionSettings(UUID playerUuid) {
		if (playerUuid == null) return CompanionRenderSettings.NONE;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && isLocalPlayer(mc, playerUuid)) {
			return ConfigManager.getInstance().getConfig().buildLocalCompanionSettings();
		}
		return CommonCloudflareSyncService.getInstance().resolveRemoteCompanionSettings(playerUuid, (sha, bytes) -> {
			if (mc != null && mc.isSameThread() && !this.remoteCompanionTextures.containsKey(sha)) {
				try {
					NativeImage img = NativeImage.read(bytes);
					stripAlphaOnSolidSkinZones(img);
					ResourceLocation id = registerDynamicTexture("companions/remote_" + crcHex(sha), img);
					this.remoteCompanionTextures.put(sha, id);
				} catch (Exception ignored) {
				}
			}
		});
	}

	public static boolean isLocalPlayer(Minecraft mc, UUID uuid) {
		if (mc == null || uuid == null) return false;
		if (mc.player != null && uuid.equals(mc.player.getUUID())) return true;
		return mc.getUser() != null && uuid.equals(mc.getUser().getProfileId());
	}

	public void publishLocalProfile() {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getUser() == null || mc.getUser().getProfileId() == null) {
			return;
		}
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		Path skinPath = cfg.isSkinOverrideEnabled()
				? findSkin(cfg.getSelectedSkinFile()).map(SkinEntry::path).orElse(null)
				: null;
		Path capePath = cfg.getSelectedCapeId().startsWith("custom:")
				? findCape(cfg.getSelectedCapeId()).map(CapeEntry::localFile).orElse(null)
				: null;
		Path wingPath = cfg.getSelectedWingId().startsWith("custom:")
				? findWing(cfg.getSelectedWingId()).map(WingItem::customFile).orElse(null)
				: null;
		Path compPath = cfg.getSelectedCompanionId().startsWith("custom:")
				? findCompanion(cfg.getSelectedCompanionId()).map(CompanionItem::customFile).orElse(null)
				: null;

		CommonCloudflareSyncService.getInstance().publishLocalProfileAsync(
				mc.getUser().getProfileId(),
				mc.getUser().getName(),
				skinPath,
				capePath,
				wingPath,
				compPath
		);
	}

	// =========================================================================
	// Import / Delete Helpers for GUI & Drag-and-Drop
	// =========================================================================

	public void pickAndImportFileAsync(Path dir, String title, java.util.function.Function<Path, String> importer, Consumer<String> onUiDone) {
		Minecraft mc = Minecraft.getInstance();
		CompletableFuture.runAsync(() -> {
			Path chosen = PngImageUtils.choosePngFileNative(dir, title);
			String msg = chosen == null ? "" : importer.apply(chosen);
			if (mc != null) {
				mc.execute(() -> onUiDone.accept(msg));
			}
		}, CommonCloudflareSyncService.getInstance().getIoPool());
	}

	public String importSkinFile(Path src) {
		PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(src);
		if (!h.valid()) return "ERR:" + h.errorMessage();
		try {
			Path dst = PngImageUtils.resolveUniqueTarget(
					ConfigManager.getInstance().getSkinsDir(),
					PngImageUtils.sanitizeFileName(src.getFileName().toString(), "skin")
			);
			Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
			refreshSkins();
			ModConfig cfg = ConfigManager.getInstance().getConfig();
			cfg.setSelectedSkinFile(dst.getFileName().toString());
			cfg.setSkinOverrideEnabled(true);
			ConfigManager.getInstance().save();
			publishLocalProfile();
			return dst.getFileName().toString();
		} catch (IOException e) {
			return "ERR:" + e.getMessage();
		}
	}

	public String importCustomCapeFile(Path src) {
		PngImageUtils.HeaderResult h = PngImageUtils.validateCapeOrWingPngFile(src);
		if (!h.valid()) return "ERR:" + h.errorMessage();
		try {
			Path dst = PngImageUtils.resolveUniqueTarget(
					ConfigManager.getInstance().getCustomCapesDir(),
					PngImageUtils.sanitizeFileName(src.getFileName().toString(), "cape")
			);
			Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
			refreshCapes();
			String id = CapeEntry.CUSTOM_PREFIX + dst.getFileName().toString();
			this.capeTextures.remove(id);
			ConfigManager.getInstance().getConfig().setSelectedCapeId(id);
			ConfigManager.getInstance().save();
			publishLocalProfile();
			return id;
		} catch (IOException e) {
			return "ERR:" + e.getMessage();
		}
	}

	public String importCustomWingFile(Path src) {
		PngImageUtils.HeaderResult h = PngImageUtils.validateCapeOrWingPngFile(src);
		if (!h.valid()) return "ERR:" + h.errorMessage();
		try {
			Path dst = PngImageUtils.resolveUniqueTarget(
					ConfigManager.getInstance().getWingsCustomDirectory(),
					PngImageUtils.sanitizeFileName(src.getFileName().toString(), "wing")
			);
			Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
			refreshWings();
			String id = "custom:" + dst.getFileName().toString();
			this.wingTextures.remove(id);
			ConfigManager.getInstance().getConfig().setSelectedWingId(id);
			ConfigManager.getInstance().save();
			publishLocalProfile();
			return id;
		} catch (IOException e) {
			return "ERR:" + e.getMessage();
		}
	}

	public String importCustomCompanionFile(Path src) {
		PngImageUtils.HeaderResult h = PngImageUtils.validateSkinPngFile(src);
		if (!h.valid()) return "ERR:" + h.errorMessage();
		try {
			Path dst = PngImageUtils.resolveUniqueTarget(
					ConfigManager.getInstance().getCompanionsCustomDirectory(),
					PngImageUtils.sanitizeFileName(src.getFileName().toString(), "mini_doll")
			);
			Files.copy(src, dst, StandardCopyOption.REPLACE_EXISTING);
			refreshCompanions();
			String id = "custom:" + dst.getFileName().toString();
			this.companionTextures.remove(id);
			ConfigManager.getInstance().getConfig().setSelectedCompanionId(id);
			ConfigManager.getInstance().save();
			publishLocalProfile();
			return id;
		} catch (IOException e) {
			return "ERR:" + e.getMessage();
		}
	}

	// =========================================================================
	// Nametag 4-Pointed Blue Star Badge & 2D Chat Heads
	// =========================================================================

	public static Component createBadgeComponent() {
		return Component.literal(CosmeticsCore.BADGE_CHAR).setStyle(BADGE_STYLE);
	}

	public static boolean shouldShowBadge(UUID uuid) {
		if (uuid == null || !ConfigManager.getInstance().getConfig().isShowModBadge()) {
			return false;
		}
		if (isLocalPlayer(Minecraft.getInstance(), uuid)) {
			return true;
		}
		return CommonCloudflareSyncService.getInstance().isRemoteModUser(uuid);
	}

	public static Component decorateNameWithBadge(UUID uuid, Component name) {
		if (name == null || !shouldShowBadge(uuid) || name.getString().contains(CosmeticsCore.BADGE_CHAR)) {
			return name;
		}
		return Component.empty().append(createBadgeComponent()).append(Component.literal(" ")).append(name);
	}

	public static void setPendingChatSender(GameProfile profile) {
		PENDING_CHAT_SENDER.set(profile);
	}

	public static void setPendingChatSenderFromBound(ChatType.Bound bound) {
		if (bound != null && bound.name() != null) {
			String raw = bound.name().getString().trim();
			GameProfile found = findOnlineProfileByName(raw);
			if (found != null) {
				PENDING_CHAT_SENDER.set(found);
			}
		}
	}

	public static void clearPendingChatSender() {
		PENDING_CHAT_SENDER.remove();
	}

	public static Component prependChatHeadMarkerIfPlayer(Component message) {
		if (message == null || !ConfigManager.getInstance().getConfig().isShowChatHeads()) {
			return message;
		}
		GameProfile sender = PENDING_CHAT_SENDER.get();
		if (sender == null) {
			sender = detectSenderFromMessage(message);
		}
		if (sender == null || sender.getId() == null) {
			return message;
		}
		Style headMarkerStyle = Style.EMPTY.withInsertion(CHAT_HEAD_MARKER_PREFIX + sender.getId());
		return Component.empty()
				.append(Component.literal("   ").setStyle(headMarkerStyle))
				.append(message);
	}

	public static UUID extractChatHeadUuid(FormattedCharSequence seq) {
		if (seq == null) return null;
		AtomicReference<String> found = new AtomicReference<>();
		seq.accept((index, style, codePoint) -> {
			if (index == 0 && style != null && style.getInsertion() != null && style.getInsertion().startsWith(CHAT_HEAD_MARKER_PREFIX)) {
				found.set(style.getInsertion().substring(CHAT_HEAD_MARKER_PREFIX.length()));
			}
			return false; // Only inspect very first character!
		});
		String uuidStr = found.get();
		if (uuidStr == null) return null;
		try {
			return UUID.fromString(uuidStr);
		} catch (IllegalArgumentException e) {
			return null;
		}
	}

	public PlayerSkin findOnlineOrLocalSkinByUuid(UUID uuid) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || uuid == null) return null;
		if (mc.getConnection() != null) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(uuid);
			if (info != null) {
				return info.getSkin(); // PlayerInfoMixin already applies our HD skin override!
			}
		}
		if (mc.player != null && uuid.equals(mc.player.getUUID())) {
			return mc.player.getSkin();
		}
		return null;
	}

	private static GameProfile detectSenderFromMessage(Component content) {
		AtomicReference<String> ins = new AtomicReference<>();
		content.visit((style, txt) -> {
			if (style != null && style.getInsertion() != null && !style.getInsertion().isBlank() && !style.getInsertion().startsWith(CHAT_HEAD_MARKER_PREFIX)) {
				ins.set(style.getInsertion().trim());
				return FormattedText.STOP_ITERATION;
			}
			return Optional.empty();
		}, content.getStyle());
		if (ins.get() != null) {
			GameProfile p = findOnlineProfileByName(ins.get());
			if (p != null) return p;
		}
		String plain = ChatFormatting.stripFormatting(content.getString());
		if (plain == null || plain.isBlank()) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getConnection() != null) {
			for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
				String n = info.getProfile().getName();
				if (n != null && !n.isEmpty() && (plain.startsWith("<" + n + ">") || plain.startsWith(n + ":") || plain.startsWith(n + " »") || plain.contains(" " + n + ":"))) {
					return info.getProfile();
				}
			}
		}
		return null;
	}

	private static GameProfile findOnlineProfileByName(String name) {
		if (name == null || name.isBlank()) return null;
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getConnection() != null) {
			for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
				if (name.equalsIgnoreCase(info.getProfile().getName())) {
					return info.getProfile();
				}
			}
		}
		if (mc != null && mc.player != null && name.equalsIgnoreCase(mc.player.getGameProfile().getName())) {
			return mc.player.getGameProfile();
		}
		return null;
	}

	private ResourceLocation registerDynamicTexture(String prefix, NativeImage image) {
		ResourceLocation id = CgrknSHdSkins.id(prefix + "_" + (++this.texGen) + ".png");
		DynamicTexture dyn = new DynamicTexture(id::toString, image);
		Minecraft.getInstance().getTextureManager().register(id, dyn);
		this.allocatedTextures.add(id);
		return id;
	}

	private synchronized void clearRemoteGpuTextures() {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.getTextureManager() != null) {
			for (ResourceLocation id : this.remoteSkinTextures.values()) mc.getTextureManager().release(id);
			for (ResourceLocation id : this.remoteCapeTextures.values()) mc.getTextureManager().release(id);
			for (ResourceLocation id : this.remoteWingTextures.values()) mc.getTextureManager().release(id);
			for (ResourceLocation id : this.remoteCompanionTextures.values()) mc.getTextureManager().release(id);
		}
		this.remoteSkinTextures.clear();
		this.remoteCapeTextures.clear();
		this.remoteWingTextures.clear();
		this.remoteCompanionTextures.clear();
	}

	private static void stripAlphaOnSolidSkinZones(NativeImage image) {
		int w = image.getWidth();
		int h = image.getHeight();
		if (w != h || w < 64) return;
		int scale = w / 64;
		forceOpaqueRect(image, 0, 0, 32 * scale, 16 * scale);
		forceOpaqueRect(image, 0, 16 * scale, 64 * scale, 32 * scale);
		forceOpaqueRect(image, 16 * scale, 48 * scale, 48 * scale, 64 * scale);
	}

	private static void forceOpaqueRect(NativeImage img, int x0, int y0, int x1, int y1) {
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
