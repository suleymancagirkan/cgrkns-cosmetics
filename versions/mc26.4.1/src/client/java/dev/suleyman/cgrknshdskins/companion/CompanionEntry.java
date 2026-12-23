package dev.suleyman.cgrknshdskins.companion;

import net.minecraft.network.chat.Component;

import java.nio.file.Path;

public record CompanionEntry(
		String id,
		String displayName,
		String translationKey,
		boolean preset,
		CompanionStyle style,
		int iconTileIndex,
		Path localFile,
		int width,
		int height
) {
	public boolean isCustom() {
		return !this.preset;
	}

	public boolean isMiniMe() {
		return "preset:mini_me".equals(this.id);
	}

	public String effectiveName() {
		if (this.preset && this.translationKey != null && !this.translationKey.isBlank()) {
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
