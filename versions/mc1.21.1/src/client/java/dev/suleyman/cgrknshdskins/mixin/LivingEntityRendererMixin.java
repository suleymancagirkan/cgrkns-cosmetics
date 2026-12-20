package dev.suleyman.cgrknshdskins.mixin;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {
	@Shadow
	protected abstract boolean addLayer(RenderLayer<T, M> layer);

	@Inject(method = "shouldShowName(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
	private void cgrknshdskins$showOwnNametagInThirdPerson(T entity, CallbackInfoReturnable<Boolean> cir) {
		Minecraft mc = Minecraft.getInstance();
		if (mc != null
				&& entity == mc.player
				&& ConfigManager.getInstance().getConfig().isShowOwnNametag()
				&& !mc.options.hideGui
				&& !entity.isInvisible()
				&& !entity.isVehicle()) {
			cir.setReturnValue(true);
		}
	}
}
