package dev.suleyman.cgrknshdskins.wing;

import net.minecraft.resources.Identifier;

import java.nio.file.Path;

public record WingEntry(
		String id,
		String displayName,
		Source source,
		WingStyle style,
		Identifier textureId,
		Path localFile,
		int accentColor,
		int width,
		int height
) {
	public enum Source {
		PRESET,
		CUSTOM
	}

	public boolean isPreset() {
		return this.source == Source.PRESET;
	}

	public boolean isCustom() {
		return this.source == Source.CUSTOM;
	}
}
