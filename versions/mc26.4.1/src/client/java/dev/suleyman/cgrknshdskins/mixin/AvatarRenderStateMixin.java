package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AvatarRenderState.class)
public final class AvatarRenderStateMixin implements AvatarRenderStateWingExt {
	@Unique
	private WingRenderSettings cgrknshdskins$wingSettings = WingRenderSettings.NONE;

	@Unique
	private CompanionRenderSettings cgrknshdskins$companionSettings = CompanionRenderSettings.NONE;

	@Override
	public WingRenderSettings cgrknshdskins$getWingSettings() {
		return this.cgrknshdskins$wingSettings == null ? WingRenderSettings.NONE : this.cgrknshdskins$wingSettings;
	}

	@Override
	public void cgrknshdskins$setWingSettings(WingRenderSettings settings) {
		this.cgrknshdskins$wingSettings = settings == null ? WingRenderSettings.NONE : settings;
	}

	@Override
	public CompanionRenderSettings cgrknshdskins$getCompanionSettings() {
		return this.cgrknshdskins$companionSettings == null ? CompanionRenderSettings.NONE : this.cgrknshdskins$companionSettings;
	}

	@Override
	public void cgrknshdskins$setCompanionSettings(CompanionRenderSettings settings) {
		this.cgrknshdskins$companionSettings = settings == null ? CompanionRenderSettings.NONE : settings;
	}
}
