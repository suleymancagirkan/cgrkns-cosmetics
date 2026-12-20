package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.skin.HdSkinManager;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Ensures Minecraft 26.4.1's PlayerSkinRenderCache (used by native chat PlayerSprite glyphs
 * and 3D player_head items/blocks) reflects both the local player's and Cloudflare R2 synced
 * remote players' active HD skins live.
 */
@Mixin(PlayerSkinRenderCache.class)
public abstract class PlayerSkinRenderCacheMixin {
	@Unique
	private final Map<UUID, CachedEntry> cgrknshdskins$renderInfoCache = new ConcurrentHashMap<>();

	private record CachedEntry(PlayerSkin skin, PlayerSkinRenderCache.RenderInfo info) {
	}

	@Inject(method = "getOrDefault", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overrideGetOrDefault(
			ResolvableProfile profile,
			CallbackInfoReturnable<PlayerSkinRenderCache.RenderInfo> cir
	) {
		cir.setReturnValue(cgrknshdskins$wrapRenderInfo(cir.getReturnValue()));
	}

	@Inject(method = "createLookup", at = @At("RETURN"), cancellable = true)
	private void cgrknshdskins$overrideLookupSupplier(
			ResolvableProfile profile,
			CallbackInfoReturnable<Supplier<PlayerSkinRenderCache.RenderInfo>> cir
	) {
		Supplier<PlayerSkinRenderCache.RenderInfo> baseSupplier = cir.getReturnValue();
		if (baseSupplier != null) {
			cir.setReturnValue(() -> cgrknshdskins$wrapRenderInfo(baseSupplier.get()));
		}
	}

	@Unique
	private PlayerSkinRenderCache.RenderInfo cgrknshdskins$wrapRenderInfo(PlayerSkinRenderCache.RenderInfo base) {
		if (base == null || base.gameProfile() == null || base.gameProfile().id() == null) {
			return base;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return base;
		}

		UUID uuid = base.gameProfile().id();
		PlayerSkin resolved = mc.isLocalPlayer(uuid)
				? HdSkinManager.getInstance().resolveLocalPlayerSkin(base.playerSkin())
				: CloudflareSyncManager.getInstance().resolveRemotePlayerSkin(uuid, base.playerSkin());

		if (resolved == null || resolved == base.playerSkin()) {
			return base;
		}

		CachedEntry cached = this.cgrknshdskins$renderInfoCache.get(uuid);
		if (cached != null && cached.skin() == resolved) {
			return cached.info();
		}

		PlayerSkinRenderCache self = (PlayerSkinRenderCache) (Object) this;
		PlayerSkinRenderCache.RenderInfo newInfo = self.new RenderInfo(base.gameProfile(), resolved, PlayerSkin.Patch.EMPTY);
		this.cgrknshdskins$renderInfoCache.put(uuid, new CachedEntry(resolved, newInfo));
		return newInfo;
	}
}
