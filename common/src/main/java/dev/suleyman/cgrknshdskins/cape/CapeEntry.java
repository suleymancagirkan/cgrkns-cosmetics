package dev.suleyman.cgrknshdskins.cape;

import java.nio.file.Path;

public record CapeEntry(
		String id,
		String displayName,
		String badge,
		boolean official,
		String remoteUrl,
		Path localFile,
		int width,
		int height
) {
	public static final String OFFICIAL_PREFIX = "official:";
	public static final String CUSTOM_PREFIX = "custom:";

	public String effectiveBadge() {
		if (!this.official && this.width > 0 && this.height > 0) {
			return this.width + "x" + this.height;
		}
		return this.badge == null ? "" : this.badge;
	}
}
