package dev.suleyman.cgrknshdskins.wing;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;

import java.util.List;

/**
 * Built-in CraftRise / Badlion / Lunar style 3D animated cosmetic wing presets.
 */
public final class WingPresetCatalog {
	private static final List<WingEntry> PRESETS = List.of(
			new WingEntry(
					"preset:crystal",
					"Buz Kristali",
					WingEntry.Source.PRESET,
					CgrknSHdSkins.id("textures/wings/crystal.png"),
					null,
					0xFF38C3FF,
					64,
					64
			),
			new WingEntry(
					"preset:angel",
					"Altın Melek",
					WingEntry.Source.PRESET,
					CgrknSHdSkins.id("textures/wings/angel.png"),
					null,
					0xFFF5C84B,
					64,
					64
			),
			new WingEntry(
					"preset:dragon",
					"Ender Ejderha",
					WingEntry.Source.PRESET,
					CgrknSHdSkins.id("textures/wings/dragon.png"),
					null,
					0xFF9E41E1,
					64,
					64
			),
			new WingEntry(
					"preset:demon",
					"Kızıl Şeytan",
					WingEntry.Source.PRESET,
					CgrknSHdSkins.id("textures/wings/demon.png"),
					null,
					0xFFF05C20,
					64,
					64
			),
			new WingEntry(
					"preset:void",
					"Zümrüt Hiçlik",
					WingEntry.Source.PRESET,
					CgrknSHdSkins.id("textures/wings/void.png"),
					null,
					0xFF4BEBB9,
					64,
					64
			)
	);

	private WingPresetCatalog() {
	}

	public static List<WingEntry> getAll() {
		return PRESETS;
	}

	public static WingEntry findById(String id) {
		if (id == null || id.isBlank()) {
			return null;
		}
		for (WingEntry entry : PRESETS) {
			if (entry.id().equals(id)) {
				return entry;
			}
		}
		return null;
	}
}
