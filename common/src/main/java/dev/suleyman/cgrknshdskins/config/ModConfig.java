package dev.suleyman.cgrknshdskins.config;

import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.wardrobe.WardrobePreset;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
	private String selectedCompanionId = "";
	private int companionColorRgb = CompanionRenderSettings.DEFAULT_COLOR_RGB;
	private boolean companionChroma = false;
	private float companionScale = CompanionRenderSettings.DEFAULT_SCALE;
	private String companionAnchor = CompanionAnchorSide.RIGHT.serializedId();
	private List<WardrobePreset> wardrobePresets = new ArrayList<>();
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
		this.selectedWingId = selectedWingId == null ? "" : CosmeticsCore.normalizeWingId(selectedWingId);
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

	public String getSelectedCompanionId() {
		return this.selectedCompanionId == null ? "" : this.selectedCompanionId.trim();
	}

	public void setSelectedCompanionId(String selectedCompanionId) {
		this.selectedCompanionId = selectedCompanionId == null ? "" : selectedCompanionId.trim();
	}

	public int getCompanionColorRgb() {
		return this.companionColorRgb & 0xFFFFFF;
	}

	public void setCompanionColorRgb(int companionColorRgb) {
		this.companionColorRgb = companionColorRgb & 0xFFFFFF;
	}

	public boolean isCompanionChroma() {
		return this.companionChroma;
	}

	public void setCompanionChroma(boolean companionChroma) {
		this.companionChroma = companionChroma;
	}

	public float getCompanionScale() {
		return Math.clamp(this.companionScale <= 0.0F ? 1.0F : this.companionScale, CompanionRenderSettings.MIN_SCALE, CompanionRenderSettings.MAX_SCALE);
	}

	public void setCompanionScale(float companionScale) {
		this.companionScale = Math.clamp(companionScale, CompanionRenderSettings.MIN_SCALE, CompanionRenderSettings.MAX_SCALE);
	}

	public CompanionAnchorSide getCompanionAnchorSide() {
		return CompanionAnchorSide.fromId(this.companionAnchor);
	}

	public void setCompanionAnchorSide(CompanionAnchorSide side) {
		this.companionAnchor = (side == null ? CompanionAnchorSide.RIGHT : side).serializedId();
	}

	public CompanionRenderSettings buildLocalCompanionSettings() {
		return new CompanionRenderSettings(
				getSelectedCompanionId(),
				getCompanionColorRgb(),
				isCompanionChroma(),
				getCompanionScale(),
				getCompanionAnchorSide()
		);
	}

	public List<WardrobePreset> getWardrobePresets() {
		ensureFourWardrobeSlots();
		return this.wardrobePresets;
	}

	private void ensureFourWardrobeSlots() {
		if (this.wardrobePresets == null) {
			this.wardrobePresets = new ArrayList<>();
		}
		while (this.wardrobePresets.size() < 4) {
			int idx = this.wardrobePresets.size() + 1;
			this.wardrobePresets.add(new WardrobePreset("Manken " + idx));
		}
		if (this.wardrobePresets.size() > 4) {
			this.wardrobePresets = new ArrayList<>(this.wardrobePresets.subList(0, 4));
		}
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
			this.selectedWingId = CosmeticsCore.normalizeWingId(this.selectedWingId);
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
		if (this.selectedCompanionId == null) {
			this.selectedCompanionId = "";
		}
		this.companionColorRgb = this.companionColorRgb & 0xFFFFFF;
		if (Float.isNaN(this.companionScale) || this.companionScale <= 0.0F) {
			this.companionScale = CompanionRenderSettings.DEFAULT_SCALE;
		} else {
			this.companionScale = Math.clamp(this.companionScale, CompanionRenderSettings.MIN_SCALE, CompanionRenderSettings.MAX_SCALE);
		}
		this.companionAnchor = CompanionAnchorSide.fromId(this.companionAnchor).serializedId();
		ensureFourWardrobeSlots();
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
