package dev.suleyman.cgrknshdskins.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.client.gui.CosmeticsScreen121;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;

public final class CgrknSHdSkinsClient implements ClientModInitializer {
	public static KeyMapping openCustomizationKey;

	@Override
	public void onInitializeClient() {
		ConfigManager.getInstance().initialize();
		VersionCosmeticsBridge.getInstance().initialize();

		openCustomizationKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
				"key.cgrknshdskins.open_customization",
				InputConstants.Type.KEYSYM,
				InputConstants.KEY_K,
				"key.category.cgrknshdskins.customization"
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openCustomizationKey.consumeClick()) {
				if (client.screen == null) {
					client.setScreen(new CosmeticsScreen121(null));
				}
			}
		});

		CgrknSHdSkins.LOGGER.info("Initialized {} (1.21.5-1.21.8 Client)", CgrknSHdSkins.MOD_NAME);
	}
}
