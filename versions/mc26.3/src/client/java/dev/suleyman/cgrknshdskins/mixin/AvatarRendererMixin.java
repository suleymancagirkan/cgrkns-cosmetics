package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.client.nametag.NametagBadgeHelper;
import dev.suleyman.cgrknshdskins.client.render.AvatarRenderStateWingExt;
import dev.suleyman.cgrknshdskins.client.render.CosmeticWingsLayer;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
	@SuppressWarnings("unchecked")
	@Inject(method = "<init>", at = @At("RETURN"))
	private void cgrknshdskins$addCosmeticWingsLayer(EntityRendererProvider.Context context, boolean slim, CallbackInfo ci) {
		RenderLayerParent<AvatarRenderState, PlayerModel> parent =
				(RenderLayerParent<AvatarRenderState, PlayerModel>) (Object) this;
		((LivingEntityRendererAccessor<LivingEntity, AvatarRenderState, PlayerModel>) (Object) this)
				.cgrknshdskins$addLayer(new CosmeticWingsLayer(parent));
	}

	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/Avatar;D)Z", at = @At("HEAD"), cancellable = true)
	private void cgrknshdskins$showOwnNametagInThirdPerson(Avatar avatar, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null
				&& avatar == mc.player
				&& NametagBadgeHelper.isOwnNametagEnabled()
				&& !mc.gui.hud.isHidden()
				&& !avatar.isInvisible()
				&& !avatar.isVehicle()) {
			cir.setReturnValue(true);
		}
	}

	@Inject(
			method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
			at = @At("RETURN")
	)
	private void cgrknshdskins$prependModPixelBadgeToNametag(Avatar avatar, AvatarRenderState state, float partialTick, CallbackInfo ci) {
		if (avatar instanceof AbstractClientPlayer player) {
			if (state.nameTag != null) {
				state.nameTag = NametagBadgeHelper.decorateNameWithBadgeIfModUser(player.getUUID(), state.nameTag);
			}
			Minecraft mc = Minecraft.getInstance();
			WingRenderSettings wingSettings = (mc != null && mc.isLocalPlayer(player.getUUID()))
					? ConfigManager.getInstance().getConfig().buildLocalWingSettings()
					: CloudflareSyncManager.getInstance().getRemoteWingSettings(player.getUUID());
			CompanionRenderSettings companionSettings = (mc != null && mc.isLocalPlayer(player.getUUID()))
					? ConfigManager.getInstance().getConfig().buildLocalCompanionSettings()
					: CloudflareSyncManager.getInstance().getRemoteCompanionSettings(player.getUUID());
			((AvatarRenderStateWingExt) state).cgrknshdskins$setWingSettings(wingSettings);
			((AvatarRenderStateWingExt) state).cgrknshdskins$setCompanionSettings(companionSettings);
		}
	}
}
