package dev.suleyman.cgrknshdskins.config;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModConfig {
	private String selectedSkinFile = "";
	private boolean slimModel = false;
	private boolean skinOverrideEnabled = false;
	private boolean showChatHeads = true;
	private String selectedCapeId = "";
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

	public String getSelectedCapeId() {
		return this.selectedCapeId == null ? "" : this.selectedCapeId;
	}

	public void setSelectedCapeId(String selectedCapeId) {
		this.selectedCapeId = selectedCapeId == null ? "" : selectedCapeId.trim();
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
		if (this.extraCosmetics == null) {
			this.extraCosmetics = new LinkedHashMap<>();
		}
		if (this.selectedSkinFile.isBlank()) {
			this.skinOverrideEnabled = false;
		}
	}
}
