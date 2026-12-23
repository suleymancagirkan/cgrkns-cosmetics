package dev.suleyman.cgrknshdskins.sync;

import dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

public final class SyncProfileManifest {
	public String uuid = "";
	public String username = "";
	public boolean modUser = true;
	public boolean slimModel = false;
	public String skinHash = "";
	public String capeType = "none";
	public String officialCapeId = "";
	public String capeHash = "";
	public String wingId = "";
	public int wingColorRgb = WingRenderSettings.DEFAULT_COLOR_RGB;
	public boolean wingChroma = false;
	public float wingScale = WingRenderSettings.DEFAULT_SCALE;
	public float wingTilt = WingRenderSettings.DEFAULT_TILT;
	public String companionId = "";
	public int companionColorRgb = CompanionRenderSettings.DEFAULT_COLOR_RGB;
	public boolean companionChroma = false;
	public float companionScale = CompanionRenderSettings.DEFAULT_SCALE;
	public String companionAnchor = CompanionAnchorSide.RIGHT.serializedId();
	public long updatedAt = 0L;
}
