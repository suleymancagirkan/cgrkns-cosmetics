package dev.suleyman.cgrknshdskins.sync;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeEntry;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.cape.CapeTextureProcessor;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionManager;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.skin.HdSkinTextureLoader;
import dev.suleyman.cgrknshdskins.skin.SkinEntry;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import dev.suleyman.cgrknshdskins.wing.WingPresetCatalog;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * Multiplayer cosmetic synchronization engine backed by Cloudflare Workers + R2.
 * - Uploads local HD skin & custom cape PNGs once by content SHA-256 (deduplicated)
 * - Publishes local player's lightweight manifest JSON on change & server join
 * - Batch-fetches online players' manifests and caches remote HD textures on disk & GPU
 */
public final class CloudflareSyncManager {
	/**
	 * Optional built-in production Worker URL once deployed (e.g. "https://cgrkns-cosmetics-sync.<account>.workers.dev").
	 * Overridable anytime in config.json ("syncApiUrl") or via the in-game Cloud Sync dialog.
	 */
	public static final String DEFAULT_SYNC_API_URL = "";

	private static final CloudflareSyncManager INSTANCE = new CloudflareSyncManager();
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private static final int DISCOVERY_INTERVAL_TICKS = 60; // every 3 seconds check newly joined players
	private static final long FULL_REFRESH_INTERVAL_MS = 45_000L; // every 45 seconds refresh existing online players

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(6))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.build();

	private final HdSkinTextureLoader remoteSkinLoader = new HdSkinTextureLoader();
	private final CapeTextureProcessor remoteCapeLoader = new CapeTextureProcessor();

	private final Map<UUID, RemotePlayerState> remotePlayers = new ConcurrentHashMap<>();
	private final Map<UUID, Long> lastCheckedAtMs = new ConcurrentHashMap<>();
	private final Set<String> pendingAssetDownloads = ConcurrentHashMap.newKeySet();
	private final AtomicBoolean batchFetchInFlight = new AtomicBoolean(false);
	private final AtomicBoolean publishInFlight = new AtomicBoolean(false);
	private final AtomicBoolean publishQueued = new AtomicBoolean(false);

	private int tickCounter = 0;
	private volatile String lastSyncStatus = "";

	public record ConnectionTestResult(boolean ok, String message) {
	}

	private static final class RemotePlayerState {
		volatile SyncProfileManifest manifest;
		volatile String loadedSkinHash = "";
		volatile Identifier skinTextureId;
		volatile ClientAsset.Texture skinAsset;

		volatile String loadedCapeKey = "";
		volatile Identifier capeTextureId;
		volatile ClientAsset.Texture capeAsset;

		// Zero-allocation cache for resolved PlayerSkin
		volatile PlayerSkin cachedBaseSkin;
		volatile ClientAsset.Texture cachedBody;
		volatile ClientAsset.Texture cachedCape;
		volatile PlayerModelType cachedModel;
		volatile PlayerSkin cachedResolved;
	}

	private CloudflareSyncManager() {
	}

	public static CloudflareSyncManager getInstance() {
		return INSTANCE;
	}

	public void initialize() {
		ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
			this.lastCheckedAtMs.clear();
			publishLocalCosmeticsAsync();
		});

		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			client.execute(this::clearRemoteSessionState);
		});

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			this.tickCounter++;
			if (this.tickCounter >= DISCOVERY_INTERVAL_TICKS) {
				this.tickCounter = 0;
				pollOnlinePlayersIfNeeded(client);
			}
		});
	}

	public String getEffectiveApiUrl() {
		String configured = ConfigManager.getInstance().getConfig().getSyncApiUrl();
		if (!configured.isEmpty()) {
			return configured;
		}
		return DEFAULT_SYNC_API_URL;
	}

	public boolean isSyncActive() {
		return ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()
				&& !getEffectiveApiUrl().isEmpty();
	}

	public String getLastSyncStatus() {
		return this.lastSyncStatus;
	}

	public int getSyncedModUsersOnlineCount() {
		int count = 0;
		for (RemotePlayerState state : this.remotePlayers.values()) {
			if (state.manifest != null && state.manifest.modUser) {
				count++;
			}
		}
		return count;
	}

	public boolean isRemoteModUser(UUID uuid) {
		if (uuid == null) {
			return false;
		}
		RemotePlayerState state = this.remotePlayers.get(uuid);
		return state != null && state.manifest != null && state.manifest.modUser;
	}

	public void notifyLocalCosmeticsChanged() {
		publishLocalCosmeticsAsync();
	}

	public WingRenderSettings getRemoteWingSettings(UUID uuid) {
		String resolvedId = getRemoteWingId(uuid);
		if (resolvedId.isEmpty()) {
			return WingRenderSettings.NONE;
		}
		RemotePlayerState state = this.remotePlayers.get(uuid);
		SyncProfileManifest m = state != null ? state.manifest : null;
		if (m == null) {
			return WingRenderSettings.NONE;
		}
		return new WingRenderSettings(
				resolvedId,
				m.wingColorRgb,
				m.wingChroma,
				m.wingScale <= 0.0F ? WingRenderSettings.DEFAULT_SCALE : m.wingScale,
				m.wingTilt
		);
	}

	public String getRemoteWingId(UUID uuid) {
		if (uuid == null || !ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return "";
		}
		RemotePlayerState state = this.remotePlayers.get(uuid);
		if (state == null || state.manifest == null || state.manifest.wingId == null) {
			return "";
		}
		String wingId = WingPresetCatalog.normalizeWingId(state.manifest.wingId.trim());
		if (wingId.isEmpty()) {
			return "";
		}
		if (wingId.startsWith("preset:")) {
			return wingId;
		}
		if (wingId.startsWith("remote:")) {
			String sha = wingId.substring("remote:".length()).trim().toLowerCase(java.util.Locale.ROOT);
			if (sha.length() != 64) {
				return "";
			}
			if (WingManager.getInstance().resolveWingTexture(wingId) != null) {
				return wingId;
			}
			Path cachedWing = ConfigManager.getInstance().getSyncWingsCacheDir().resolve(sha + ".png");
			if (Files.isRegularFile(cachedWing)) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.isSameThread()) {
					try {
						WingManager.getInstance().registerRemoteWingTexture(sha, Files.readAllBytes(cachedWing));
						return wingId;
					} catch (IOException ignored) {
					}
				}
			} else {
				downloadRemoteAssetAsync("wings", sha, cachedWing);
			}
		}
		return "";
	}

	public CompanionRenderSettings getRemoteCompanionSettings(UUID uuid) {
		if (uuid == null || !ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return CompanionRenderSettings.NONE;
		}
		RemotePlayerState state = this.remotePlayers.get(uuid);
		SyncProfileManifest m = state != null ? state.manifest : null;
		if (m == null || m.companionId == null || m.companionId.isBlank()) {
			return CompanionRenderSettings.NONE;
		}
		String cid = m.companionId.trim();
		CompanionAnchorSide side = CompanionAnchorSide.fromId(m.companionAnchor);
		float sc = m.companionScale <= 0.0F ? CompanionRenderSettings.DEFAULT_SCALE : m.companionScale;
		if (cid.startsWith("preset:")) {
			return new CompanionRenderSettings(cid, m.companionColorRgb, m.companionChroma, sc, side);
		}
		if (cid.startsWith("remote:")) {
			String sha = cid.substring("remote:".length()).trim().toLowerCase(java.util.Locale.ROOT);
			if (sha.length() != 64) {
				return CompanionRenderSettings.NONE;
			}
			Path cached = ConfigManager.getInstance().getSyncCompanionsCacheDir().resolve(sha + ".png");
			if (Files.isRegularFile(cached)) {
				Minecraft mc = Minecraft.getInstance();
				if (mc != null && mc.isSameThread()) {
					try {
						CompanionManager.getInstance().registerRemoteCompanionTexture(sha, Files.readAllBytes(cached));
						return new CompanionRenderSettings(cid, m.companionColorRgb, m.companionChroma, sc, side);
					} catch (IOException ignored) {
					}
				}
			} else {
				downloadRemoteAssetAsync("companions", sha, cached);
			}
		}
		return CompanionRenderSettings.NONE;
	}

	/**
	 * Resolves a remote player's synced HD skin, Classic/Slim arm model, and official/custom HD cape.
	 */
	public PlayerSkin resolveRemotePlayerSkin(UUID playerUuid, PlayerSkin vanillaSkin) {
		if (playerUuid == null || vanillaSkin == null || !ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return vanillaSkin;
		}
		RemotePlayerState state = this.remotePlayers.get(playerUuid);
		if (state == null || state.manifest == null) {
			return vanillaSkin;
		}

		ensureRemoteTexturesReady(playerUuid, state);

		ClientAsset.Texture body = state.skinAsset != null ? state.skinAsset : vanillaSkin.body();
		ClientAsset.Texture cape = state.capeAsset != null ? state.capeAsset : vanillaSkin.cape();
		ClientAsset.Texture elytra = state.capeAsset != null ? null : vanillaSkin.elytra();
		PlayerModelType model = state.skinAsset != null
				? (state.manifest.slimModel ? PlayerModelType.SLIM : PlayerModelType.WIDE)
				: vanillaSkin.model();

		if (body == vanillaSkin.body() && cape == vanillaSkin.cape() && model == vanillaSkin.model()) {
			return vanillaSkin;
		}

		if (state.cachedResolved != null
				&& state.cachedBaseSkin == vanillaSkin
				&& Objects.equals(state.cachedBody, body)
				&& Objects.equals(state.cachedCape, cape)
				&& state.cachedModel == model) {
			return state.cachedResolved;
		}

		PlayerSkin resolved = new PlayerSkin(body, cape, elytra, model, true);
		state.cachedBaseSkin = vanillaSkin;
		state.cachedBody = body;
		state.cachedCape = cape;
		state.cachedModel = model;
		state.cachedResolved = resolved;
		return resolved;
	}

	/**
	 * Uploads any changed local HD skin / custom cape PNG to Cloudflare R2 and publishes the player's manifest.
	 */
	public void publishLocalCosmeticsAsync() {
		if (!isSyncActive()) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getUser() == null || mc.getUser().getProfileId() == null) {
			return;
		}

		if (!this.publishInFlight.compareAndSet(false, true)) {
			this.publishQueued.set(true);
			return;
		}

		final String baseUrl = getEffectiveApiUrl();
		final UUID localUuid = mc.getUser().getProfileId();
		final String localUsername = mc.getUser().getName();
		final String writeToken = ConfigManager.getInstance().getOrCreateSyncWriteToken();

		final ModConfig cfg = ConfigManager.getInstance().getConfig();
		final boolean slim = cfg.isSlimModel();
		final Optional<SkinEntry> activeSkinOpt = cfg.isSkinOverrideEnabled()
				? HdSkinManager.getInstance().findSkin(cfg.getSelectedSkinFile())
				: Optional.empty();
		final Optional<CapeEntry> activeCapeOpt = CapeManager.getInstance().findCape(cfg.getSelectedCapeId());

		CompletableFuture.runAsync(() -> {
			try {
				String skinHash = "";
				if (activeSkinOpt.isPresent() && Files.isRegularFile(activeSkinOpt.get().path())) {
					byte[] skinBytes = Files.readAllBytes(activeSkinOpt.get().path());
					skinHash = sha256Hex(skinBytes);
					uploadAssetIfMissing(baseUrl, writeToken, "skins", skinHash, skinBytes);
				}

				String capeType = "none";
				String officialCapeId = "";
				String capeHash = "";
				if (activeCapeOpt.isPresent()) {
					CapeEntry cape = activeCapeOpt.get();
					if (cape.official()) {
						capeType = "official";
						officialCapeId = cape.id();
					} else if (Files.isRegularFile(cape.localFile())) {
						byte[] capeBytes = Files.readAllBytes(cape.localFile());
						capeType = "custom";
						capeHash = sha256Hex(capeBytes);
						uploadAssetIfMissing(baseUrl, writeToken, "capes", capeHash, capeBytes);
					}
				}

				String syncWingId = "";
				String selectedWingId = WingManager.getInstance().getSelectedWingId();
				if (selectedWingId.startsWith("preset:")) {
					syncWingId = selectedWingId;
				} else if (selectedWingId.startsWith("custom:")) {
					byte[] wingBytes = WingManager.getInstance().readSelectedCustomWingBytes();
					if (wingBytes != null && wingBytes.length >= 24) {
						String wingHash = sha256Hex(wingBytes);
						uploadAssetIfMissing(baseUrl, writeToken, "wings", wingHash, wingBytes);
						syncWingId = "remote:" + wingHash;
					}
				}

				String syncCompanionId = "";
				String selectedCompId = cfg.getSelectedCompanionId();
				if (selectedCompId.startsWith("preset:")) {
					syncCompanionId = selectedCompId;
				} else if (selectedCompId.startsWith("custom:")) {
					byte[] compBytes = CompanionManager.getInstance().readSelectedCustomCompanionBytes();
					if (compBytes != null && compBytes.length >= 24) {
						String compHash = sha256Hex(compBytes);
						uploadAssetIfMissing(baseUrl, writeToken, "companions", compHash, compBytes);
						syncCompanionId = "remote:" + compHash;
					}
				}

				SyncProfileManifest manifest = new SyncProfileManifest();
				manifest.uuid = localUuid.toString();
				manifest.username = localUsername == null ? "" : localUsername;
				manifest.modUser = true;
				manifest.slimModel = slim;
				manifest.skinHash = skinHash;
				manifest.capeType = capeType;
				manifest.officialCapeId = officialCapeId;
				manifest.capeHash = capeHash;
				manifest.wingId = syncWingId;
				manifest.wingColorRgb = cfg.getWingColorRgb();
				manifest.wingChroma = cfg.isWingChroma();
				manifest.wingScale = cfg.getWingScale();
				manifest.wingTilt = cfg.getWingTilt();
				manifest.companionId = syncCompanionId;
				manifest.companionColorRgb = cfg.getCompanionColorRgb();
				manifest.companionChroma = cfg.isCompanionChroma();
				manifest.companionScale = cfg.getCompanionScale();
				manifest.companionAnchor = cfg.getCompanionAnchorSide().serializedId();
				manifest.updatedAt = System.currentTimeMillis();

				HttpRequest putProfile = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/profiles/" + localUuid))
						.timeout(Duration.ofSeconds(10))
						.header("Content-Type", "application/json; charset=utf-8")
						.header("X-Client-Token", writeToken)
						.PUT(HttpRequest.BodyPublishers.ofString(GSON.toJson(manifest), StandardCharsets.UTF_8))
						.build();

				HttpResponse<String> resp = this.httpClient.send(putProfile, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (resp.statusCode() / 100 == 2) {
					this.lastSyncStatus = "Synced";
				} else {
					this.lastSyncStatus = "Sync HTTP " + resp.statusCode();
					CgrknSHdSkins.LOGGER.warn("Cloudflare R2 profile sync returned HTTP {}: {}", resp.statusCode(), resp.body());
				}
			} catch (Exception e) {
				this.lastSyncStatus = "Sync error";
				CgrknSHdSkins.LOGGER.warn("Failed to publish local cosmetics to Cloudflare R2", e);
			} finally {
				this.publishInFlight.set(false);
				if (this.publishQueued.compareAndSet(true, false)) {
					publishLocalCosmeticsAsync();
				}
			}
		}, Util.nonCriticalIoPool());
	}

	public void forceRefreshOnlinePlayers() {
		this.lastCheckedAtMs.clear();
		Minecraft mc = Minecraft.getInstance();
		if (mc != null) {
			pollOnlinePlayersIfNeeded(mc);
		}
	}

	public void testConnectionAsync(String candidateUrl, Consumer<ConnectionTestResult> callback) {
		Minecraft mc = Minecraft.getInstance();
		String cleaned = candidateUrl == null ? "" : candidateUrl.trim();
		while (cleaned.endsWith("/")) {
			cleaned = cleaned.substring(0, cleaned.length() - 1);
		}
		if (cleaned.isEmpty()) {
			if (mc != null) {
				mc.execute(() -> callback.accept(new ConnectionTestResult(false, "Enter a Cloudflare Worker URL first.")));
			}
			return;
		}

		final String targetUrl = cleaned;
		CompletableFuture.runAsync(() -> {
			try {
				HttpRequest req = HttpRequest.newBuilder(URI.create(targetUrl + "/v1/health"))
						.timeout(Duration.ofSeconds(6))
						.GET()
						.build();
				HttpResponse<String> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (resp.statusCode() / 100 == 2) {
					if (mc != null) {
						mc.execute(() -> callback.accept(new ConnectionTestResult(true, "Connected to Cloudflare R2 Worker!")));
					}
				} else {
					if (mc != null) {
						mc.execute(() -> callback.accept(new ConnectionTestResult(false, "Worker returned HTTP " + resp.statusCode())));
					}
				}
			} catch (Exception e) {
				if (mc != null) {
					mc.execute(() -> callback.accept(new ConnectionTestResult(false, "Connection failed: " + e.getMessage())));
				}
			}
		}, Util.nonCriticalIoPool());
	}

	private void uploadAssetIfMissing(String baseUrl, String writeToken, String kind, String sha256, byte[] pngBytes) throws IOException, InterruptedException {
		URI assetUri = URI.create(baseUrl + "/v1/assets/" + kind + "/" + sha256);
		HttpRequest headReq = HttpRequest.newBuilder(assetUri)
				.timeout(Duration.ofSeconds(6))
				.method("HEAD", HttpRequest.BodyPublishers.noBody())
				.build();
		HttpResponse<Void> headResp = this.httpClient.send(headReq, HttpResponse.BodyHandlers.discarding());
		if (headResp.statusCode() == 200) {
			return; // Already deduplicated in Cloudflare R2!
		}

		HttpRequest putReq = HttpRequest.newBuilder(assetUri)
				.timeout(Duration.ofSeconds(20))
				.header("Content-Type", "image/png")
				.header("X-Client-Token", writeToken)
				.PUT(HttpRequest.BodyPublishers.ofByteArray(pngBytes))
				.build();
		HttpResponse<String> putResp = this.httpClient.send(putReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
		if (putResp.statusCode() / 100 != 2) {
			throw new IOException("Asset upload HTTP " + putResp.statusCode() + ": " + putResp.body());
		}
	}

	private void pollOnlinePlayersIfNeeded(Minecraft mc) {
		if (!isSyncActive()) {
			return;
		}
		ClientPacketListener conn = mc.getConnection();
		if (conn == null || conn.getOnlinePlayers().isEmpty()) {
			return;
		}
		if (this.batchFetchInFlight.get()) {
			return;
		}

		long now = System.currentTimeMillis();
		List<String> toQuery = new ArrayList<>();
		for (PlayerInfo info : conn.getOnlinePlayers()) {
			if (info.getProfile() == null || info.getProfile().id() == null) {
				continue;
			}
			UUID uuid = info.getProfile().id();
			if (mc.isLocalPlayer(uuid)) {
				continue;
			}
			Long lastCheck = this.lastCheckedAtMs.get(uuid);
			if (lastCheck == null || (now - lastCheck) >= FULL_REFRESH_INTERVAL_MS) {
				toQuery.add(uuid.toString());
				this.lastCheckedAtMs.put(uuid, now);
				if (toQuery.size() >= 64) {
					break;
				}
			}
		}

		if (toQuery.isEmpty() || !this.batchFetchInFlight.compareAndSet(false, true)) {
			return;
		}

		final String baseUrl = getEffectiveApiUrl();
		JsonObject payload = new JsonObject();
		payload.add("uuids", GSON.toJsonTree(toQuery));

		CompletableFuture.runAsync(() -> {
			try {
				HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/profiles/batch"))
						.timeout(Duration.ofSeconds(8))
						.header("Content-Type", "application/json; charset=utf-8")
						.POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(payload), StandardCharsets.UTF_8))
						.build();
				HttpResponse<String> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (resp.statusCode() / 100 != 2) {
					return;
				}

				JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
				JsonObject profilesObj = root.has("profiles") && root.get("profiles").isJsonObject()
						? root.getAsJsonObject("profiles")
						: null;
				if (profilesObj == null) {
					return;
				}

				for (Map.Entry<String, JsonElement> entry : profilesObj.entrySet()) {
					try {
						UUID uuid = UUID.fromString(entry.getKey());
						SyncProfileManifest manifest = GSON.fromJson(entry.getValue(), SyncProfileManifest.class);
						if (manifest != null) {
							RemotePlayerState state = this.remotePlayers.computeIfAbsent(uuid, k -> new RemotePlayerState());
							state.manifest = manifest;
							state.cachedResolved = null;
						}
					} catch (IllegalArgumentException ignored) {
					}
				}
			} catch (Exception e) {
				CgrknSHdSkins.LOGGER.debug("Cloudflare R2 batch profile poll error: {}", e.getMessage());
			} finally {
				this.batchFetchInFlight.set(false);
			}
		}, Util.nonCriticalIoPool());
	}

	private void ensureRemoteTexturesReady(UUID uuid, RemotePlayerState state) {
		SyncProfileManifest m = state.manifest;
		if (m == null) {
			return;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return;
		}

		// 1) Remote HD Skin
		String wantedSkinHash = m.skinHash == null ? "" : m.skinHash;
		if (wantedSkinHash.isEmpty()) {
			if (state.skinTextureId != null && mc.isSameThread()) {
				this.remoteSkinLoader.releaseTexture(state.skinTextureId);
				state.skinTextureId = null;
				state.skinAsset = null;
				state.loadedSkinHash = "";
				state.cachedResolved = null;
			}
		} else if (!wantedSkinHash.equals(state.loadedSkinHash)) {
			Path cachedSkin = ConfigManager.getInstance().getSyncSkinsCacheDir().resolve(wantedSkinHash + ".png");
			if (Files.isRegularFile(cachedSkin)) {
				if (mc.isSameThread()) {
					Identifier texId = CgrknSHdSkins.id("remote_skin/" + uuid.toString().replace("-", "") + "_" + wantedSkinHash.substring(0, 12));
					try {
						ClientAsset.Texture uploaded = this.remoteSkinLoader.uploadSkinTexture(texId, cachedSkin);
						if (state.skinTextureId != null && !state.skinTextureId.equals(texId)) {
							this.remoteSkinLoader.releaseTexture(state.skinTextureId);
						}
						state.skinTextureId = texId;
						state.skinAsset = uploaded;
						state.loadedSkinHash = wantedSkinHash;
						state.cachedResolved = null;
					} catch (IOException e) {
						CgrknSHdSkins.LOGGER.warn("Failed to load cached remote HD skin {}", wantedSkinHash, e);
						state.loadedSkinHash = wantedSkinHash; // avoid infinite retry loop on corrupt file
					}
				}
			} else {
				downloadRemoteAssetAsync("skins", wantedSkinHash, cachedSkin);
			}
		}

		// 2) Remote Official or Custom HD Cape
		String capeType = m.capeType == null ? "none" : m.capeType;
		String wantedCapeKey = switch (capeType) {
			case "official" -> m.officialCapeId == null ? "" : m.officialCapeId;
			case "custom" -> m.capeHash == null || m.capeHash.isEmpty() ? "" : ("custom_hash:" + m.capeHash);
			default -> "";
		};

		if (wantedCapeKey.isEmpty()) {
			if (state.capeTextureId != null && mc.isSameThread()) {
				this.remoteCapeLoader.releaseTexture(state.capeTextureId);
				state.capeTextureId = null;
				state.capeAsset = null;
				state.loadedCapeKey = "";
				state.cachedResolved = null;
			}
		} else if (!wantedCapeKey.equals(state.loadedCapeKey)) {
			if ("official".equals(capeType)) {
				Optional<CapeEntry> officialEntry = CapeManager.getInstance().findCape(m.officialCapeId);
				if (officialEntry.isPresent()) {
					CapeEntry ce = officialEntry.get();
					if (Files.isRegularFile(ce.localFile())) {
						if (mc.isSameThread()) {
							uploadRemoteCapeOnMainThread(uuid, state, wantedCapeKey, ce.localFile());
						}
					} else {
						CapeManager.getInstance().getOrRequestPreviewTexture(ce);
					}
				}
			} else if ("custom".equals(capeType) && m.capeHash != null && !m.capeHash.isEmpty()) {
				Path cachedCape = ConfigManager.getInstance().getSyncCapesCacheDir().resolve(m.capeHash + ".png");
				if (Files.isRegularFile(cachedCape)) {
					if (mc.isSameThread()) {
						uploadRemoteCapeOnMainThread(uuid, state, wantedCapeKey, cachedCape);
					}
				} else {
					downloadRemoteAssetAsync("capes", m.capeHash, cachedCape);
				}
			}
		}
	}

	private void uploadRemoteCapeOnMainThread(UUID uuid, RemotePlayerState state, String capeKey, Path pngFile) {
		String slug = Integer.toHexString(capeKey.hashCode());
		Identifier texId = CgrknSHdSkins.id("remote_cape/" + uuid.toString().replace("-", "") + "_" + slug);
		try {
			ClientAsset.Texture uploaded = this.remoteCapeLoader.uploadCapeTexture(texId, pngFile);
			if (state.capeTextureId != null && !state.capeTextureId.equals(texId)) {
				this.remoteCapeLoader.releaseTexture(state.capeTextureId);
			}
			state.capeTextureId = texId;
			state.capeAsset = uploaded;
			state.loadedCapeKey = capeKey;
			state.cachedResolved = null;
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.warn("Failed to upload remote player cape {}", capeKey, e);
			state.loadedCapeKey = capeKey;
		}
	}

	private void downloadRemoteAssetAsync(String kind, String sha256, Path destination) {
		if (!isSyncActive()) {
			return;
		}
		String lockKey = kind + ":" + sha256;
		if (!this.pendingAssetDownloads.add(lockKey)) {
			return;
		}

		final String baseUrl = getEffectiveApiUrl();
		CompletableFuture.runAsync(() -> {
			try {
				Files.createDirectories(destination.getParent());
				HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/assets/" + kind + "/" + sha256))
						.timeout(Duration.ofSeconds(15))
						.GET()
						.build();
				HttpResponse<byte[]> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
				if (resp.statusCode() / 100 != 2) {
					return;
				}
				byte[] bytes = resp.body();
				String actualHash = sha256Hex(bytes);
				if (!actualHash.equalsIgnoreCase(sha256)) {
					CgrknSHdSkins.LOGGER.warn("Discarding remote {} asset with mismatched SHA-256 {}", kind, sha256);
					return;
				}
				Path tmp = destination.resolveSibling("~" + destination.getFileName().toString());
				Files.write(tmp, bytes);
				Files.move(tmp, destination, StandardCopyOption.REPLACE_EXISTING);
			} catch (Exception e) {
				CgrknSHdSkins.LOGGER.debug("Failed to download remote {} asset {}: {}", kind, sha256, e.getMessage());
			} finally {
				this.pendingAssetDownloads.remove(lockKey);
			}
		}, Util.nonCriticalIoPool());
	}

	private void clearRemoteSessionState() {
		this.remoteSkinLoader.releaseAll();
		this.remoteCapeLoader.releaseAll();
		this.remotePlayers.clear();
		this.lastCheckedAtMs.clear();
	}

	private static String sha256Hex(byte[] bytes) throws Exception {
		MessageDigest md = MessageDigest.getInstance("SHA-256");
		return HexFormat.of().formatHex(md.digest(bytes));
	}
}
