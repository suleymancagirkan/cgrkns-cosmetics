package dev.suleyman.cgrknshdskins.wing;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;

import java.util.List;

/**
 * Deduplicated built-in 3D cosmetic wing style catalog.
 * Every preset in this catalog has its own distinct 3D geometry/silhouette and uses
 * neutral high-contrast shading so players can freely customize Color, Chroma, Size, and Tilt.
 */
public final class WingPresetCatalog {
	private static final List<WingEntry> PRESETS = List.of(
			new WingEntry(
					"preset:feathered",
					"Klasik Tüylü",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/feathered.png"),
					null,
					0xFF38B8FF,
					64,
					64
			),
			new WingEntry(
					"preset:dragon",
					"Kemikli Ejderha",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_DRAGON,
					CgrknSHdSkins.id("textures/wings/dragon.png"),
					null,
					0xFFE02838,
					64,
					64
			),
			new WingEntry(
					"preset:valkyrie",
					"Katmanlı Valkür",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_VOXEL,
					CgrknSHdSkins.id("textures/wings/valkyrie.png"),
					null,
					0xFFF29B4B,
					64,
					64
			),
			new WingEntry(
					"preset:crystal_shard",
					"Kristal Parçalı",
					WingEntry.Source.PRESET,
					WingStyle.SCULPTED_CRYSTAL,
					CgrknSHdSkins.id("textures/wings/crystal_shard.png"),
					null,
					0xFF5CE1FF,
					64,
					64
			),
			new WingEntry(
					"preset:butterfly",
					"Peri Kelebek",
					WingEntry.Source.PRESET,
					WingStyle.PIXEL_FEATHER,
					CgrknSHdSkins.id("textures/wings/butterfly.png"),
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

	public static String normalizeWingId(String rawId) {
		if (rawId == null || rawId.isBlank()) {
			return "";
		}
		return switch (rawId) {
			case "preset:crystal", "preset:golden_angel", "preset:emerald" -> "preset:feathered";
			case "preset:void" -> "preset:dragon";
			case "preset:demon", "preset:angel" -> "preset:valkyrie";
			case "preset:galaxy" -> "preset:butterfly";
			default -> rawId;
		};
	}

	public static WingEntry findById(String id) {
		if (id == null || id.isBlank()) {
			return null;
		}
		String normalized = normalizeWingId(id);
		for (WingEntry entry : PRESETS) {
			if (entry.id().equals(normalized)) {
				return entry;
			}
		}
		return null;
	}
}
