package dev.suleyman.cgrknshdskins.client.chat;

import dev.suleyman.cgrknshdskins.config.ConfigManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Resolves chat message senders (both signed vanilla chat and server-formatted chat lines)
 * and renders crisp 8x8 2D player face + hat icons aligned with chat text and fade opacity.
 * Automatically reflects local and synced HD skins via PlayerInfo / LocalPlayer.getSkin().
 */
public final class ChatHeadManager {
	public static final int HEAD_SIZE = 8;
	public static final int HEAD_GAP = 2;
	public static final int HEAD_INDENT = HEAD_SIZE + HEAD_GAP;

	private static final Map<GuiMessage, UUID> MESSAGE_SENDERS = Collections.synchronizedMap(new WeakHashMap<>());
	private static final Set<GuiMessage.Line> FIRST_LINES = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

	private static UUID pendingSenderUuid;
	private static GuiMessage currentSplittingMessage;
	private static boolean nextLineIsFirst;
	private static GuiMessage.Line currentRenderingLine;

	private ChatHeadManager() {
	}

	public static boolean isEnabled() {
		return ConfigManager.getInstance().getConfig().isShowChatHeads();
	}

	public static void setPendingSender(UUID senderUuid) {
		pendingSenderUuid = senderUuid;
	}

	public static void clearPendingSender() {
		pendingSenderUuid = null;
	}

	public static void onGuiMessageCreated(GuiMessage message) {
		if (message == null) {
			return;
		}
		UUID resolved = pendingSenderUuid;
		pendingSenderUuid = null;

		if (resolved == null) {
			resolved = detectSenderFromContent(message.content());
		}
		if (resolved != null) {
			MESSAGE_SENDERS.put(message, resolved);
		}
	}

	public static void beginSplittingMessage(GuiMessage message) {
		currentSplittingMessage = message;
		nextLineIsFirst = true;
	}

	public static void endSplittingMessage() {
		currentSplittingMessage = null;
		nextLineIsFirst = false;
	}

	public static void onLineCreated(GuiMessage.Line line) {
		if (line != null && currentSplittingMessage != null && line.parent() == currentSplittingMessage && nextLineIsFirst) {
			FIRST_LINES.add(line);
			nextLineIsFirst = false;
		}
	}

	public static boolean hasHead(GuiMessage message) {
		return isEnabled() && message != null && MESSAGE_SENDERS.containsKey(message);
	}

	public static void setCurrentRenderingLine(GuiMessage.Line line) {
		currentRenderingLine = line;
	}

	public static int getCurrentLineIndent() {
		if (!isEnabled() || currentRenderingLine == null) {
			return 0;
		}
		return MESSAGE_SENDERS.containsKey(currentRenderingLine.parent()) ? HEAD_INDENT : 0;
	}

	public static void renderHeadIfFirstLine(GuiGraphicsExtractor graphics, int y, float opacity) {
		if (!isEnabled() || graphics == null || currentRenderingLine == null || opacity <= 1.0E-4f) {
			return;
		}
		if (!FIRST_LINES.contains(currentRenderingLine)) {
			return;
		}

		UUID senderId = MESSAGE_SENDERS.get(currentRenderingLine.parent());
		if (senderId == null) {
			return;
		}

		Identifier skinTexture = resolveSkinTexture(senderId);
		if (skinTexture == null) {
			return;
		}

		int tint = ARGB.white(Math.clamp(opacity, 0.0f, 1.0f));
		// Base face UV (8..16, 8..16) in 64x64 normalized UV coordinates — works cleanly up to 2048x2048 HD skins
		graphics.blit(GuiPipeline.TEXTURED, skinTexture, 0, y, 8.0f, 8.0f, HEAD_SIZE, HEAD_SIZE, 64, 64, tint);
		// Outer hat layer UV (40..48, 8..16)
		graphics.blit(GuiPipeline.TEXTURED, skinTexture, 0, y, 40.0f, 8.0f, HEAD_SIZE, HEAD_SIZE, 64, 64, tint);
	}

	private static Identifier resolveSkinTexture(UUID senderUuid) {
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return null;
		}

		if (mc.player != null && mc.isLocalPlayer(senderUuid)) {
			PlayerSkin localSkin = mc.player.getSkin();
			if (localSkin != null && localSkin.body() != null) {
				return localSkin.body().texturePath();
			}
		}

		ClientPacketListener connection = mc.getConnection();
		if (connection != null) {
			PlayerInfo info = connection.getPlayerInfo(senderUuid);
			if (info != null) {
				PlayerSkin skin = info.getSkin();
				if (skin != null && skin.body() != null) {
					return skin.body().texturePath();
				}
			}
		}
		return null;
	}

	/**
	 * Fallback sender detection for server-formatted / disguised chat messages
	 * (e.g. "<Player> hi", "[VIP] Player: hi", "Player » hi") by inspecting Component insertions
	 * and matching online player names in the chat prefix before ':', '>', or '»'.
	 */
	private static UUID detectSenderFromContent(Component content) {
		if (content == null) {
			return null;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null) {
			return null;
		}
		ClientPacketListener connection = mc.getConnection();
		if (connection == null) {
			return null;
		}

		// 1. Check Style insertion (vanilla & many chat plugins attach the exact sender username as insertion)
		AtomicReference<String> insertionName = new AtomicReference<>();
		content.visitWithoutResult((style, text) -> {
			if (style != null && style.getInsertion() != null && !style.getInsertion().isBlank()) {
				insertionName.set(style.getInsertion().trim());
				return FormattedText.STOP_ITERATION;
			}
			return Optional.empty();
		}, content.getStyle());

		if (insertionName.get() != null) {
			PlayerInfo byInsertion = connection.getPlayerInfo(insertionName.get());
			if (byInsertion != null && byInsertion.getProfile() != null) {
				return byInsertion.getProfile().id();
			}
		}

		// 2. Match online player names inside the chat prefix (before ':', '>', or '»')
		String plain = stripFormattingCodes(content.getString());
		int delimIdx = findChatDelimiterIndex(plain);
		if (delimIdx <= 0) {
			return null;
		}

		String prefix = plain.substring(0, delimIdx + 1);
		PlayerInfo bestMatch = null;
		int bestNameLen = 0;

		for (PlayerInfo info : connection.getOnlinePlayers()) {
			if (info.getProfile() == null || info.getProfile().name() == null) {
				continue;
			}
			String name = info.getProfile().name();
			if (name.length() < 3 || name.length() <= bestNameLen) {
				continue;
			}
			if (containsWholeUsername(prefix, name)) {
				bestMatch = info;
				bestNameLen = name.length();
			}
		}

		return bestMatch != null ? bestMatch.getProfile().id() : null;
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
		int limit = Math.min(plain.length(), 64);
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
