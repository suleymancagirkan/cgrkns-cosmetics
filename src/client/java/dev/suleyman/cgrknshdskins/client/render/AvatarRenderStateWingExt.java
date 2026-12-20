package dev.suleyman.cgrknshdskins.client.render;

/**
 * Duck interface implemented on {@link net.minecraft.client.renderer.entity.state.AvatarRenderState}
 * via mixin so both world rendering and the 3D GUI showcase pass the active wing ID cleanly.
 */
public interface AvatarRenderStateWingExt {
	String cgrknshdskins$getWingId();

	void cgrknshdskins$setWingId(String wingId);
}
