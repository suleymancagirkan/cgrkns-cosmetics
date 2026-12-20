package dev.suleyman.cgrknshdskins;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CgrknSHdSkins {
	public static final String MOD_ID = "cgrknshdskins";
	public static final String MOD_NAME = "Cgrkn's Cosmetics";

	public static final int MIN_SKIN_SIZE = 64;
	public static final int MAX_SKIN_SIZE = 2048;

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private CgrknSHdSkins() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
