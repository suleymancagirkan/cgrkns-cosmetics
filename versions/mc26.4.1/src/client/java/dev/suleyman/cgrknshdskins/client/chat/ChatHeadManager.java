package dev.suleyman.cgrknshdskins.client.chat;

import com.mojang.authlib.GameProfile;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.ChatType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.objects.PlayerSprite;
import net.minecraft.world.item.component.ResolvableProfile;

import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Prepends Minecraft 26.4.1's native PlayerSprite (2D face + hat glyph) directly onto player chat
 * Components, ensuring full compatibility with ImmediatelyFast, TRender, Sodium, line wrapping,
 * and local/synced HD skins via PlayerSkinRenderCacheMixin.
 */
public final class ChatHeadManager {
	private static GameProfile pendingSenderProfile;

	private ChatHeadManager() {
	}

	public static boolean isEnabled() {
		return ConfigManager.getInstance().getConfig().isShowChatHeads();
	}

	public static void setPendingSenderProfile(GameProfile profile) {
		pendingSenderProfile = profile;
	}

	public static void setPendingSenderFromBoundChat(ChatType.Bound boundChatType) {
		if (boundChatType == null || boundChatType.name() == null) {
			return;
		}
		String senderName = stripFormattingCodes(boundChatType.name().getString()).trim();
		if (!senderName.isEmpty()) {
			pendingSenderProfile = findProfileByUsername(senderName);
		}
	}

	public static void clearPendingSender() {
		pendingSenderProfile = null;
	}

	public static Component prependPlayerHeadIfApplicable(Component original) {
		GameProfile captured = pendingSenderProfile;
		pendingSenderProfile = null;

		if (original == null || !isEnabled()) {
			return original;
		}

		GameProfile sender = captured != null ? captured : detectSenderProfileFromContent(original);
		if (sender == null) {
			return original;
		}

		// Force pure white style on the PlayerSprite glyph so outer chat color styles never tint the face colors
		MutableComponent headSprite = Component.object(
				new PlayerSprite(ResolvableProfile.createResolved(sender), true)
		).withStyle(Style.EMPTY.withColor(ChatFormatting.WHITE).withBold(false).withItalic(false));

		return Component.empty()
				.append(headSprite)
				.append(Component.literal(" "))
				.append(original);
	}

	private static GameProfile findProfileByUsername(String username) {
		if (username == null || username.isBlank()) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return null;
		}

		if (mc.player != null && mc.player.getGameProfile() != null
				&& username.equalsIgnoreCase(mc.player.getGameProfile().name())) {
			return mc.player.getGameProfile();
		}

		ClientPacketListener connection = mc.getConnection();
		if (connection != null) {
			PlayerInfo exact = connection.getPlayerInfo(username);
			if (exact != null && exact.getProfile() != null) {
				return exact.getProfile();
			}
			for (PlayerInfo info : connection.getOnlinePlayers()) {
				if (info.getProfile() != null && username.equalsIgnoreCase(info.getProfile().name())) {
					return info.getProfile();
				}
			}
		}

		if (mc.getUser() != null && username.equalsIgnoreCase(mc.getUser().getName())) {
			return new GameProfile(mc.getUser().getProfileId(), mc.getUser().getName());
		}
		return null;
	}

	private static GameProfile detectSenderProfileFromContent(Component content) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return null;
		}

		// 1. Check Style insertion (vanilla & many server chat plugins attach the exact username here)
		AtomicReference<String> insertionName = new AtomicReference<>();
		content.visitWithoutResult((style, text) -> {
			if (style != null && style.getInsertion() != null && !style.getInsertion().isBlank()) {
				insertionName.set(style.getInsertion().trim());
				return FormattedText.STOP_ITERATION;
			}
			return Optional.empty();
		}, content.getStyle());

		if (insertionName.get() != null) {
			GameProfile byInsertion = findProfileByUsername(insertionName.get());
			if (byInsertion != null) {
				return byInsertion;
			}
		}

		// 2. Match online player names (or local player) inside chat prefix before ':', '>', or '»'
		String plain = stripFormattingCodes(content.getString());
		int delimIdx = findChatDelimiterIndex(plain);
		if (delimIdx <= 0) {
			return null;
		}

		String prefix = plain.substring(0, delimIdx + 1);

		if (mc.player != null && mc.player.getGameProfile() != null) {
			String localName = mc.player.getGameProfile().name();
			if (localName != null && containsWholeUsername(prefix, localName)) {
				return mc.player.getGameProfile();
			}
		}

		ClientPacketListener connection = mc.getConnection();
		if (connection == null) {
			return null;
		}

		GameProfile bestProfile = null;
		int bestLen = 0;
		for (PlayerInfo info : connection.getOnlinePlayers()) {
			if (info.getProfile() == null || info.getProfile().name() == null) {
				continue;
			}
			String name = info.getProfile().name();
			if (name.length() < 2 || name.length() <= bestLen) {
				continue;
			}
			if (containsWholeUsername(prefix, name)) {
				bestProfile = info.getProfile();
				bestLen = name.length();
			}
		}
		return bestProfile;
	}

	private static String stripFormattingCodes(String input) {
		if (input == null || input.isEmpty()) {
			return "";
		}
		StringBuilder sb = new StringBuilder(input.length());
		for (int i = 0; i < input.length(); i++) {
			char c = input.charAt(i);
			if (c == '§' && i + 1 < input.length()) {
				i++;
				continue;
			}
			sb.append(c);
		}
		return sb.toString();
	}

	private static int findChatDelimiterIndex(String plain) {
		int limit = Math.min(plain.length(), 72);
		for (int i = 0; i < limit; i++) {
			char c = plain.charAt(i);
			if (c == ':' || c == '>' || c == '»') {
				return i;
			}
		}
		return -1;
	}

	private static boolean containsWholeUsername(String prefix, String username) {
		int idx = prefix.indexOf(username);
		while (idx >= 0) {
			boolean leftBoundary = (idx == 0) || !isUsernameChar(prefix.charAt(idx - 1));
			int end = idx + username.length();
			boolean rightBoundary = (end >= prefix.length()) || !isUsernameChar(prefix.charAt(end));
			if (leftBoundary && rightBoundary) {
				return true;
			}
			idx = prefix.indexOf(username, idx + 1);
		}
		return false;
	}

	private static boolean isUsernameChar(char c) {
		return (c >= 'a' && c <= 'z')
				|| (c >= 'A' && c <= 'Z')
				|| (c >= '0' && c <= '9')
				|| c == '_';
	}
}
