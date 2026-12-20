package dev.suleyman.cgrknshdskins.client.gui;

import dev.suleyman.cgrknshdskins.client.nametag.NametagBadgeHelper;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/**
 * Vanilla-styled settings & Cloudflare R2 Multiplayer Sync configuration screen.
 * Allows toggling Own F5 Nametag, Pixel-Art Mod Emblem, Chat Heads, and configuring/testing
 * the Cloudflare Worker + R2 endpoint.
 */
public final class CloudSyncSettingsScreen extends Screen {
	private final Screen parent;

	private int panelX;
	private int panelY;
	private int panelW;
	private int panelH;

	private Button ownNametagButton;
	private Button modBadgeButton;
	private Button chatHeadsButton;
	private Button syncEnabledButton;
	private EditBox workerUrlBox;
	private Button testSyncButton;

	private String statusText = "";
	private int statusColor = VanillaUiDrawHelper.TEXT_GRAY;

	public CloudSyncSettingsScreen(Screen parent) {
		super(Component.translatable("gui.cgrknshdskins.settings.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		ModConfig cfg = ConfigManager.getInstance().getConfig();

		this.panelW = Math.min(350, this.width - 24);
		this.panelH = 216;
		this.panelX = (this.width - this.panelW) / 2;
		this.panelY = Math.max(16, (this.height - this.panelH) / 2);

		int innerX = this.panelX + 12;
		int innerW = this.panelW - 24;
		int halfGap = 6;
		int halfW1 = (innerW - halfGap) / 2;
		int halfW2 = innerW - halfW1 - halfGap;

		int row1Y = this.panelY + 52;
		int row2Y = row1Y + 24;

		this.ownNametagButton = addRenderableWidget(Button.builder(
						getOwnNametagLabel(),
						btn -> {
							cfg.setShowOwnNametag(!cfg.isShowOwnNametag());
							ConfigManager.getInstance().save();
							refreshButtons();
						}
				)
				.bounds(innerX, row1Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.settings.own_nametag.tooltip")))
				.build());

		this.modBadgeButton = addRenderableWidget(Button.builder(
						getModBadgeLabel(),
						btn -> {
							cfg.setShowModBadge(!cfg.isShowModBadge());
							ConfigManager.getInstance().save();
							refreshButtons();
						}
				)
				.bounds(innerX + halfW1 + halfGap, row1Y, halfW2, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.settings.mod_badge.tooltip")))
				.build());

		this.chatHeadsButton = addRenderableWidget(Button.builder(
						getChatHeadsLabel(),
						btn -> {
							cfg.setShowChatHeads(!cfg.isShowChatHeads());
							ConfigManager.getInstance().save();
							refreshButtons();
						}
				)
				.bounds(innerX, row2Y, halfW1, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.button.chat_heads.tooltip")))
				.build());

		this.syncEnabledButton = addRenderableWidget(Button.builder(
						getSyncEnabledLabel(),
						btn -> {
							cfg.setMultiplayerSyncEnabled(!cfg.isMultiplayerSyncEnabled());
							ConfigManager.getInstance().save();
							if (cfg.isMultiplayerSyncEnabled()) {
								CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
								CloudflareSyncManager.getInstance().forceRefreshOnlinePlayers();
							}
							refreshButtons();
						}
				)
				.bounds(innerX + halfW1 + halfGap, row2Y, halfW2, 20)
				.tooltip(Tooltip.create(Component.translatable("gui.cgrknshdskins.settings.sync_toggle.tooltip")))
				.build());

		int urlBoxY = row2Y + 40;
		this.workerUrlBox = addRenderableWidget(new EditBox(
				this.font,
				innerX,
				urlBoxY,
				innerW,
				20,
				Component.translatable("gui.cgrknshdskins.settings.worker_url")
		));
		this.workerUrlBox.setMaxLength(256);
		this.workerUrlBox.setHint(Component.literal("https://cgrkns-cosmetics-sync.<account>.workers.dev"));
		this.workerUrlBox.setValue(cfg.getSyncApiUrl());

		int bottomButtonsY = this.panelY + this.panelH - 28;
		this.testSyncButton = addRenderableWidget(Button.builder(
						Component.translatable("gui.cgrknshdskins.settings.test_and_sync"),
						btn -> saveAndTestConnection()
				)
				.bounds(innerX, bottomButtonsY, halfW1, 20)
				.build());

		addRenderableWidget(Button.builder(
						CommonComponents.GUI_DONE,
						btn -> saveAndClose()
				)
				.bounds(innerX + halfW1 + halfGap, bottomButtonsY, halfW2, 20)
				.build());

		refreshButtons();
	}

	private void refreshButtons() {
		if (this.ownNametagButton != null) {
			this.ownNametagButton.setMessage(getOwnNametagLabel());
		}
		if (this.modBadgeButton != null) {
			this.modBadgeButton.setMessage(getModBadgeLabel());
		}
		if (this.chatHeadsButton != null) {
			this.chatHeadsButton.setMessage(getChatHeadsLabel());
		}
		if (this.syncEnabledButton != null) {
			this.syncEnabledButton.setMessage(getSyncEnabledLabel());
		}
	}

	private Component getOwnNametagLabel() {
		boolean on = ConfigManager.getInstance().getConfig().isShowOwnNametag();
		return Component.translatable(on
				? "gui.cgrknshdskins.settings.own_nametag.on"
				: "gui.cgrknshdskins.settings.own_nametag.off");
	}

	private Component getModBadgeLabel() {
		boolean on = ConfigManager.getInstance().getConfig().isShowModBadge();
		return Component.translatable(on
				? "gui.cgrknshdskins.settings.mod_badge.on"
				: "gui.cgrknshdskins.settings.mod_badge.off");
	}

	private Component getChatHeadsLabel() {
		boolean on = ConfigManager.getInstance().getConfig().isShowChatHeads();
		return Component.translatable(on
				? "gui.cgrknshdskins.button.chat_heads.on"
				: "gui.cgrknshdskins.button.chat_heads.off");
	}

	private Component getSyncEnabledLabel() {
		boolean on = ConfigManager.getInstance().getConfig().isMultiplayerSyncEnabled();
		return Component.translatable(on
				? "gui.cgrknshdskins.settings.sync_toggle.on"
				: "gui.cgrknshdskins.settings.sync_toggle.off");
	}

	private void persistUrlInput() {
		if (this.workerUrlBox != null) {
			ModConfig cfg = ConfigManager.getInstance().getConfig();
			cfg.setSyncApiUrl(this.workerUrlBox.getValue());
			ConfigManager.getInstance().save();
		}
	}

	private void saveAndTestConnection() {
		persistUrlInput();
		String url = CloudflareSyncManager.getInstance().getEffectiveApiUrl();
		this.statusText = Component.translatable("gui.cgrknshdskins.settings.testing").getString();
		this.statusColor = VanillaUiDrawHelper.TEXT_YELLOW;
		if (this.testSyncButton != null) {
			this.testSyncButton.active = false;
		}

		CloudflareSyncManager.getInstance().testConnectionAsync(url, res -> {
			if (this.testSyncButton != null) {
				this.testSyncButton.active = true;
			}
			this.statusText = res.message();
			this.statusColor = res.ok() ? VanillaUiDrawHelper.TEXT_GREEN : VanillaUiDrawHelper.TEXT_RED;
			if (res.ok()) {
				CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
				CloudflareSyncManager.getInstance().forceRefreshOnlinePlayers();
			}
		});
	}

	private void saveAndClose() {
		persistUrlInput();
		if (CloudflareSyncManager.getInstance().isSyncActive()) {
			CloudflareSyncManager.getInstance().publishLocalCosmeticsAsync();
			CloudflareSyncManager.getInstance().forceRefreshOnlinePlayers();
		}
		onClose();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		VanillaUiDrawHelper.drawVanillaPanel(graphics, this.panelX, this.panelY, this.panelW, this.panelH);
		graphics.centeredText(this.font, this.title, this.panelX + this.panelW / 2, this.panelY + 8, VanillaUiDrawHelper.TEXT_WHITE);

		// Live in-GUI preview box showing how the player's 3D Nametag + Pixel-Art Blue Star Emblem looks!
		int previewBoxW = 190;
		int previewBoxH = 20;
		int previewBoxX = this.panelX + (this.panelW - previewBoxW) / 2;
		int previewBoxY = this.panelY + 23;
		VanillaUiDrawHelper.drawSunkenBox(graphics, previewBoxX, previewBoxY, previewBoxW, previewBoxH);

		String playerName = (this.minecraft != null && this.minecraft.getUser() != null)
				? this.minecraft.getUser().getName()
				: "Player";
		Component sampleName = ConfigManager.getInstance().getConfig().isShowModBadge()
				? Component.empty()
						.append(NametagBadgeHelper.createBadgeComponent())
						.append(Component.literal(" " + playerName))
				: Component.literal(playerName);
		graphics.centeredText(this.font, sampleName, previewBoxX + previewBoxW / 2, previewBoxY + 6, VanillaUiDrawHelper.TEXT_WHITE);

		// Cloudflare R2 Worker URL label
		Component urlHeader = Component.translatable("gui.cgrknshdskins.settings.worker_url");
		graphics.text(this.font, urlHeader, this.panelX + 12, this.panelY + 104, VanillaUiDrawHelper.TEXT_GRAY, true);

		// Status / online synced players feedback line
		int statusY = this.panelY + 150;
		String shownStatus = !this.statusText.isEmpty()
				? this.statusText
				: Component.translatable(
						"gui.cgrknshdskins.settings.online_synced",
						CloudflareSyncManager.getInstance().getSyncedModUsersOnlineCount()
				).getString();
		String clippedStatus = this.font.plainSubstrByWidth(shownStatus, this.panelW - 24);
		graphics.centeredText(this.font, clippedStatus, this.panelX + this.panelW / 2, statusY, this.statusColor);

		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}
}
