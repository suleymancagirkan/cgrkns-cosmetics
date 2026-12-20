package dev.suleyman.cgrknshdskins.client.render;

import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;

/**
 * Duck interface implemented on {@link net.minecraft.client.renderer.entity.state.AvatarRenderState}
 * via mixin so both world rendering and the 3D GUI showcase pass full wing settings cleanly.
 */
public interface AvatarRenderStateWingExt {
	WingRenderSettings cgrknshdskins$getWingSettings();

	void cgrknshdskins$setWingSettings(WingRenderSettings settings);
}
