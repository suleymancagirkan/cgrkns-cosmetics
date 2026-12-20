package dev.suleyman.cgrknshdskins.client.keybind;

import com.mojang.blaze3d.platform.InputConstants;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.client.gui.SkinCustomizationGuiScreen;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public final class ModKeybindings {
	public static final KeyMapping.Category CUSTOMIZATION_CATEGORY = KeyMapping.Category.register(
			CgrknSHdSkins.id("customization")
	);

	public static final String OPEN_CUSTOMIZATION_KEY_NAME = "key." + CgrknSHdSkins.MOD_ID + ".open_customization";

	private static KeyMapping openCustomizationKey;

	private ModKeybindings() {
	}

	public static void register() {
		openCustomizationKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				OPEN_CUSTOMIZATION_KEY_NAME,
				InputConstants.Type.KEYBOARD,
				InputConstants.KEY_K,
				CUSTOMIZATION_CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openCustomizationKey.consumeClick()) {
				if (client.gui != null && client.gui.screen() == null) {
					client.gui.setScreen(new SkinCustomizationGuiScreen(null));
				}
			}
		});
	}

	public static KeyMapping getOpenCustomizationKey() {
		return openCustomizationKey;
	}
}
