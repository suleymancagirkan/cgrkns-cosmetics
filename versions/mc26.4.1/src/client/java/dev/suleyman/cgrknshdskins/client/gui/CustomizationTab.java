package dev.suleyman.cgrknshdskins.client.gui;

import net.minecraft.network.chat.Component;

public enum CustomizationTab {
	SKINS("gui.cgrknshdskins.tab.skins"),
	CAPES("gui.cgrknshdskins.tab.capes"),
	WINGS("gui.cgrknshdskins.tab.wings"),
	COMPANIONS("gui.cgrknshdskins.tab.companions");

	private final Component title;

	CustomizationTab(String translationKey) {
		this.title = Component.translatable(translationKey);
	}

	public Component title() {
		return this.title;
	}
}
