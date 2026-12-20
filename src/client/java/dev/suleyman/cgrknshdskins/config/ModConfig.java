package dev.suleyman.cgrknshdskins.config;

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
		this.selectedWingId = selectedWingId == null ? "" : selectedWingId.trim();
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
