package dev.suleyman.cgrknshdskins;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Version-independent constants, logging, and ID normalization shared across Minecraft 1.21 through 26.4.1.
 */
public final class CosmeticsCore {
	public static final String MOD_ID = "cgrknshdskins";
	public static final String MOD_NAME = "Cgrkn's Cosmetics";

	public static final int MIN_SKIN_SIZE = 64;
	public static final int MAX_SKIN_SIZE = 2048;

	public static final String BADGE_CHAR = "\uE001";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private CosmeticsCore() {
	}

	public static String normalizeWingId(String rawId) {
		if (rawId == null || rawId.isBlank()) {
			return "";
		}
		return switch (rawId.trim()) {
			case "preset:crystal", "preset:golden_angel", "preset:emerald" -> "preset:feathered";
			case "preset:void" -> "preset:dragon";
			case "preset:demon", "preset:angel" -> "preset:valkyrie";
			case "preset:galaxy" -> "preset:butterfly";
			default -> rawId.trim();
		};
	}
}
