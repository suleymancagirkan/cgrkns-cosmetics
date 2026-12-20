package dev.suleyman.cgrknshdskins;

import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

public final class CgrknSHdSkins {
	public static final String MOD_ID = CosmeticsCore.MOD_ID;
	public static final String MOD_NAME = CosmeticsCore.MOD_NAME;
	public static final int MIN_SKIN_SIZE = CosmeticsCore.MIN_SKIN_SIZE;
	public static final int MAX_SKIN_SIZE = CosmeticsCore.MAX_SKIN_SIZE;
	public static final Logger LOGGER = CosmeticsCore.LOGGER;

	private CgrknSHdSkins() {
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
	}
}
