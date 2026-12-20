package dev.suleyman.cgrknshdskins.config;

import dev.suleyman.cgrknshdskins.wing.WingPresetCatalog;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModConfig {
	private String selectedSkinFile = "";
	private boolean slimModel = false;
	private boolean skinOverrideEnabled = false;
	private boolean showChatHeads = true;
	private boolean showOwnNametag = true;
	private boolean showModBadge = true;
	private boolean multiplayerSyncEnabled = true;
	private String syncApiUrl = "";
	private String selectedCapeId = "";
	private String selectedWingId = "";
	private int wingColorRgb = WingRenderSettings.DEFAULT_COLOR_RGB;
	private boolean wingChroma = false;
	private float wingScale = WingRenderSettings.DEFAULT_SCALE;
	private float wingTilt = WingRenderSettings.DEFAULT_TILT;
	private Map<String, String> extraCosmetics = new LinkedHashMap<>();

	public String getSelectedSkinFile() {
		return this.selectedSkinFile == null ? "" : this.selectedSkinFile;
	}

	public void setSelectedSkinFile(String selectedSkinFile) {
		this.selectedSkinFile = selectedSkinFile == null ? "" : selectedSkinFile.trim();
	}

	public boolean isSlimModel() {
		return this.slimModel;
	}

	public void setSlimModel(boolean slimModel) {
		this.slimModel = slimModel;
	}

	public boolean isSkinOverrideEnabled() {
		return this.skinOverrideEnabled;
	}

	public void setSkinOverrideEnabled(boolean skinOverrideEnabled) {
		this.skinOverrideEnabled = skinOverrideEnabled;
	}

	public boolean isShowChatHeads() {
		return this.showChatHeads;
	}

	public void setShowChatHeads(boolean showChatHeads) {
		this.showChatHeads = showChatHeads;
	}

	public boolean isShowOwnNametag() {
		return this.showOwnNametag;
	}

	public void setShowOwnNametag(boolean showOwnNametag) {
		this.showOwnNametag = showOwnNametag;
	}

	public boolean isShowModBadge() {
		return this.showModBadge;
	}

	public void setShowModBadge(boolean showModBadge) {
		this.showModBadge = showModBadge;
	}

	public boolean isMultiplayerSyncEnabled() {
		return this.multiplayerSyncEnabled;
	}

	public void setMultiplayerSyncEnabled(boolean multiplayerSyncEnabled) {
		this.multiplayerSyncEnabled = multiplayerSyncEnabled;
	}

	public String getSyncApiUrl() {
		return this.syncApiUrl == null ? "" : this.syncApiUrl.trim();
	}

	public void setSyncApiUrl(String syncApiUrl) {
		if (syncApiUrl == null) {
			this.syncApiUrl = "";
		} else {
			String trimmed = syncApiUrl.trim();
			while (trimmed.endsWith("/")) {
				trimmed = trimmed.substring(0, trimmed.length() - 1);
			}
			this.syncApiUrl = trimmed;
		}
	}

	public String getSelectedCapeId() {
		return this.selectedCapeId == null ? "" : this.selectedCapeId;
	}

	public void setSelectedCapeId(String selectedCapeId) {
		this.selectedCapeId = selectedCapeId == null ? "" : selectedCapeId.trim();
	}

	public String getSelectedWingId() {
		return this.selectedWingId == null ? "" : this.selectedWingId;
	}

	public void setSelectedWingId(String selectedWingId) {
		this.selectedWingId = selectedWingId == null ? "" : WingPresetCatalog.normalizeWingId(selectedWingId.trim());
	}

	public int getWingColorRgb() {
		return this.wingColorRgb & 0xFFFFFF;
	}

	public void setWingColorRgb(int wingColorRgb) {
		this.wingColorRgb = wingColorRgb & 0xFFFFFF;
	}

	public boolean isWingChroma() {
		return this.wingChroma;
	}

	public void setWingChroma(boolean wingChroma) {
		this.wingChroma = wingChroma;
	}

	public float getWingScale() {
		return Math.clamp(this.wingScale, WingRenderSettings.MIN_SCALE, WingRenderSettings.MAX_SCALE);
	}

	public void setWingScale(float wingScale) {
		this.wingScale = Math.clamp(wingScale, WingRenderSettings.MIN_SCALE, WingRenderSettings.MAX_SCALE);
	}

	public float getWingTilt() {
		return Math.clamp(this.wingTilt, WingRenderSettings.MIN_TILT, WingRenderSettings.MAX_TILT);
	}

	public void setWingTilt(float wingTilt) {
		this.wingTilt = Math.clamp(wingTilt, WingRenderSettings.MIN_TILT, WingRenderSettings.MAX_TILT);
	}

	public WingRenderSettings buildLocalWingSettings() {
		return new WingRenderSettings(
				getSelectedWingId(),
				getWingColorRgb(),
				isWingChroma(),
				getWingScale(),
				getWingTilt()
		);
	}

	public Map<String, String> getExtraCosmetics() {
		if (this.extraCosmetics == null) {
			this.extraCosmetics = new LinkedHashMap<>();
		}
		return this.extraCosmetics;
	}

	public void sanitize() {
		if (this.selectedSkinFile == null) {
			this.selectedSkinFile = "";
		}
		if (this.selectedCapeId == null) {
			this.selectedCapeId = "";
		}
		if (this.selectedWingId == null) {
			this.selectedWingId = "";
		} else {
			this.selectedWingId = WingPresetCatalog.normalizeWingId(this.selectedWingId.trim());
		}
		this.wingColorRgb = this.wingColorRgb & 0xFFFFFF;
		if (Float.isNaN(this.wingScale) || this.wingScale <= 0.0F) {
			this.wingScale = WingRenderSettings.DEFAULT_SCALE;
		} else {
			this.wingScale = Math.clamp(this.wingScale, WingRenderSettings.MIN_SCALE, WingRenderSettings.MAX_SCALE);
		}
		if (Float.isNaN(this.wingTilt)) {
			this.wingTilt = WingRenderSettings.DEFAULT_TILT;
		} else {
			this.wingTilt = Math.clamp(this.wingTilt, WingRenderSettings.MIN_TILT, WingRenderSettings.MAX_TILT);
		}
		if (this.syncApiUrl == null) {
			this.syncApiUrl = "";
		}
		if (this.extraCosmetics == null) {
			this.extraCosmetics = new LinkedHashMap<>();
		}
		if (this.selectedSkinFile.isBlank()) {
			this.skinOverrideEnabled = false;
		}
	}
}
