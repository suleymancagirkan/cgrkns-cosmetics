package dev.suleyman.cgrknshdskins.cosmetic;

import net.minecraft.core.ClientAsset;

public interface CosmeticDefinition {
	String id();

	String displayName();

	CosmeticType type();

	int width();

	int height();

	ClientAsset.Texture textureAsset();
}
