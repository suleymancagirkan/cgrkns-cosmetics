package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Supplier;

/**
 * Ensures Minecraft 26.4.1's PlayerSkinRenderCache (used by native chat PlayerSprite glyphs
 * and 3D player_head items/blocks) reflects the local player's active HD skin live.
 */
@Mixin(PlayerSkinRenderCache.class)
public abstract class PlayerSkinRenderCacheMixin {
	@Unique
	private PlayerSkin cgrknshdskins$lastResolvedSkin;
	@Unique
	private PlayerSkinRenderCache.RenderInfo cgrknshdskins$cachedLocalRenderInfo;

	@Inject(method = "getOrDefault", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overrideLocalGetOrDefault(
			ResolvableProfile profile,
			CallbackInfoReturnable<PlayerSkinRenderCache.RenderInfo> cir
	) {
		cir.setReturnValue(cgrknshdskins$wrapLocalRenderInfo(cir.getReturnValue()));
	}

	@Inject(method = "createLookup", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overrideLocalLookupSupplier(
			ResolvableProfile profile,
			CallbackInfoReturnable<Supplier<PlayerSkinRenderCache.RenderInfo>> cir
	) {
		Supplier<PlayerSkinRenderCache.RenderInfo> baseSupplier = cir.getReturnValue();
		if (baseSupplier != null) {
			cir.setReturnValue(() -> cgrknshdskins$wrapLocalRenderInfo(baseSupplier.get()));
		}
	}

	@Unique
	private PlayerSkinRenderCache.RenderInfo cgrknshdskins$wrapLocalRenderInfo(PlayerSkinRenderCache.RenderInfo base) {
		if (base == null || base.gameProfile() == null) {
			return base;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || !mc.isLocalPlayer(base.gameProfile().id())) {
			return base;
		}

		PlayerSkin resolved = HdSkinManager.getInstance().resolveLocalPlayerSkin(base.playerSkin());
		if (resolved == null || resolved == base.playerSkin()) {
			return base;
		}

		if (this.cgrknshdskins$cachedLocalRenderInfo != null && this.cgrknshdskins$lastResolvedSkin == resolved) {
			return this.cgrknshdskins$cachedLocalRenderInfo;
		}

		PlayerSkinRenderCache self = (PlayerSkinRenderCache) (Object) this;
		this.cgrknshdskins$lastResolvedSkin = resolved;
		this.cgrknshdskins$cachedLocalRenderInfo = self.new RenderInfo(base.gameProfile(), resolved, PlayerSkin.Patch.EMPTY);
		return this.cgrknshdskins$cachedLocalRenderInfo;
	}
}
