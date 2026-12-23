package dev.suleyman.cgrknshdskins.client;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.cape.CapeManager;
import dev.suleyman.cgrknshdskins.client.keybind.ModKeybindings;
import dev.suleyman.cgrknshdskins.companion.CompanionManager;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import dev.suleyman.cgrknshdskins.wing.WingManager;
import net.fabricmc.api.ClientModInitializer;

public final class CgrknSHdSkinsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ConfigManager.getInstance().initialize();
		HdSkinManager.getInstance().initialize();
		CapeManager.getInstance().initialize();
		WingManager.getInstance().initialize();
		CompanionManager.getInstance().initialize();
		CloudflareSyncManager.getInstance().initialize();
		ModKeybindings.register();

		CgrknSHdSkins.LOGGER.info(
				"Initialized {} (Client) — skins directory: {}",
				CgrknSHdSkins.MOD_NAME,
				ConfigManager.getInstance().getSkinsDir()
		);
	}
}
