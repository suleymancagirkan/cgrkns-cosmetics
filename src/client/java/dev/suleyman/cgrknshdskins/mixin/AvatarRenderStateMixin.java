package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public final class AvatarRenderStateMixin implements AvatarRenderStateWingExt {
	@Unique
	private String cgrknshdskins$wingId = "";

	@Override
	public String cgrknshdskins$getWingId() {
		return this.cgrknshdskins$wingId == null ? "" : this.cgrknshdskins$wingId;
	}

	@Override
	public void cgrknshdskins$setWingId(String wingId) {
		this.cgrknshdskins$wingId = wingId == null ? "" : wingId;
	}
}
