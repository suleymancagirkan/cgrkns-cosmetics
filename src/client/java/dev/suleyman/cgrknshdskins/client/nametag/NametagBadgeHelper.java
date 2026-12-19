package dev.suleyman.cgrknshdskins.client.nametag;

import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.config.ModConfig;
import dev.suleyman.cgrknshdskins.sync.CloudflareSyncManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.UUID;

/**
 * Provides 3rd-person local player nametag visibility and prepends the custom 16x16 pixel-art
 * Cgrkn's Cosmetics Royal Crown & Diamond emblem (\uE001 in cgrknshdskins:badge font) next to
 * the nametags and tab-list names of all players using Cgrkn's Cosmetics.
 */
public final class NametagBadgeHelper {
	public static final String BADGE_CHAR = "\uE001";
	private static final FontDescription BADGE_FONT = new FontDescription.Resource(CgrknSHdSkins.id("badge"));
	private static final Style BADGE_STYLE = Style.EMPTY
			.withFont(BADGE_FONT)
			.withColor(ChatFormatting.WHITE)
			.withBold(false)
			.withItalic(false)
			.withUnderlined(false)
			.withStrikethrough(false)
			.withObfuscated(false);

	private NametagBadgeHelper() {
	}

	public static boolean isOwnNametagEnabled() {
		return ConfigManager.getInstance().getConfig().isShowOwnNametag();
	}

	public static boolean shouldDisplayModBadgeForPlayer(UUID playerUuid) {
		if (playerUuid == null) {
			return false;
		}
		ModConfig cfg = ConfigManager.getInstance().getConfig();
		if (!cfg.isShowModBadge()) {
			return false;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc != null && mc.isLocalPlayer(playerUuid)) {
			return true;
		}
		return CloudflareSyncManager.getInstance().isRemoteModUser(playerUuid);
	}

	public static MutableComponent createBadgeComponent() {
		return Component.literal(BADGE_CHAR).setStyle(BADGE_STYLE);
	}

	public static Component decorateNameWithBadgeIfModUser(UUID playerUuid, Component originalName) {
		if (originalName == null || !shouldDisplayModBadgeForPlayer(playerUuid)) {
			return originalName;
		}
		if (originalName.getString().contains(BADGE_CHAR)) {
			return originalName;
		}
		return Component.empty()
				.append(createBadgeComponent())
				.append(Component.literal(" "))
				.append(originalName);
	}
}
