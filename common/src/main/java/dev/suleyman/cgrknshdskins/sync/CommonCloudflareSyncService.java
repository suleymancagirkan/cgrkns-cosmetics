package dev.suleyman.cgrknshdskins.sync;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.cape.OfficialCapeCatalog;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.core.PngImageUtils;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Pure Java 21 Cloudflare Worker + R2 Cosmetic Sync Service shared across Minecraft 1.21 through 26.4.1.
 * Handles profile publishing, content-addressed PNG uploads, batch online UUID discovery,
 * and disk caching of remote HD skins, official/custom capes, and custom 3D wings.
 */
public final class CommonCloudflareSyncService {
	public static final String DEFAULT_SYNC_API_URL = "";
	private static final long RECHECK_TTL_MS = 25_000L;
	private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();

	private static final CommonCloudflareSyncService INSTANCE = new CommonCloudflareSyncService();

	private final ExecutorService ioPool = Executors.newFixedThreadPool(3, r -> {
		Thread t = new Thread(r, "cgrknscosmetics-io");
		t.setDaemon(true);
		return t;
	});

	private final HttpClient httpClient = HttpClient.newBuilder()
			.connectTimeout(Duration.ofSeconds(8))
			.followRedirects(HttpClient.Redirect.NORMAL)
			.executor(this.ioPool)
			.build();

	private final Map<UUID, SyncProfileManifest> remoteManifests = new ConcurrentHashMap<>();
	private final Map<UUID, Long> lastCheckedAtMs = new ConcurrentHashMap<>();
	private final Set<String> pendingDownloads = ConcurrentHashMap.newKeySet();
	private final AtomicBoolean batchInFlight = new AtomicBoolean(false);
	private final AtomicBoolean publishInFlight = new AtomicBoolean(false);
	private final AtomicBoolean publishQueued = new AtomicBoolean(false);

	private volatile String lastSyncStatus = "";

	public record ConnectionTestResult(boolean ok, String message) {
	}

	private CommonCloudflareSyncService() {
	}

	public static CommonCloudflareSyncService getInstance() {
		return INSTANCE;
	}

	public ExecutorService getIoPool() {
		return this.ioPool;
	}

	public String getEffectiveApiUrl() {
		String configured = ConfigManager.getInstance().getConfig().getSyncApiUrl();
		return !configured.isEmpty() ? configured : DEFAULT_SYNC_API_URL;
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
		for (SyncProfileManifest m : this.remoteManifests.values()) {
			if (m != null && m.modUser) {
				count++;
			}
		}
		return count;
	}

	public boolean isRemoteModUser(UUID uuid) {
		if (uuid == null) {
			return false;
		}
		SyncProfileManifest m = this.remoteManifests.get(uuid);
		return m != null && m.modUser;
	}

	public SyncProfileManifest getRemoteManifest(UUID uuid) {
		return uuid == null ? null : this.remoteManifests.get(uuid);
	}

	public void clearSession() {
		this.remoteManifests.clear();
		this.lastCheckedAtMs.clear();
	}

	public void resetThrottleTimers() {
		this.lastCheckedAtMs.clear();
	}

	/**
	 * Resolves the local cached PNG path for a remote player's HD skin (triggering background download if needed).
	 */
	public Path resolveRemoteSkinFileIfReady(UUID uuid) {
		SyncProfileManifest m = getRemoteManifest(uuid);
		if (m == null || m.skinHash == null || m.skinHash.length() != 64) {
			return null;
		}
		String hash = m.skinHash.toLowerCase(Locale.ROOT);
		Path target = ConfigManager.getInstance().getSyncSkinsCacheDir().resolve(hash + ".png");
		if (Files.isRegularFile(target)) {
			return target;
		}
		downloadAssetAsync("skins", hash, target);
		return null;
	}

	/**
	 * Resolves the local cached PNG path for a remote player's official or custom HD cape.
	 */
	public Path resolveRemoteCapeFileIfReady(UUID uuid) {
		SyncProfileManifest m = getRemoteManifest(uuid);
		if (m == null || m.capeType == null) {
			return null;
		}
		if ("official".equals(m.capeType) && m.officialCapeId != null && !m.officialCapeId.isBlank()) {
			for (OfficialCapeCatalog.OfficialCapeSpec spec : OfficialCapeCatalog.ALL) {
				if (spec.id().equals(m.officialCapeId)) {
					Path cachePath = ConfigManager.getInstance().getCapesCacheDir().resolve(spec.slug() + ".png");
					if (Files.isRegularFile(cachePath)) {
						return cachePath;
					}
					downloadOfficialCapeToCacheAsync(spec, cachePath);
					return null;
				}
			}
		} else if ("custom".equals(m.capeType) && m.capeHash != null && m.capeHash.length() == 64) {
			String hash = m.capeHash.toLowerCase(Locale.ROOT);
			Path target = ConfigManager.getInstance().getSyncCapesCacheDir().resolve(hash + ".png");
			if (Files.isRegularFile(target)) {
				return target;
			}
			downloadAssetAsync("capes", hash, target);
		}
		return null;
	}

	/**
	 * Resolves a remote player's WingRenderSettings (triggering custom wing download if needed).
	 */
	public WingRenderSettings resolveRemoteWingSettings(UUID uuid, java.util.function.BiConsumer<String, byte[]> customTextureRegistrar) {
		if (uuid == null || !ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return WingRenderSettings.NONE;
		}
		SyncProfileManifest m = getRemoteManifest(uuid);
		if (m == null || m.wingId == null || m.wingId.isBlank()) {
			return WingRenderSettings.NONE;
		}
		String normId = CosmeticsCore.normalizeWingId(m.wingId);
		if (normId.startsWith("preset:")) {
			return new WingRenderSettings(
					normId,
					m.wingColorRgb,
					m.wingChroma,
					m.wingScale <= 0.0F ? WingRenderSettings.DEFAULT_SCALE : m.wingScale,
					m.wingTilt
			);
		}
		if (normId.startsWith("remote:")) {
			String sha = normId.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			if (sha.length() != 64) {
				return WingRenderSettings.NONE;
			}
			Path target = ConfigManager.getInstance().getSyncWingsCacheDir().resolve(sha + ".png");
			if (Files.isRegularFile(target)) {
				if (customTextureRegistrar != null) {
					try {
						customTextureRegistrar.accept(sha, Files.readAllBytes(target));
					} catch (IOException ignored) {
						return WingRenderSettings.NONE;
					}
				}
				return new WingRenderSettings(
						normId,
						m.wingColorRgb,
						m.wingChroma,
						m.wingScale <= 0.0F ? WingRenderSettings.DEFAULT_SCALE : m.wingScale,
						m.wingTilt
				);
			}
			downloadAssetAsync("wings", sha, target);
		}
		return WingRenderSettings.NONE;
	}

	/**
	 * Resolves a remote player's floating 3D Mini-Figurine Companion settings (triggering custom doll skin download if needed).
	 */
	public CompanionRenderSettings resolveRemoteCompanionSettings(UUID uuid, java.util.function.BiConsumer<String, byte[]> customTextureRegistrar) {
		if (uuid == null || !ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled()) {
			return CompanionRenderSettings.NONE;
		}
		SyncProfileManifest m = getRemoteManifest(uuid);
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
			String sha = cid.substring("remote:".length()).trim().toLowerCase(Locale.ROOT);
			if (sha.length() != 64) {
				return CompanionRenderSettings.NONE;
			}
			Path target = ConfigManager.getInstance().getSyncCompanionsCacheDir().resolve(sha + ".png");
			if (Files.isRegularFile(target)) {
				if (customTextureRegistrar != null) {
					try {
						customTextureRegistrar.accept(sha, Files.readAllBytes(target));
					} catch (IOException ignored) {
						return CompanionRenderSettings.NONE;
					}
				}
				return new CompanionRenderSettings(cid, m.companionColorRgb, m.companionChroma, sc, side);
			}
			downloadAssetAsync("companions", sha, target);
		}
		return CompanionRenderSettings.NONE;
	}

	public void pollOnlineUuidsAsync(UUID localPlayerUuid, Collection<UUID> onlineUuids) {
		if (!isSyncActive() || onlineUuids == null || onlineUuids.isEmpty()) {
			return;
		}
		long now = System.currentTimeMillis();
		List<String> toQuery = new ArrayList<>();
		for (UUID id : onlineUuids) {
			if (id == null || id.equals(localPlayerUuid)) {
				continue;
			}
			Long last = this.lastCheckedAtMs.get(id);
			if (last == null || (now - last) >= RECHECK_TTL_MS) {
				this.lastCheckedAtMs.put(id, now);
				toQuery.add(id.toString());
				if (toQuery.size() >= 64) {
					break;
				}
			}
		}
		if (toQuery.isEmpty() || !this.batchInFlight.compareAndSet(false, true)) {
			return;
		}
		String baseUrl = getEffectiveApiUrl();
		CompletableFuture.runAsync(() -> {
			try {
				JsonObject payload = new JsonObject();
				payload.add("uuids", GSON.toJsonTree(toQuery));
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
				JsonObject profiles = root.has("profiles") && root.get("profiles").isJsonObject()
						? root.getAsJsonObject("profiles")
						: null;
				if (profiles == null) {
					return;
				}
				for (Map.Entry<String, JsonElement> e : profiles.entrySet()) {
					try {
						UUID id = UUID.fromString(e.getKey());
						SyncProfileManifest manifest = GSON.fromJson(e.getValue(), SyncProfileManifest.class);
						if (manifest != null) {
							this.remoteManifests.put(id, manifest);
						}
					} catch (IllegalArgumentException ignored) {
					}
				}
			} catch (Exception e) {
				CosmeticsCore.LOGGER.debug("Cloudflare R2 batch poll error: {}", e.getMessage());
			} finally {
				this.batchInFlight.set(false);
			}
		}, this.ioPool);
	}

	public void publishLocalProfileAsync(UUID localUuid, String localUsername, Path activeSkinFile, Path activeCustomCapeFile, Path activeCustomWingFile) {
		publishLocalProfileAsync(localUuid, localUsername, activeSkinFile, activeCustomCapeFile, activeCustomWingFile, null);
	}

	public void publishLocalProfileAsync(
			UUID localUuid,
			String localUsername,
			Path activeSkinFile,
			Path activeCustomCapeFile,
			Path activeCustomWingFile,
			Path activeCustomCompanionFile
	) {
		if (!isSyncActive() || localUuid == null) {
			return;
		}
		if (!this.publishInFlight.compareAndSet(false, true)) {
			this.publishQueued.set(true);
			return;
		}
		final String baseUrl = getEffectiveApiUrl();
		final String writeToken = ConfigManager.getInstance().getOrCreateSyncWriteToken();
		final ModConfig cfg = ConfigManager.getInstance().getConfig();
		final boolean slim = cfg.isSlimModel();
		final String selectedCapeId = cfg.getSelectedCapeId();
		final String selectedWingId = cfg.getSelectedWingId();
		final int wingColor = cfg.getWingColorRgb();
		final boolean wingChroma = cfg.isWingChroma();
		final float wingScale = cfg.getWingScale();
		final float wingTilt = cfg.getWingTilt();
		final String selectedCompanionId = cfg.getSelectedCompanionId();
		final int companionColor = cfg.getCompanionColorRgb();
		final boolean companionChroma = cfg.isCompanionChroma();
		final float companionScale = cfg.getCompanionScale();
		final String companionAnchor = cfg.getCompanionAnchorSide().serializedId();

		CompletableFuture.runAsync(() -> {
			try {
				String skinHash = "";
				if (activeSkinFile != null && Files.isRegularFile(activeSkinFile)) {
					byte[] bytes = Files.readAllBytes(activeSkinFile);
					skinHash = PngImageUtils.sha256Hex(bytes);
					uploadAssetIfMissing(baseUrl, writeToken, "skins", skinHash, bytes);
				}

				String capeType = "none";
				String officialCapeId = "";
				String capeHash = "";
				if (selectedCapeId.startsWith("official:")) {
					capeType = "official";
					officialCapeId = selectedCapeId;
				} else if (selectedCapeId.startsWith("custom:") && activeCustomCapeFile != null && Files.isRegularFile(activeCustomCapeFile)) {
					byte[] bytes = Files.readAllBytes(activeCustomCapeFile);
					capeType = "custom";
					capeHash = PngImageUtils.sha256Hex(bytes);
					uploadAssetIfMissing(baseUrl, writeToken, "capes", capeHash, bytes);
				}

				String syncWingId = "";
				if (selectedWingId.startsWith("preset:")) {
					syncWingId = selectedWingId;
				} else if (selectedWingId.startsWith("custom:") && activeCustomWingFile != null && Files.isRegularFile(activeCustomWingFile)) {
					byte[] bytes = Files.readAllBytes(activeCustomWingFile);
					String wh = PngImageUtils.sha256Hex(bytes);
					uploadAssetIfMissing(baseUrl, writeToken, "wings", wh, bytes);
					syncWingId = "remote:" + wh;
				}

				String syncCompanionId = "";
				if (selectedCompanionId.startsWith("preset:")) {
					syncCompanionId = selectedCompanionId;
				} else if (selectedCompanionId.startsWith("custom:") && activeCustomCompanionFile != null && Files.isRegularFile(activeCustomCompanionFile)) {
					byte[] bytes = Files.readAllBytes(activeCustomCompanionFile);
					String ch = PngImageUtils.sha256Hex(bytes);
					uploadAssetIfMissing(baseUrl, writeToken, "companions", ch, bytes);
					syncCompanionId = "remote:" + ch;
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
				manifest.wingColorRgb = wingColor;
				manifest.wingChroma = wingChroma;
				manifest.wingScale = wingScale;
				manifest.wingTilt = wingTilt;
				manifest.companionId = syncCompanionId;
				manifest.companionColorRgb = companionColor;
				manifest.companionChroma = companionChroma;
				manifest.companionScale = companionScale;
				manifest.companionAnchor = companionAnchor;
				manifest.updatedAt = System.currentTimeMillis();

				HttpRequest putReq = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/profiles/" + localUuid))
						.timeout(Duration.ofSeconds(10))
						.header("Content-Type", "application/json; charset=utf-8")
						.header("X-Client-Token", writeToken)
						.PUT(HttpRequest.BodyPublishers.ofString(GSON.toJson(manifest), StandardCharsets.UTF_8))
						.build();
				HttpResponse<String> resp = this.httpClient.send(putReq, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				this.lastSyncStatus = (resp.statusCode() / 100 == 2) ? "Synced" : ("Sync HTTP " + resp.statusCode());
			} catch (Exception e) {
				this.lastSyncStatus = "Sync error";
				CosmeticsCore.LOGGER.debug("Failed to publish profile to Cloudflare R2: {}", e.getMessage());
			} finally {
				this.publishInFlight.set(false);
				if (this.publishQueued.compareAndSet(true, false)) {
					publishLocalProfileAsync(localUuid, localUsername, activeSkinFile, activeCustomCapeFile, activeCustomWingFile, activeCustomCompanionFile);
				}
			}
		}, this.ioPool);
	}

	public CompletableFuture<ConnectionTestResult> testEndpointAsync(String rawUrl) {
		String trimmed = rawUrl == null ? "" : rawUrl.trim();
		while (trimmed.endsWith("/")) {
			trimmed = trimmed.substring(0, trimmed.length() - 1);
		}
		if (trimmed.isEmpty()) {
			return CompletableFuture.completedFuture(new ConnectionTestResult(false, "URL boş olamaz."));
		}
		final String target = trimmed + "/v1/health";
		return CompletableFuture.supplyAsync(() -> {
			try {
				HttpRequest req = HttpRequest.newBuilder(URI.create(target))
						.timeout(Duration.ofSeconds(6))
						.GET()
						.build();
				HttpResponse<String> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
				if (resp.statusCode() == 200 && resp.body() != null && resp.body().contains("cgrkns-cosmetics")) {
					return new ConnectionTestResult(true, "Cloudflare R2 bağlantısı başarılı!");
				}
				return new ConnectionTestResult(false, "HTTP " + resp.statusCode());
			} catch (Exception e) {
				return new ConnectionTestResult(false, "Bağlantı hatası: " + e.getMessage());
			}
		}, this.ioPool);
	}

	public void downloadOfficialCapeToCacheAsync(OfficialCapeCatalog.OfficialCapeSpec spec, Path target) {
		if (spec == null || target == null || Files.isRegularFile(target)) {
			return;
		}
		String key = "official:" + spec.slug();
		if (!this.pendingDownloads.add(key)) {
			return;
		}
		CompletableFuture.runAsync(() -> {
			try {
				Files.createDirectories(target.getParent());
				HttpRequest req = HttpRequest.newBuilder(URI.create(spec.url()))
						.timeout(Duration.ofSeconds(10))
						.header("User-Agent", "CgrknsCosmetics/1.0")
						.GET()
						.build();
				HttpResponse<byte[]> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
				if (resp.statusCode() == 200 && PngImageUtils.validateCapeOrWingPngBytes(resp.body()).valid()) {
					Path tmp = target.resolveSibling("~" + spec.slug() + ".png");
					Files.write(tmp, resp.body());
					Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (Exception e) {
				CosmeticsCore.LOGGER.debug("Failed to download official cape {}: {}", spec.slug(), e.getMessage());
			} finally {
				this.pendingDownloads.remove(key);
			}
		}, this.ioPool);
	}

	private void downloadAssetAsync(String kind, String hash, Path target) {
		String baseUrl = getEffectiveApiUrl();
		if (baseUrl.isEmpty()) {
			return;
		}
		String key = kind + ":" + hash;
		if (!this.pendingDownloads.add(key)) {
			return;
		}
		CompletableFuture.runAsync(() -> {
			try {
				Files.createDirectories(target.getParent());
				HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/assets/" + kind + "/" + hash + ".png"))
						.timeout(Duration.ofSeconds(12))
						.GET()
						.build();
				HttpResponse<byte[]> resp = this.httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
				if (resp.statusCode() == 200) {
					boolean valid = ("skins".equals(kind) || "companions".equals(kind))
							? PngImageUtils.validateSkinPngBytes(resp.body()).valid()
							: PngImageUtils.validateCapeOrWingPngBytes(resp.body()).valid();
					if (valid) {
						Path tmp = target.resolveSibling("~" + hash + ".png");
						Files.write(tmp, resp.body());
						Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
					}
				}
			} catch (Exception ignored) {
			} finally {
				this.pendingDownloads.remove(key);
			}
		}, this.ioPool);
	}

	private void uploadAssetIfMissing(String baseUrl, String writeToken, String kind, String sha256, byte[] bytes) throws IOException, InterruptedException {
		URI uri = URI.create(baseUrl + "/v1/assets/" + kind + "/" + sha256);
		HttpRequest headReq = HttpRequest.newBuilder(uri)
				.timeout(Duration.ofSeconds(6))
				.method("HEAD", HttpRequest.BodyPublishers.noBody())
				.build();
		HttpResponse<Void> headResp = this.httpClient.send(headReq, HttpResponse.BodyHandlers.discarding());
		if (headResp.statusCode() == 200) {
			return;
		}
		HttpRequest putReq = HttpRequest.newBuilder(uri)
				.timeout(Duration.ofSeconds(20))
				.header("Content-Type", "image/png")
				.header("X-Client-Token", writeToken)
				.PUT(HttpRequest.BodyPublishers.ofByteArray(bytes))
				.build();
		this.httpClient.send(putReq, HttpResponse.BodyHandlers.discarding());
	}
}
