package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.render.PlayerRenderStateWingExt;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(PlayerRenderState.class)
public final class PlayerRenderStateMixin implements PlayerRenderStateWingExt {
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
