package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.client.VersionCosmeticsBridge;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.sync.CommonCloudflareSyncService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

public final class CloudSyncScreen121 extends Screen {
	private final Screen parent;
	private int panelX, panelY, panelW, panelH;
	private EditBox urlBox;
	private Button ownNametagBtn;
	private Button badgeBtn;
	private Button chatHeadsBtn;
	private Button syncToggleBtn;
	private Button testBtn;
	private String statusText = "";
	private int statusColor = VanillaDraw121.TEXT_GRAY;

	public CloudSyncScreen121(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.panelW = Math.min(340, this.width - 24);
		this.panelH = 196;
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = (this.height - this.panelH) / 2;

		ModConfig cfg = ConfigManager.getInstance().getConfig();
		int innerX = this.panelX + 12;
		int innerW = this.panelW - 24;
		int halfW = (innerW - 6) / 2;

		this.ownNametagBtn = addRenderableWidget(Button.builder(ownNametagLabel(), b -> {
			cfg.setShowOwnNametag(!cfg.isShowOwnNametag());
			ConfigManager.getInstance().save();
			b.setMessage(ownNametagLabel());
		}).bounds(innerX, this.panelY + 48, halfW, 20).tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.settings.own_nametag.tooltip"))).build());

		this.badgeBtn = addRenderableWidget(Button.builder(badgeLabel(), b -> {
			cfg.setShowModBadge(!cfg.isShowModBadge());
			ConfigManager.getInstance().save();
			b.setMessage(badgeLabel());
		}).bounds(innerX + halfW + 6, this.panelY + 48, innerW - halfW - 6, 20).tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.settings.mod_badge.tooltip"))).build());

		this.chatHeadsBtn = addRenderableWidget(Button.builder(chatHeadsLabel(), b -> {
			cfg.setShowChatHeads(!cfg.isShowChatHeads());
			ConfigManager.getInstance().save();
			b.setMessage(chatHeadsLabel());
		}).bounds(innerX, this.panelY + 72, halfW, 20).build());

		this.syncToggleBtn = addRenderableWidget(Button.builder(syncLabel(), b -> {
			cfg.setMultiplayerSyncEnabled(!cfg.isMultiplayerSyncEnabled());
			ConfigManager.getInstance().save();
			b.setMessage(syncLabel());
		}).bounds(innerX + halfW + 6, this.panelY + 72, innerW - halfW - 6, 20).build());

		this.urlBox = addRenderableWidget(new EditBox(this.font, innerX, this.panelY + 114, innerW, 18, Component.literal("Worker URL")));
		this.urlBox.setMaxLength(256);
		this.urlBox.setValue(cfg.getSyncApiUrl());

		this.testBtn = addRenderableWidget(Button.builder(Component.translatable("gui.cgrknshdskins.settings.test_and_sync"), b -> runTest()).bounds(innerX, this.panelY + 166, halfW, 20).build());
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> saveAndClose()).bounds(innerX + halfW + 6, this.panelY + 166, innerW - halfW - 6, 20).build());
	}

	private void runTest() {
		ConfigManager.getInstance().getConfig().setSyncApiUrl(this.urlBox.getValue());
		ConfigManager.getInstance().save();
		this.statusText = Component.translatable("gui.cgrknshdskins.settings.testing").getString();
		this.statusColor = VanillaDraw121.TEXT_YELLOW;
		CommonCloudflareSyncService.getInstance().testEndpointAsync(this.urlBox.getValue()).thenAccept(res -> {
			Minecraft mc = Minecraft.getInstance();
			if (mc != null) {
				mc.execute(() -> {
					this.statusText = res.message();
					this.statusColor = res.ok() ? VanillaDraw121.TEXT_GREEN : VanillaDraw121.TEXT_RED;
					if (res.ok()) {
						VersionCosmeticsBridge.getInstance().publishLocalProfile();
					}
				});
			}
		});
	}

	private void saveAndClose() {
		ConfigManager.getInstance().getConfig().setSyncApiUrl(this.urlBox.getValue());
		ConfigManager.getInstance().save();
		VersionCosmeticsBridge.getInstance().publishLocalProfile();
		onClose();
	}

	private Component ownNametagLabel() {
		return Component.translatable(ConfigManager.getInstance().getConfig().isShowOwnNametag() ? "gui.cgrknshdskins.settings.own_nametag.on" : "gui.cgrknshdskins.settings.own_nametag.off");
	}

	private Component badgeLabel() {
		return Component.translatable(ConfigManager.getInstance().getConfig().isShowModBadge() ? "gui.cgrknshdskins.settings.mod_badge.on" : "gui.cgrknshdskins.settings.mod_badge.off");
	}

	private Component chatHeadsLabel() {
		return Component.translatable(ConfigManager.getInstance().getConfig().isShowChatHeads() ? "gui.cgrknshdskins.button.chat_heads.on" : "gui.cgrknshdskins.button.chat_heads.off");
	}

	private Component syncLabel() {
		return Component.translatable(ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled() ? "gui.cgrknshdskins.settings.sync_toggle.on" : "gui.cgrknshdskins.settings.sync_toggle.off");
	}

	@Override
	public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
		VanillaDraw121.drawVanillaPanel(g, this.panelX, this.panelY, this.panelW, this.panelH);
		g.drawCenteredString(this.font, this.title, this.panelX + this.panelW / 2, this.panelY + 8, VanillaDraw121.TEXT_WHITE);

		int boxW = 190;
		int boxX = this.panelX + (this.panelW - boxW) / 2;
		int boxY = this.panelY + 23;
		VanillaDraw121.drawSunkenBox(g, boxX, boxY, boxW, 20);
		String pName = (this.minecraft != null && this.minecraft.getUser() != null) ? this.minecraft.getUser().getName() : "Player";
		Component preview = ConfigManager.getInstance().getConfig().isShowModBadge()
				? Component.empty().append(VersionCosmeticsBridge.createBadgeComponent()).append(Component.literal(" " + pName))
				: Component.literal(pName);
		g.drawCenteredString(this.font, preview, boxX + boxW / 2, boxY + 6, VanillaDraw121.TEXT_WHITE);

		g.drawString(this.font, Component.translatable("gui.cgrknshdskins.settings.worker_url"), this.panelX + 12, this.panelY + 102, VanillaDraw121.TEXT_GRAY, true);
		String st = !this.statusText.isEmpty()
				? this.statusText
				: Component.translatable("gui.cgrknshdskins.settings.online_synced", CommonCloudflareSyncService.getInstance().getSyncedModUsersOnlineCount()).getString();
		g.drawString(this.font, this.font.plainSubstrByWidth(st, this.panelW - 24), this.panelX + 12, this.panelY + 144, !this.statusText.isEmpty() ? this.statusColor : VanillaDraw121.TEXT_DARK_GRAY, true);

		super.render(g, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		if (this.minecraft != null) {
			this.minecraft.setScreen(this.parent);
		}
	}
}
