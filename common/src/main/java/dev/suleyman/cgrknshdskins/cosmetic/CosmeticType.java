package dev.suleyman.cgrknshdskins.cosmetic;

public enum CosmeticType {
	CAPE("cape"),
	ELYTRA("elytra"),
	ACCESSORY("accessory"),
	COMPANION("companion");

	private final String serializedId;

	CosmeticType(String serializedId) {
		this.serializedId = serializedId;
	}

	public String serializedId() {
		return this.serializedId;
	}
}
