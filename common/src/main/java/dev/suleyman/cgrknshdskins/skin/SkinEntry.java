package dev.suleyman.cgrknshdskins.skin;

import java.nio.file.Path;

public record SkinEntry(
		String fileName,
		String displayName,
		Path path,
		int width,
		int height,
		long lastModifiedMillis
) {
	public String resolutionBadge() {
		return this.width + "x" + this.height;
	}
}
