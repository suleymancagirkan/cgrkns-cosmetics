package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.Function;

/**
 * Authentic Minecraft vanilla slider for live 3D wing customization (Size / Tilt),
 * persisting to disk & R2 sync cleanly when the mouse button is released.
 */
public final class WingSliderWidget extends AbstractSliderButton {
	private final float minVal;
	private final float maxVal;
	private final Function<Float, Component> labelFormatter;
	private final DoubleConsumer onLiveChange;

	public WingSliderWidget(
			int x,
			int y,
			int width,
			int height,
			float minVal,
			float maxVal,
			float currentVal,
			Function<Float, Component> labelFormatter,
			DoubleConsumer onLiveChange
	) {
		super(x, y, width, height, CommonComponents.EMPTY, toNormalized(currentVal, minVal, maxVal));
		this.minVal = minVal;
		this.maxVal = maxVal;
		this.labelFormatter = labelFormatter;
		this.onLiveChange = onLiveChange;
		updateMessage();
	}

	private static double toNormalized(float current, float min, float max) {
		if (max <= min) {
			return 0.0;
		}
		return Math.clamp((current - min) / (double) (max - min), 0.0, 1.0);
	}

	public float getActualValue() {
		return (float) (this.minVal + this.value * (this.maxVal - this.minVal));
	}

	public void syncFromConfigValue(float currentVal) {
		this.value = toNormalized(currentVal, this.minVal, this.maxVal);
		updateMessage();
	}

	@Override
	protected void updateMessage() {
		if (this.labelFormatter != null) {
			setMessage(this.labelFormatter.apply(getActualValue()));
		}
	}

	@Override
	protected void applyValue() {
		if (this.onLiveChange != null) {
			this.onLiveChange.accept(getActualValue());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		super.onRelease(event);
		ConfigManager.getInstance().save();
		CloudflareSyncManager.getInstance().notifyLocalCosmeticsChanged();
	}
}
