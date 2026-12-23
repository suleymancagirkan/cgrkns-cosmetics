package dev.suleyman.cgrknshdskins.companion;

import java.util.Locale;

public enum CompanionAnchorSide {
	RIGHT("right", "gui.cgrknshdskins.companions.anchor.right"),
	LEFT("left", "gui.cgrknshdskins.companions.anchor.left"),
	ORBIT("orbit", "gui.cgrknshdskins.companions.anchor.orbit");

	private final String serializedId;
	private final String translationKey;

	CompanionAnchorSide(String serializedId, String translationKey) {
		this.serializedId = serializedId;
		this.translationKey = translationKey;
	}

	public String serializedId() {
		return this.serializedId;
	}

	public String translationKey() {
		return this.translationKey;
	}

	public CompanionAnchorSide next() {
		CompanionAnchorSide[] vals = values();
		return vals[(ordinal() + 1) % vals.length];
	}

	public static CompanionAnchorSide fromId(String raw) {
		if (raw == null || raw.isBlank()) {
			return RIGHT;
		}
		String norm = raw.trim().toLowerCase(Locale.ROOT);
		for (CompanionAnchorSide side : values()) {
			if (side.serializedId.equals(norm)) {
				return side;
			}
		}
		return RIGHT;
	}
}
