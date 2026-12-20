package dev.suleyman.cgrknshdskins.wing;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;

import java.util.List;

/**
 * Built-in 3D cosmetic wing collection spanning all three iconic Minecraft styles:
 * - CraftRise 3D Voxel-Extruded Pixel-Art Feathered Wings
 * - Classic 3D Sculpted Bone & Scalloped Membrane Dragon Wings
 * - 3D Multi-Layered Voxel Glider / Phoenix / Archangel Wings
 */
public final class WingPresetCatalog {
	private static final List<WingEntry> PRESETS = List.of(
			new WingEntry(
					"preset:crystal",
					"CraftRise Mavi",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/crystal.png"),
					null,
					0xFF38B8FF,
					64,
					64
			),
			new WingEntry(
					"preset:dragon",
					"Kızıl Ejderha 3B",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_DRAGON,
					CgrknSHdSkins.id("textures/wings/dragon.png"),
					null,
					0xFFE02838,
					64,
					64
			),
			new WingEntry(
					"preset:demon",
					"Kızıl Anka 3B",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_VOXEL,
					CgrknSHdSkins.id("textures/wings/demon.png"),
					null,
					0xFFF29B4B,
					64,
					64
			),
			new WingEntry(
					"preset:angel",
					"Başmelek 3B",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_VOXEL,
					CgrknSHdSkins.id("textures/wings/angel.png"),
					null,
					0xFFFFDF75,
					64,
					64
			),
			new WingEntry(
					"preset:void",
					"Ender Ejderha 3B",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_DRAGON,
					CgrknSHdSkins.id("textures/wings/void.png"),
					null,
					0xFFB455FF,
					64,
					64
			),
			new WingEntry(
					"preset:golden_angel",
					"Altın Melek",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/golden_angel.png"),
					null,
					0xFFFFC94A,
					64,
					64
			),
			new WingEntry(
					"preset:emerald",
					"Zümrüt Kristal",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/emerald.png"),
					null,
					0xFF3CE6B0,
					64,
					64
			),
			new WingEntry(
					"preset:galaxy",
					"Galaksi Ametist",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/galaxy.png"),
					null,
					0xFFD67AFF,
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
