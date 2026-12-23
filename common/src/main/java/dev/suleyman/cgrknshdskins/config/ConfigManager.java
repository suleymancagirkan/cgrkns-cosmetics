package dev.suleyman.cgrknshdskins.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.suleyman.cgrknshdskins.CosmeticsCore;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.SecureRandom;
import java.util.HexFormat;

public final class ConfigManager {
	private static final ConfigManager INSTANCE = new ConfigManager();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path modConfigDir;
	private final Path skinsDir;
	private final Path customCapesDir;
	private final Path capesCacheDir;
	private final Path customWingsDir;
	private final Path customCompanionsDir;
	private final Path syncSkinsCacheDir;
	private final Path syncCapesCacheDir;
	private final Path syncWingsCacheDir;
	private final Path syncCompanionsCacheDir;
	private final Path syncTokenFile;
	private final Path configFile;
	private ModConfig config = new ModConfig();
	private String cachedWriteToken;

	private ConfigManager() {
		this.modConfigDir = FabricLoader.getInstance().getConfigDir().resolve(CosmeticsCore.MOD_ID);
		this.skinsDir = this.modConfigDir.resolve("skins");
		this.customCapesDir = this.modConfigDir.resolve("capes").resolve("custom");
		this.capesCacheDir = this.modConfigDir.resolve("capes").resolve("cache");
		this.customWingsDir = this.modConfigDir.resolve("wings").resolve("custom");
		this.customCompanionsDir = this.modConfigDir.resolve("companions").resolve("custom");
		this.syncSkinsCacheDir = this.modConfigDir.resolve("sync_cache").resolve("skins");
		this.syncCapesCacheDir = this.modConfigDir.resolve("sync_cache").resolve("capes");
		this.syncWingsCacheDir = this.modConfigDir.resolve("sync_cache").resolve("wings");
		this.syncCompanionsCacheDir = this.modConfigDir.resolve("sync_cache").resolve("companions");
		this.syncTokenFile = this.modConfigDir.resolve("sync_token.key");
		this.configFile = this.modConfigDir.resolve("config.json");
	}

	public static ConfigManager getInstance() {
		return INSTANCE;
	}

	public void initialize() {
		ensureDirectoriesExist();
		load();
	}

	public void ensureDirectoriesExist() {
		try {
			Files.createDirectories(this.modConfigDir);
			Files.createDirectories(this.skinsDir);
			Files.createDirectories(this.customCapesDir);
			Files.createDirectories(this.capesCacheDir);
			Files.createDirectories(this.customWingsDir);
			Files.createDirectories(this.customCompanionsDir);
			Files.createDirectories(this.syncSkinsCacheDir);
			Files.createDirectories(this.syncCapesCacheDir);
			Files.createDirectories(this.syncWingsCacheDir);
			Files.createDirectories(this.syncCompanionsCacheDir);
		} catch (IOException e) {
			CosmeticsCore.LOGGER.error("Failed to create config/skins/capes directories at {}", this.modConfigDir, e);
		}
	}

	public synchronized void load() {
		ensureDirectoriesExist();
		if (!Files.isRegularFile(this.configFile)) {
			this.config = new ModConfig();
			save();
			return;
		}

		try (Reader reader = Files.newBufferedReader(this.configFile, StandardCharsets.UTF_8)) {
			ModConfig loaded = GSON.fromJson(reader, ModConfig.class);
			this.config = loaded != null ? loaded : new ModConfig();
			this.config.sanitize();
		} catch (IOException | JsonParseException e) {
			CosmeticsCore.LOGGER.warn("Failed to read config file {}, falling back to defaults", this.configFile, e);
			this.config = new ModConfig();
		}
	}

	public synchronized void save() {
		ensureDirectoriesExist();
		this.config.sanitize();
		Path tempFile = this.modConfigDir.resolve("config.json.tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(tempFile, StandardCharsets.UTF_8)) {
				GSON.toJson(this.config, writer);
			}
			Files.move(tempFile, this.configFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		} catch (IOException atomicEx) {
			try {
				if (Files.exists(tempFile)) {
					Files.move(tempFile, this.configFile, StandardCopyOption.REPLACE_EXISTING);
				}
			} catch (IOException fallbackEx) {
				CosmeticsCore.LOGGER.error("Failed to save config file {}", this.configFile, fallbackEx);
			}
		}
	}

	public ModConfig getConfig() {
		return this.config;
	}

	public Path getModConfigDir() {
		return this.modConfigDir;
	}

	public Path getSkinsDir() {
		return this.skinsDir;
	}

	public Path getCustomCapesDir() {
		return this.customCapesDir;
	}

	public Path getCapesCacheDir() {
		return this.capesCacheDir;
	}

	public Path getWingsCustomDirectory() {
		return this.customWingsDir;
	}

	public Path getCompanionsCustomDirectory() {
		return this.customCompanionsDir;
	}

	public Path getSyncSkinsCacheDir() {
		return this.syncSkinsCacheDir;
	}

	public Path getSyncCapesCacheDir() {
		return this.syncCapesCacheDir;
	}

	public Path getSyncWingsCacheDir() {
		return this.syncWingsCacheDir;
	}

	public Path getSyncCompanionsCacheDir() {
		return this.syncCompanionsCacheDir;
	}

	public synchronized String getOrCreateSyncWriteToken() {
		if (this.cachedWriteToken != null && !this.cachedWriteToken.isBlank()) {
			return this.cachedWriteToken;
		}
		ensureDirectoriesExist();
		try {
			if (Files.isRegularFile(this.syncTokenFile)) {
				String existing = Files.readString(this.syncTokenFile, StandardCharsets.UTF_8).trim();
				if (existing.length() >= 32) {
					this.cachedWriteToken = existing;
					return existing;
				}
			}
			byte[] randomBytes = new byte[32];
			new SecureRandom().nextBytes(randomBytes);
			String generated = HexFormat.of().formatHex(randomBytes);
			Files.writeString(this.syncTokenFile, generated, StandardCharsets.UTF_8);
			this.cachedWriteToken = generated;
			return generated;
		} catch (IOException e) {
			CosmeticsCore.LOGGER.warn("Failed to persist sync token, using session token", e);
			byte[] fallback = new byte[32];
			new SecureRandom().nextBytes(fallback);
			this.cachedWriteToken = HexFormat.of().formatHex(fallback);
			return this.cachedWriteToken;
		}
	}

	public Path getConfigFile() {
		return this.configFile;
	}
}
