package dev.suleyman.cgrknshdskins.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class ConfigManager {
	private static final ConfigManager INSTANCE = new ConfigManager();
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private final Path modConfigDir;
	private final Path skinsDir;
	private final Path customCapesDir;
	private final Path capesCacheDir;
	private final Path configFile;
	private ModConfig config = new ModConfig();

	private ConfigManager() {
		this.modConfigDir = FabricLoader.getInstance().getConfigDir().resolve(CgrknSHdSkins.MOD_ID);
		this.skinsDir = this.modConfigDir.resolve("skins");
		this.customCapesDir = this.modConfigDir.resolve("capes").resolve("custom");
		this.capesCacheDir = this.modConfigDir.resolve("capes").resolve("cache");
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
		} catch (IOException e) {
			CgrknSHdSkins.LOGGER.error("Failed to create config/skins/capes directories at {}", this.modConfigDir, e);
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
			CgrknSHdSkins.LOGGER.warn("Failed to read config file {}, falling back to defaults", this.configFile, e);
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
				CgrknSHdSkins.LOGGER.error("Failed to save config file {}", this.configFile, fallbackEx);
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

	public Path getConfigFile() {
		return this.configFile;
	}
}
