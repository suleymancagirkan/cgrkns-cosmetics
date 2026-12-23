package dev.suleyman.cgrknshdskins.wardrobe;

import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Saved outfit combination displayed on a 3D Armor-Stand Mannequin inside the 3D Wardrobe Room.
 * Captures HD Skin, Arm Model, Cape, 3D Wing (+ Color/Chroma/Scale/Tilt), and Floating 3D Mini Companion.
 */
public final class WardrobePreset {
	public static final String SHARE_PREFIX = "CGRKN1:";

	private String name = "Kombin";
	private boolean occupied = false;
	private boolean skinOverrideEnabled = false;
	private String selectedSkinFile = "";
	private boolean slimModel = false;
	private String selectedCapeId = "";
	private String selectedWingId = "";
	private int wingColorRgb = WingRenderSettings.DEFAULT_COLOR_RGB;
	private boolean wingChroma = false;
	private float wingScale = WingRenderSettings.DEFAULT_SCALE;
	private float wingTilt = WingRenderSettings.DEFAULT_TILT;
	private String selectedCompanionId = "";
	private int companionColorRgb = CompanionRenderSettings.DEFAULT_COLOR_RGB;
	private boolean companionChroma = false;
	private float companionScale = CompanionRenderSettings.DEFAULT_SCALE;
	private String companionAnchor = CompanionAnchorSide.RIGHT.serializedId();

	public WardrobePreset() {
	}

	public WardrobePreset(String name) {
		this.name = name == null || name.isBlank() ? "Kombin" : name.trim();
	}

	public String getName() {
		return this.name == null || this.name.isBlank() ? "Kombin" : this.name;
	}

	public void setName(String name) {
		this.name = (name == null || name.isBlank()) ? "Kombin" : name.trim();
	}

	public boolean isOccupied() {
		return this.occupied;
	}

	public void setOccupied(boolean occupied) {
		this.occupied = occupied;
	}

	public boolean isSkinOverrideEnabled() {
		return this.skinOverrideEnabled;
	}

	public String getSelectedSkinFile() {
		return this.selectedSkinFile == null ? "" : this.selectedSkinFile;
	}

	public boolean isSlimModel() {
		return this.slimModel;
	}

	public String getSelectedCapeId() {
		return this.selectedCapeId == null ? "" : this.selectedCapeId;
	}

	public String getSelectedWingId() {
		return this.selectedWingId == null ? "" : CosmeticsCore.normalizeWingId(this.selectedWingId);
	}

	public int getWingColorRgb() {
		return this.wingColorRgb & 0xFFFFFF;
	}

	public boolean isWingChroma() {
		return this.wingChroma;
	}

	public float getWingScale() {
		return Math.clamp(this.wingScale <= 0.0F ? 1.0F : this.wingScale, WingRenderSettings.MIN_SCALE, WingRenderSettings.MAX_SCALE);
	}

	public float getWingTilt() {
		return Math.clamp(this.wingTilt, WingRenderSettings.MIN_TILT, WingRenderSettings.MAX_TILT);
	}

	public String getSelectedCompanionId() {
		return this.selectedCompanionId == null ? "" : this.selectedCompanionId.trim();
	}

	public int getCompanionColorRgb() {
		return this.companionColorRgb & 0xFFFFFF;
	}

	public boolean isCompanionChroma() {
		return this.companionChroma;
	}

	public float getCompanionScale() {
		return Math.clamp(this.companionScale <= 0.0F ? 1.0F : this.companionScale, CompanionRenderSettings.MIN_SCALE, CompanionRenderSettings.MAX_SCALE);
	}

	public CompanionAnchorSide getCompanionAnchorSide() {
		return CompanionAnchorSide.fromId(this.companionAnchor);
	}

	public WingRenderSettings buildWingSettings() {
		return new WingRenderSettings(getSelectedWingId(), getWingColorRgb(), isWingChroma(), getWingScale(), getWingTilt());
	}

	public CompanionRenderSettings buildCompanionSettings() {
		return new CompanionRenderSettings(getSelectedCompanionId(), getCompanionColorRgb(), isCompanionChroma(), getCompanionScale(), getCompanionAnchorSide());
	}

	public void captureFromConfig(ModConfig cfg) {
		if (cfg == null) {
			return;
		}
		this.occupied = true;
		this.skinOverrideEnabled = cfg.isSkinOverrideEnabled();
		this.selectedSkinFile = cfg.getSelectedSkinFile();
		this.slimModel = cfg.isSlimModel();
		this.selectedCapeId = cfg.getSelectedCapeId();
		this.selectedWingId = cfg.getSelectedWingId();
		this.wingColorRgb = cfg.getWingColorRgb();
		this.wingChroma = cfg.isWingChroma();
		this.wingScale = cfg.getWingScale();
		this.wingTilt = cfg.getWingTilt();
		this.selectedCompanionId = cfg.getSelectedCompanionId();
		this.companionColorRgb = cfg.getCompanionColorRgb();
		this.companionChroma = cfg.isCompanionChroma();
		this.companionScale = cfg.getCompanionScale();
		this.companionAnchor = cfg.getCompanionAnchorSide().serializedId();
	}

	public void applyToConfig(ModConfig cfg) {
		if (cfg == null || !this.occupied) {
			return;
		}
		cfg.setSkinOverrideEnabled(this.skinOverrideEnabled);
		if (!getSelectedSkinFile().isEmpty()) {
			cfg.setSelectedSkinFile(getSelectedSkinFile());
		}
		cfg.setSlimModel(this.slimModel);
		cfg.setSelectedCapeId(getSelectedCapeId());
		cfg.setSelectedWingId(getSelectedWingId());
		cfg.setWingColorRgb(getWingColorRgb());
		cfg.setWingChroma(this.wingChroma);
		cfg.setWingScale(getWingScale());
		cfg.setWingTilt(getWingTilt());
		cfg.setSelectedCompanionId(getSelectedCompanionId());
		cfg.setCompanionColorRgb(getCompanionColorRgb());
		cfg.setCompanionChroma(this.companionChroma);
		cfg.setCompanionScale(getCompanionScale());
		cfg.setCompanionAnchorSide(getCompanionAnchorSide());
	}

	public void clearSlot() {
		this.occupied = false;
		this.skinOverrideEnabled = false;
		this.selectedSkinFile = "";
		this.selectedCapeId = "";
		this.selectedWingId = "";
		this.selectedCompanionId = "";
	}

	/**
	 * Exports a compact shareable outfit style code (e.g. CGRKN1:...) for portable preset sharing.
	 */
	public static String encodeShareCode(ModConfig cfg) {
		String payload = String.join("|",
				cfg.isSlimModel() ? "1" : "0",
				cfg.getSelectedCapeId().startsWith("official:") ? cfg.getSelectedCapeId() : "",
				cfg.getSelectedWingId().startsWith("preset:") ? cfg.getSelectedWingId() : "",
				Integer.toHexString(cfg.getWingColorRgb()),
				cfg.isWingChroma() ? "1" : "0",
				String.valueOf(Math.round(cfg.getWingScale() * 100.0F)),
				String.valueOf(Math.round(cfg.getWingTilt() * 100.0F)),
				cfg.getSelectedCompanionId().startsWith("preset:") ? cfg.getSelectedCompanionId() : "",
				Integer.toHexString(cfg.getCompanionColorRgb()),
				cfg.isCompanionChroma() ? "1" : "0",
				String.valueOf(Math.round(cfg.getCompanionScale() * 100.0F)),
				cfg.getCompanionAnchorSide().serializedId()
		);
		return SHARE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));
	}

	public static boolean decodeAndApplyShareCode(String rawCode, ModConfig cfg) {
		if (rawCode == null || cfg == null) {
			return false;
		}
		String trimmed = rawCode.trim();
		if (!trimmed.startsWith(SHARE_PREFIX)) {
			return false;
		}
		try {
			byte[] decoded = Base64.getUrlDecoder().decode(trimmed.substring(SHARE_PREFIX.length()));
			String[] parts = new String(decoded, StandardCharsets.UTF_8).split("\\|", -1);
			if (parts.length < 12) {
				return false;
			}
			cfg.setSlimModel("1".equals(parts[0]));
			if (parts[1].startsWith("official:") || parts[1].isEmpty()) {
				cfg.setSelectedCapeId(parts[1]);
			}
			if (parts[2].startsWith("preset:") || parts[2].isEmpty()) {
				cfg.setSelectedWingId(parts[2]);
			}
			cfg.setWingColorRgb(Integer.parseUnsignedInt(parts[3], 16));
			cfg.setWingChroma("1".equals(parts[4]));
			cfg.setWingScale(Integer.parseInt(parts[5]) / 100.0F);
			cfg.setWingTilt(Integer.parseInt(parts[6]) / 100.0F);
			if (parts[7].startsWith("preset:") || parts[7].isEmpty()) {
				cfg.setSelectedCompanionId(parts[7]);
			}
			cfg.setCompanionColorRgb(Integer.parseUnsignedInt(parts[8], 16));
			cfg.setCompanionChroma("1".equals(parts[9]));
			cfg.setCompanionScale(Integer.parseInt(parts[10]) / 100.0F);
			cfg.setCompanionAnchorSide(CompanionAnchorSide.fromId(parts[11]));
			return true;
		} catch (Exception e) {
			return false;
		}
	}
}
