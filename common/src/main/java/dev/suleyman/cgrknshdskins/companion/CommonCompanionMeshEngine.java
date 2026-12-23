package dev.suleyman.cgrknshdskins.companion;

import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine.TransformedQuadSink;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.List;

/**
 * Pure Java 21 + JOML 3D Floating Animated Mini-Figurine Companion Engine
 * shared across Minecraft 1.21 through 26.4.1, 3D Photo Studio, and the 3D Wardrobe Room.
 *
 * <p>Emits quads in {@code PlayerModel.body} local block space ({@code 1.0F = 16} model pixels,
 * {@code +Y} downward, {@code -Z} forward, {@code -X} player right shoulder, {@code +X} player left shoulder).</p>
 */
public final class CommonCompanionMeshEngine {
	private static final long START_NANOS = System.nanoTime();
	public static final String CREATURES_ATLAS_REL_PATH = "textures/companions/creatures.png";

	public record PresetCompanionSpec(
			String id,
			String displayName,
			String translationKey,
			CompanionStyle style,
			int iconTileIndex,
			int defaultAccentRgb
	) {
	}

	public static final List<PresetCompanionSpec> PRESETS = List.of(
			new PresetCompanionSpec("preset:mini_me", "Mini Ben", "gui.cgrknshdskins.companions.preset.mini_me", CompanionStyle.MINI_PLAYER, -1, 0x38B8FF),
			new PresetCompanionSpec("preset:mini_dragon", "Mini Ejderha", "gui.cgrknshdskins.companions.preset.mini_dragon", CompanionStyle.MINI_DRAGON, 0, 0xEE2B3B),
			new PresetCompanionSpec("preset:spirit_phoenix", "Ateş Ankası", "gui.cgrknshdskins.companions.preset.spirit_phoenix", CompanionStyle.SPIRIT_PHOENIX, 1, 0xFF9E2C),
			new PresetCompanionSpec("preset:arcane_orb", "Büyü Küresi", "gui.cgrknshdskins.companions.preset.arcane_orb", CompanionStyle.ARCANE_ORB, 2, 0x5CE1FF),
			new PresetCompanionSpec("preset:fairy_axolotl", "Uçan Axolotl", "gui.cgrknshdskins.companions.preset.fairy_axolotl", CompanionStyle.FAIRY_AXOLOTL, 3, 0xFF7EB6)
	);

	// UV Swatches in 64x64 creatures.png
	private record UvRect(float u0, float v0, float u1, float v1) {
		static UvRect px64(int x0, int y0, int x1, int y1) {
			return new UvRect((x0 + 0.12F) / 64.0F, (y0 + 0.12F) / 64.0F, (x1 - 0.12F) / 64.0F, (y1 - 0.12F) / 64.0F);
		}
	}

	private static final UvRect UV_PRIMARY_SCALES = UvRect.px64(0, 0, 16, 16);
	private static final UvRect UV_SECONDARY_BELLY = UvRect.px64(16, 0, 32, 16);
	private static final UvRect UV_IVORY_HORN = UvRect.px64(32, 0, 40, 8);
	private static final UvRect UV_GLOW_CORE = UvRect.px64(40, 0, 48, 8);
	private static final UvRect UV_AXOLOTL_FACE = UvRect.px64(32, 8, 40, 16);
	private static final UvRect UV_DRAGON_FACE = UvRect.px64(40, 8, 48, 16);
	private static final UvRect UV_RUNE_RING = UvRect.px64(48, 0, 64, 16);
	private static final UvRect UV_FAIRY_WING = UvRect.px64(0, 16, 16, 32);
	private static final UvRect UV_FEATHER_PLUME = UvRect.px64(16, 16, 32, 32);

	private static volatile BufferedImage cachedCreaturesImage;

	private CommonCompanionMeshEngine() {
	}

	public static PresetCompanionSpec findPreset(String id) {
		if (id == null || id.isBlank()) {
			return null;
		}
		String trimmed = id.trim();
		for (PresetCompanionSpec p : PRESETS) {
			if (p.id().equals(trimmed)) {
				return p;
			}
		}
		return null;
	}

	public static CompanionStyle resolveStyle(String companionId) {
		if (companionId == null || companionId.isBlank()) {
			return CompanionStyle.MINI_PLAYER;
		}
		PresetCompanionSpec p = findPreset(companionId);
		if (p != null) {
			return p.style();
		}
		// Custom uploaded or remote synced PNGs are rendered as animated Chibi Mini-Character dolls!
		return CompanionStyle.MINI_PLAYER;
	}

	public static BufferedImage loadCreaturesAtlasImage() {
		BufferedImage existing = cachedCreaturesImage;
		if (existing != null) {
			return existing;
		}
		String path = "/assets/" + CosmeticsCore.MOD_ID + "/" + CREATURES_ATLAS_REL_PATH;
		try (InputStream in = CommonCompanionMeshEngine.class.getResourceAsStream(path)) {
			if (in != null) {
				BufferedImage loaded = ImageIO.read(in);
				cachedCreaturesImage = loaded;
				return loaded;
			}
		} catch (Exception e) {
			CosmeticsCore.LOGGER.warn("Failed to read companion creatures atlas {}", path, e);
		}
		return null;
	}

	private static double resolveTimeSeconds(Double fixedTimeSecOverride) {
		return fixedTimeSecOverride != null
				? fixedTimeSecOverride
				: (System.nanoTime() - START_NANOS) * 1.0e-9D;
	}

	private static float smoothMoveSpeed(float rawWalkAnimSpeed) {
		float clamped = Math.min(1.0F, Math.max(0.0F, rawWalkAnimSpeed));
		if (clamped <= 0.06F) {
			return 0.0F;
		}
		float norm = (clamped - 0.06F) / 0.94F;
		return norm * norm * (3.0F - 2.0F * norm);
	}

	/**
	 * Computes the root transform of the floating companion in {@code PlayerModel.body} block space
	 * ({@code 1.0 = 16} model pixels) before applying model-pixel geometry scale.
	 */
	private static Matrix4f buildCompanionRootInBodyBlockSpace(
			CompanionRenderSettings settings,
			double t,
			float moveSpeed,
			float glideFactor,
			boolean crouching,
			float headYawRad,
			float headPitchRad
	) {
		CompanionAnchorSide anchor = settings.anchorSide();
		float userScale = settings.scale();

		float hoverBobY = (float) Math.sin(t * 2.35D) * 0.045F;
		float swayX = (float) Math.cos(t * 1.55D) * 0.028F;
		float swayZ = (float) Math.sin(t * 1.85D) * 0.032F;

		float baseX;
		float baseY = (crouching ? -0.34F : -0.46F) + hoverBobY;
		float baseZ;
		float orbitFacingYaw;

		if (anchor == CompanionAnchorSide.ORBIT) {
			double angle = t * 0.95D;
			float radius = crouching ? 0.56F : 0.66F;
			baseX = (float) Math.cos(angle) * radius;
			baseZ = (float) Math.sin(angle) * radius;
			baseY = (crouching ? -0.42F : -0.54F) + (float) Math.sin(angle * 2.0D) * 0.04F;
			// Face along tangent/forward blend
			orbitFacingYaw = (float) (-angle + Math.PI * 0.18D);
		} else {
			float sideSign = (anchor == CompanionAnchorSide.LEFT) ? 1.0F : -1.0F; // -X = player right, +X = player left
			baseX = sideSign * (crouching ? 0.48F : 0.58F) + swayX;
			baseZ = -0.10F + swayZ + moveSpeed * 0.10F;
			orbitFacingYaw = sideSign * -0.22F + headYawRad * 0.55F;
		}

		float forwardLean = moveSpeed * 0.34F + glideFactor * 0.65F + headPitchRad * 0.25F;
		float bankRoll = (float) Math.sin(t * 1.9D) * 0.06F;

		// Scale: 1 chibi pixel = (1 / 16) * 0.34 * userScale blocks
		float pixelToBlock = (1.0F / 16.0F) * 0.34F * userScale;

		return new Matrix4f()
				.translate(baseX, baseY, baseZ)
				.rotateY(orbitFacingYaw)
				.rotateX(forwardLean)
				.rotateZ(bankRoll)
				.scale(pixelToBlock);
	}

	/**
	 * Pass 1 (only needed when {@code resolveStyle(settings.companionId()) == MINI_PLAYER}):
	 * Emits the Chibi Mini-Player body + 3D outer layers sampled from the bound HD player/custom skin texture.
	 */
	public static void emitMiniPlayerSkinQuadsInBodySpace(
			CompanionRenderSettings settings,
			boolean slimArms,
			boolean crouching,
			float rawWalkAnimSpeed,
			float walkAnimPos,
			float fallFlyingTicks,
			float headYawRad,
			float headPitchRad,
			Double fixedTimeSecOverride,
			TransformedQuadSink sink
	) {
		if (settings == null || settings.isEmpty() || resolveStyle(settings.companionId()) != CompanionStyle.MINI_PLAYER) {
			return;
		}
		double t = resolveTimeSeconds(fixedTimeSecOverride);
		float moveSpeed = smoothMoveSpeed(rawWalkAnimSpeed);
		float glideFactor = Math.min(1.0F, Math.max(0.0F, fallFlyingTicks / 8.0F));

		Matrix4f root = buildCompanionRootInBodyBlockSpace(settings, t, moveSpeed, glideFactor, crouching, headYawRad, headPitchRad);

		// Cute idle wave cycle: every 6 seconds, waves right hand cheerfully for 1.8 seconds when standing still!
		double cycle = t % 6.0D;
		float waveBlend = (moveSpeed < 0.12F && glideFactor < 0.1F && cycle > 1.2D && cycle < 3.2D)
				? (float) Math.sin(((cycle - 1.2D) / 2.0D) * Math.PI)
				: 0.0F;

		float lookYaw = (float) Math.sin(t * 1.3D) * 0.20F;
		float lookPitch = (float) Math.cos(t * 1.7D) * 0.10F - glideFactor * 0.45F;

		// 1) Expressive Chibi Head (1.30x oversized for adorable mini-figurine look!) + 3D Hat
		Matrix4f headMat = new Matrix4f(root).scale(1.30F).rotateY(lookYaw).rotateX(lookPitch);
		emitSkinBox(sink, headMat, 0, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F);
		emitSkinBox(sink, headMat, 32, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.48F);

		// 2) Torso + 3D Jacket
		emitSkinBox(sink, root, 16, 16, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
		emitSkinBox(sink, root, 16, 32, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F);

		// 3) Animated Arms + 3D Sleeves
		int armW = slimArms ? 3 : 4;
		float rBoxX = slimArms ? -2.0F : -3.0F;
		float flySwing = (float) Math.sin(t * 3.1D) * 0.16F + moveSpeed * (float) Math.cos(walkAnimPos * 0.66F) * 0.55F;

		float rArmX = -2.45F * waveBlend + (1.0F - waveBlend) * (flySwing + glideFactor * 0.55F);
		float rArmZ = (-0.22F - (float) Math.abs(Math.sin(t * 3.0D)) * 0.10F) * (1.0F - waveBlend)
				+ waveBlend * (-0.45F + (float) Math.sin(t * 11.5D) * 0.38F);
		Matrix4f rArmMat = new Matrix4f(root).translate(-5.0F, 2.0F, 0.0F).rotateX(rArmX).rotateZ(rArmZ);
		emitSkinBox(sink, rArmMat, 40, 16, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.0F);
		emitSkinBox(sink, rArmMat, 40, 32, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.25F);

		float lArmX = -flySwing + glideFactor * 0.55F;
		float lArmZ = 0.22F + (float) Math.abs(Math.sin(t * 3.0D)) * 0.10F;
		Matrix4f lArmMat = new Matrix4f(root).translate(5.0F, 2.0F, 0.0F).rotateX(lArmX).rotateZ(lArmZ);
		emitSkinBox(sink, lArmMat, 32, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.0F);
		emitSkinBox(sink, lArmMat, 48, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.25F);

		// 4) Animated Dangling Legs + 3D Pants
		float legKick = (float) Math.sin(t * 2.8D) * 0.18F + moveSpeed * 0.35F;
		Matrix4f rLegMat = new Matrix4f(root).translate(-1.9F, 12.0F, 0.0F).rotateX(0.18F + legKick).rotateZ(-0.06F);
		emitSkinBox(sink, rLegMat, 0, 16, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
		emitSkinBox(sink, rLegMat, 0, 32, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);

		Matrix4f lLegMat = new Matrix4f(root).translate(1.9F, 12.0F, 0.0F).rotateX(0.18F - legKick).rotateZ(0.06F);
		emitSkinBox(sink, lLegMat, 16, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
		emitSkinBox(sink, lLegMat, 0, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);
	}

	/**
	 * Pass 2 (always sampled from {@code textures/companions/creatures.png}):
	 * - For {@code MINI_PLAYER}: emits fluttering tinted mini fairy wings & a floating halo ring!
	 * - For {@code MINI_DRAGON}, {@code SPIRIT_PHOENIX}, {@code ARCANE_ORB}, {@code FAIRY_AXOLOTL}:
	 *   emits the full articulated 3D creature figurine!
	 */
	public static void emitCreatureOrAccentQuadsInBodySpace(
			CompanionRenderSettings settings,
			boolean crouching,
			float rawWalkAnimSpeed,
			float walkAnimPos,
			float fallFlyingTicks,
			float headYawRad,
			float headPitchRad,
			Double fixedTimeSecOverride,
			TransformedQuadSink sink
	) {
		if (settings == null || settings.isEmpty()) {
			return;
		}
		CompanionStyle style = resolveStyle(settings.companionId());
		double t = resolveTimeSeconds(fixedTimeSecOverride);
		float moveSpeed = smoothMoveSpeed(rawWalkAnimSpeed);
		float glideFactor = Math.min(1.0F, Math.max(0.0F, fallFlyingTicks / 8.0F));

		Matrix4f root = buildCompanionRootInBodyBlockSpace(settings, t, moveSpeed, glideFactor, crouching, headYawRad, headPitchRad);
		int primary = settings.resolveArgbColor();
		int secondary = CommonWingMeshEngine.blendDarkMembraneTint(primary);

		switch (style) {
			case MINI_PLAYER -> emitMiniPlayerFairyWingsAndHalo(sink, root, t, moveSpeed, primary);
			case MINI_DRAGON -> emitMiniDragon(sink, root, t, moveSpeed, primary, secondary);
			case SPIRIT_PHOENIX -> emitSpiritPhoenix(sink, root, t, moveSpeed, primary, secondary);
			case ARCANE_ORB -> emitArcaneOrb(sink, root, t, primary, secondary);
			case FAIRY_AXOLOTL -> emitFairyAxolotl(sink, root, t, moveSpeed, primary, secondary);
		}
	}

	private static void emitMiniPlayerFairyWingsAndHalo(TransformedQuadSink sink, Matrix4f root, double t, float moveSpeed, int tint) {
		// Spinning miniature rune halo above chibi head (head top is around y = -10.8)
		Matrix4f haloMat = new Matrix4f(root)
				.translate(0.0F, -12.4F, 0.0F)
				.rotateY((float) (t * 1.9D))
				.rotateX(0.14F);
		emitDoubleSidedPlateZ(sink, haloMat, UV_RUNE_RING, -4.2F, -4.2F, 8.4F, 8.4F, true, tint);

		// Fast-fluttering mini fairy wings on Mini-Me's back (z = +2.3)
		float flap = 0.42F + (float) Math.sin(t * (9.5D + moveSpeed * 5.0D)) * 0.34F;
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f wingMat = new Matrix4f(root)
					.translate(side * 1.0F, 2.2F, 2.35F)
					.rotateZ(side * -0.18F)
					.rotateY(side * -flap);
			if (side > 0) {
				emitSwatchBox(sink, wingMat, UV_FAIRY_WING, 0.0F, -3.5F, -0.35F, 8.5F, 8.0F, 0.7F, tint);
			} else {
				Matrix4f mirror = new Matrix4f(wingMat).rotateY((float) Math.PI);
				emitSwatchBox(sink, mirror, UV_FAIRY_WING, -8.5F, -3.5F, -0.35F, 8.5F, 8.0F, 0.7F, tint);
			}
		}
	}

	private static void emitMiniDragon(TransformedQuadSink sink, Matrix4f root, double t, float moveSpeed, int primary, int dark) {
		// Center dragon around y = +2.0 so it aligns cleanly with head level
		Matrix4f bodyMat = new Matrix4f(root).translate(0.0F, 2.0F, 0.0F);

		// Plump dragon body + belly ridge
		emitSwatchBox(sink, bodyMat, UV_PRIMARY_SCALES, -3.5F, -2.5F, -4.5F, 7.0F, 5.5F, 9.0F, primary);
		emitSwatchBox(sink, bodyMat, UV_SECONDARY_BELLY, -2.6F, 1.8F, -4.0F, 5.2F, 1.6F, 8.0F, 0xFFFFFFFF);
		// Back dorsal spines
		for (int i = 0; i < 3; i++) {
			emitSwatchBox(sink, bodyMat, UV_IVORY_HORN, -0.6F, -4.0F, -2.5F + i * 2.6F, 1.2F, 1.6F, 1.4F, 0xFFFFFFFF);
		}

		// Expressive Dragon Head + Snout + Ivory Horns
		float headNod = (float) Math.sin(t * 3.2D) * 0.10F;
		Matrix4f headMat = new Matrix4f(bodyMat).translate(0.0F, -1.8F, -4.5F).rotateX(headNod);
		emitCustomFrontBox(sink, headMat, UV_DRAGON_FACE, UV_PRIMARY_SCALES, -3.2F, -3.4F, -5.6F, 6.4F, 5.4F, 5.8F, primary);
		emitSwatchBox(sink, headMat, UV_PRIMARY_SCALES, -2.2F, -1.0F, -8.4F, 4.4F, 2.8F, 3.0F, primary);
		// Two swept-back horns
		Matrix4f rHorn = new Matrix4f(headMat).translate(-2.1F, -3.2F, -1.6F).rotateX(-0.55F).rotateZ(-0.18F);
		Matrix4f lHorn = new Matrix4f(headMat).translate(2.1F, -3.2F, -1.6F).rotateX(-0.55F).rotateZ(0.18F);
		emitSwatchBox(sink, rHorn, UV_IVORY_HORN, -0.7F, -3.6F, -0.7F, 1.4F, 3.8F, 1.4F, 0xFFFFFFFF);
		emitSwatchBox(sink, lHorn, UV_IVORY_HORN, -0.7F, -3.6F, -0.7F, 1.4F, 3.8F, 1.4F, 0xFFFFFFFF);

		// Flapping 3D Dragon Wings (2 articulated joints per side!)
		float flap = (float) Math.sin(t * (7.2D + moveSpeed * 4.5D)) * 0.52F;
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f innerW = new Matrix4f(bodyMat)
					.translate(side * 3.3F, -1.8F, -1.2F)
					.rotateZ(side * (0.24F + flap));
			float ix0 = side > 0 ? 0.0F : -6.5F;
			emitSwatchBox(sink, innerW, UV_IVORY_HORN, ix0, -0.6F, -1.2F, 6.5F, 1.1F, 1.2F, 0xFFFFFFFF);
			emitSwatchBox(sink, innerW, UV_SECONDARY_BELLY, ix0, -0.2F, -0.2F, 6.5F, 0.5F, 5.8F, dark);

			Matrix4f outerW = new Matrix4f(innerW)
					.translate(side * 6.4F, 0.0F, 0.0F)
					.rotateZ(side * (-0.30F + flap * 0.65F));
			float ox0 = side > 0 ? 0.0F : -6.0F;
			emitSwatchBox(sink, outerW, UV_IVORY_HORN, ox0, -0.45F, -1.0F, 6.0F, 0.9F, 1.0F, 0xFFFFFFFF);
			emitSwatchBox(sink, outerW, UV_PRIMARY_SCALES, ox0, -0.15F, -0.1F, 6.0F, 0.45F, 5.0F, primary);
		}

		// 4 Tucked Baby Dragon Legs
		for (int side = -1; side <= 1; side += 2) {
			emitSwatchBox(sink, bodyMat, UV_PRIMARY_SCALES, side * 2.6F - 1.0F, 2.5F, -3.2F, 2.0F, 3.0F, 2.0F, dark);
			emitSwatchBox(sink, bodyMat, UV_PRIMARY_SCALES, side * 2.6F - 1.0F, 2.5F, 1.5F, 2.0F, 3.2F, 2.2F, dark);
		}

		// 3-Segment Wagging Tail + Arrow Spade Tip
		Matrix4f tailMat = new Matrix4f(bodyMat).translate(0.0F, -0.4F, 4.4F);
		for (int seg = 0; seg < 3; seg++) {
			float wag = (float) Math.sin(t * 5.2D - seg * 0.85D) * 0.26F;
			tailMat.rotateY(wag).rotateX(0.06F);
			float w = 3.2F - seg * 0.7F;
			emitSwatchBox(sink, tailMat, UV_PRIMARY_SCALES, -w * 0.5F, -w * 0.45F, 0.0F, w, w * 0.9F, 3.6F, primary);
			tailMat.translate(0.0F, 0.0F, 3.4F);
		}
		emitSwatchBox(sink, tailMat, UV_GLOW_CORE, -2.0F, -0.4F, 0.0F, 4.0F, 0.8F, 3.0F, primary);
	}

	private static void emitSpiritPhoenix(TransformedQuadSink sink, Matrix4f root, double t, float moveSpeed, int primary, int dark) {
		Matrix4f bodyMat = new Matrix4f(root).translate(0.0F, 1.5F, 0.0F).rotateX(-0.18F);

		// Sleek avian chest + glowing heart plume
		emitSwatchBox(sink, bodyMat, UV_PRIMARY_SCALES, -2.8F, -2.2F, -4.0F, 5.6F, 4.8F, 8.0F, primary);
		emitSwatchBox(sink, bodyMat, UV_GLOW_CORE, -1.8F, -1.0F, -4.3F, 3.6F, 2.8F, 1.0F, 0xFFFFFFFF);

		// Phoenix Head + Golden Beak + 3 Crown Plumes
		Matrix4f headMat = new Matrix4f(bodyMat).translate(0.0F, -2.6F, -3.6F).rotateX(0.18F);
		emitCustomFrontBox(sink, headMat, UV_DRAGON_FACE, UV_PRIMARY_SCALES, -2.5F, -3.6F, -3.8F, 5.0F, 4.4F, 4.4F, primary);
		emitSwatchBox(sink, headMat, UV_IVORY_HORN, -1.1F, -1.8F, -5.8F, 2.2F, 1.6F, 2.2F, 0xFFFFFFFF);
		for (int c = -1; c <= 1; c++) {
			Matrix4f plume = new Matrix4f(headMat).translate(c * 1.1F, -3.4F, -1.0F).rotateX(-0.68F).rotateZ(c * 0.22F);
			emitSwatchBox(sink, plume, UV_GLOW_CORE, -0.5F, -3.8F, -0.5F, 1.0F, 4.0F, 1.2F, primary);
		}

		// Sweeping Feathered Wings (2 joints + fanned primary tips)
		float flap = (float) Math.sin(t * (6.4D + moveSpeed * 4.0D)) * 0.56F;
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f w1 = new Matrix4f(bodyMat)
					.translate(side * 2.6F, -1.2F, -1.5F)
					.rotateZ(side * (0.18F + flap))
					.rotateY(side * -0.14F);
			float x1 = side > 0 ? 0.0F : -7.2F;
			emitSwatchBox(sink, w1, UV_PRIMARY_SCALES, x1, -0.5F, -1.5F, 7.2F, 1.0F, 5.2F, primary);

			Matrix4f w2 = new Matrix4f(w1)
					.translate(side * 7.0F, 0.0F, 0.2F)
					.rotateZ(side * (-0.22F + flap * 0.75F));
			float x2 = side > 0 ? 0.0F : -7.5F;
			emitSwatchBox(sink, w2, UV_FEATHER_PLUME, x2, -0.35F, -1.0F, 7.5F, 0.7F, 4.4F, 0xFFFFFFFF);
			emitSwatchBox(sink, w2, UV_GLOW_CORE, side > 0 ? 4.5F : -7.5F, -0.4F, -0.8F, 3.0F, 0.8F, 3.8F, primary);
		}

		// 3 Waving Ribbon Tail Streamers
		for (int r = -1; r <= 1; r++) {
			Matrix4f streamMat = new Matrix4f(bodyMat)
					.translate(r * 1.6F, 0.2F, 3.8F)
					.rotateY(r * 0.16F);
			for (int seg = 0; seg < 3; seg++) {
				float wave = (float) Math.sin(t * 5.8D - seg * 1.1D + r * 0.7D) * 0.24F;
				streamMat.rotateX(wave).rotateY(wave * 0.5F);
				int col = (seg == 2) ? 0xFFFFFFFF : (r == 0 ? primary : dark);
				emitSwatchBox(sink, streamMat, seg == 2 ? UV_GLOW_CORE : UV_FEATHER_PLUME, -0.9F, -0.3F, 0.0F, 1.8F, 0.6F, 4.2F, col);
				streamMat.translate(0.0F, 0.0F, 4.0F);
			}
		}
	}

	private static void emitArcaneOrb(TransformedQuadSink sink, Matrix4f root, double t, int primary, int dark) {
		Matrix4f center = new Matrix4f(root).translate(0.0F, 1.0F, 0.0F);

		// Levitating spinning diamond crystal core (inner white glow + tinted outer octahedron shell)
		Matrix4f coreMat = new Matrix4f(center)
				.rotateY((float) (t * 1.8D))
				.rotateX(0.62F)
				.rotateZ(0.62F);
		emitSwatchBox(sink, coreMat, UV_GLOW_CORE, -2.4F, -2.4F, -2.4F, 4.8F, 4.8F, 4.8F, 0xFFFFFFFF);
		Matrix4f shellMat = new Matrix4f(center)
				.rotateY((float) (-t * 1.2D))
				.rotateX(0.78F)
				.rotateZ(0.78F);
		emitSwatchBox(sink, shellMat, UV_PRIMARY_SCALES, -3.4F, -3.4F, -3.4F, 6.8F, 6.8F, 6.8F, primary);

		// 2 Counter-Rotating 3D Arcane Rune Rings
		Matrix4f ringA = new Matrix4f(center)
				.rotateX(0.48F)
				.rotateZ(0.28F)
				.rotateY((float) (t * 2.2D));
		emitDoubleSidedPlateZ(sink, ringA, UV_RUNE_RING, -7.8F, -7.8F, 15.6F, 15.6F, true, primary);

		Matrix4f ringB = new Matrix4f(center)
				.rotateX(-0.52F)
				.rotateZ(-0.34F)
				.rotateY((float) (-t * 1.75D));
		emitDoubleSidedPlateZ(sink, ringB, UV_RUNE_RING, -6.4F, -6.4F, 12.8F, 12.8F, true, 0xFFFFFFFF);

		// 3 Orbiting Mini Crystal Satellites
		for (int i = 0; i < 3; i++) {
			double a = t * 2.6D + i * (Math.PI * 2.0D / 3.0D);
			float sx = (float) Math.cos(a) * 8.4F;
			float sz = (float) Math.sin(a) * 8.4F;
			float sy = (float) Math.sin(a * 2.0D) * 2.2F;
			Matrix4f sat = new Matrix4f(center).translate(sx, sy, sz).rotateY((float) (t * 3.5D)).rotateZ(0.78F);
			emitSwatchBox(sink, sat, i == 0 ? UV_GLOW_CORE : UV_PRIMARY_SCALES, -1.1F, -1.1F, -1.1F, 2.2F, 2.2F, 2.2F, i == 0 ? 0xFFFFFFFF : primary);
		}
	}

	private static void emitFairyAxolotl(TransformedQuadSink sink, Matrix4f root, double t, float moveSpeed, int primary, int dark) {
		float swimYaw = (float) Math.sin(t * 3.8D) * 0.14F;
		Matrix4f bodyMat = new Matrix4f(root).translate(0.0F, 1.8F, 0.0F).rotateY(swimYaw);

		// Cute Chubby Axolotl Head with Smiling Face
		Matrix4f headMat = new Matrix4f(bodyMat).translate(0.0F, -0.8F, -3.5F);
		emitCustomFrontBox(sink, headMat, UV_AXOLOTL_FACE, UV_PRIMARY_SCALES, -4.0F, -3.2F, -4.6F, 8.0F, 5.6F, 5.2F, primary);

		// 6 Fluttering External Gill Fronds (3 left, 3 right)
		float gillFlutter = (float) Math.sin(t * 8.5D) * 0.24F;
		for (int side = -1; side <= 1; side += 2) {
			for (int g = 0; g < 3; g++) {
				float angleZ = side * (0.45F + g * 0.42F);
				Matrix4f gill = new Matrix4f(headMat)
						.translate(side * 3.8F, -2.4F + g * 1.6F, -1.4F)
						.rotateZ(angleZ)
						.rotateY(side * (-0.2F + gillFlutter));
				float gx = side > 0 ? 0.0F : -3.4F;
				emitSwatchBox(sink, gill, UV_GLOW_CORE, gx, -0.6F, -0.4F, 3.4F, 1.2F, 0.8F, dark);
			}
		}

		// Body + Dorsal Fin Crest + 4 Tiny Swimming Paws
		emitSwatchBox(sink, bodyMat, UV_PRIMARY_SCALES, -3.0F, -1.8F, -3.5F, 6.0F, 4.4F, 8.2F, primary);
		emitSwatchBox(sink, bodyMat, UV_GLOW_CORE, -0.4F, -3.0F, -2.0F, 0.8F, 1.4F, 6.5F, dark);

		float pawPaddle = (float) Math.sin(t * (5.5D + moveSpeed * 4.0D)) * 0.35F;
		for (int side = -1; side <= 1; side += 2) {
			Matrix4f fPaw = new Matrix4f(bodyMat).translate(side * 2.8F, 2.0F, -2.0F).rotateX(pawPaddle).rotateZ(side * -0.35F);
			Matrix4f bPaw = new Matrix4f(bodyMat).translate(side * 2.8F, 2.0F, 2.5F).rotateX(-pawPaddle).rotateZ(side * -0.35F);
			emitSwatchBox(sink, fPaw, UV_PRIMARY_SCALES, -0.8F, 0.0F, -0.8F, 1.6F, 2.6F, 1.6F, primary);
			emitSwatchBox(sink, bPaw, UV_PRIMARY_SCALES, -0.8F, 0.0F, -0.8F, 1.6F, 2.6F, 1.6F, primary);
		}

		// 2-Segment Swimming Finned Paddle Tail
		Matrix4f tail1 = new Matrix4f(bodyMat).translate(0.0F, 0.2F, 4.5F).rotateY((float) Math.sin(t * 6.2D - 0.7D) * 0.34F);
		emitSwatchBox(sink, tail1, UV_PRIMARY_SCALES, -1.2F, -1.6F, 0.0F, 2.4F, 3.2F, 4.4F, primary);
		emitSwatchBox(sink, tail1, UV_GLOW_CORE, -0.35F, -2.6F, 0.2F, 0.7F, 5.2F, 4.2F, dark);

		Matrix4f tail2 = new Matrix4f(tail1).translate(0.0F, 0.0F, 4.2F).rotateY((float) Math.sin(t * 6.2D - 1.5D) * 0.42F);
		emitSwatchBox(sink, tail2, UV_GLOW_CORE, -0.45F, -2.2F, 0.0F, 0.9F, 4.4F, 4.2F, primary);
	}

	// =========================================================================
	// Low-Level CCW Box & Plate Emitters (Verified Minecraft ModelPart Winding)
	// =========================================================================

	private static void emitSkinBox(
			TransformedQuadSink sink,
			Matrix4f mat,
			int texU,
			int texV,
			float x,
			float y,
			float z,
			int w,
			int h,
			int d,
			float inflate
	) {
		float x0 = x - inflate, y0 = y - inflate, z0 = z - inflate;
		float x1 = x + w + inflate, y1 = y + h + inflate, z1 = z + d + inflate;

		float u0 = texU / 64.0F;
		float u1 = (texU + d) / 64.0F;
		float u2 = (texU + d + w) / 64.0F;
		float u3 = (texU + d + w + w) / 64.0F;
		float u4 = (texU + d + w + d) / 64.0F;
		float u5 = (texU + d + w + d + w) / 64.0F;

		float v0 = texV / 64.0F;
		float v1 = (texV + d) / 64.0F;
		float v2 = (texV + d + h) / 64.0F;

		Matrix3f normMat = new Matrix3f();
		mat.normal(normMat);

		emitQuad(sink, mat, normMat, 0xFFFFFFFF, 0, -1, 0, x1, y0, z1, u2, v1, x0, y0, z1, u1, v1, x0, y0, z0, u1, v0, x1, y0, z0, u2, v0);
		emitQuad(sink, mat, normMat, 0xFFFFFFFF, 0, 1, 0, x1, y1, z0, u3, v0, x0, y1, z0, u2, v0, x0, y1, z1, u2, v1, x1, y1, z1, u3, v1);
		emitQuad(sink, mat, normMat, 0xFFFFFFFF, -1, 0, 0, x0, y0, z0, u0, v1, x0, y0, z1, u1, v1, x0, y1, z1, u1, v2, x0, y1, z0, u0, v2);
		emitQuad(sink, mat, normMat, 0xFFFFFFFF, 0, 0, -1, x1, y0, z0, u2, v1, x0, y0, z0, u1, v1, x0, y1, z0, u1, v2, x1, y1, z0, u2, v2);
		emitQuad(sink, mat, normMat, 0xFFFFFFFF, 1, 0, 0, x1, y0, z1, u4, v1, x1, y0, z0, u2, v1, x1, y1, z0, u2, v2, x1, y1, z1, u4, v2);
		emitQuad(sink, mat, normMat, 0xFFFFFFFF, 0, 0, 1, x0, y0, z1, u4, v1, x1, y0, z1, u5, v1, x1, y1, z1, u5, v2, x0, y1, z1, u4, v2);
	}

	private static void emitSwatchBox(
			TransformedQuadSink sink,
			Matrix4f mat,
			UvRect uv,
			float x,
			float y,
			float z,
			float w,
			float h,
			float d,
			int tint
	) {
		emitCustomFrontBox(sink, mat, uv, uv, x, y, z, w, h, d, tint);
	}

	private static void emitCustomFrontBox(
			TransformedQuadSink sink,
			Matrix4f mat,
			UvRect frontUv,
			UvRect sideUv,
			float x,
			float y,
			float z,
			float w,
			float h,
			float d,
			int tint
	) {
		float x0 = x, y0 = y, z0 = z;
		float x1 = x + w, y1 = y + h, z1 = z + d;

		Matrix3f normMat = new Matrix3f();
		mat.normal(normMat);

		emitQuad(sink, mat, normMat, tint, 0, -1, 0, x1, y0, z1, sideUv.u1, sideUv.v1, x0, y0, z1, sideUv.u0, sideUv.v1, x0, y0, z0, sideUv.u0, sideUv.v0, x1, y0, z0, sideUv.u1, sideUv.v0);
		emitQuad(sink, mat, normMat, tint, 0, 1, 0, x1, y1, z0, sideUv.u1, sideUv.v0, x0, y1, z0, sideUv.u0, sideUv.v0, x0, y1, z1, sideUv.u0, sideUv.v1, x1, y1, z1, sideUv.u1, sideUv.v1);
		emitQuad(sink, mat, normMat, tint, -1, 0, 0, x0, y0, z0, sideUv.u0, sideUv.v0, x0, y0, z1, sideUv.u1, sideUv.v0, x0, y1, z1, sideUv.u1, sideUv.v1, x0, y1, z0, sideUv.u0, sideUv.v1);
		emitQuad(sink, mat, normMat, tint, 0, 0, -1, x1, y0, z0, frontUv.u1, frontUv.v0, x0, y0, z0, frontUv.u0, frontUv.v0, x0, y1, z0, frontUv.u0, frontUv.v1, x1, y1, z0, frontUv.u1, frontUv.v1);
		emitQuad(sink, mat, normMat, tint, 1, 0, 0, x1, y0, z1, sideUv.u1, sideUv.v0, x1, y0, z0, sideUv.u0, sideUv.v0, x1, y1, z0, sideUv.u0, sideUv.v1, x1, y1, z1, sideUv.u1, sideUv.v1);
		emitQuad(sink, mat, normMat, tint, 0, 0, 1, x0, y0, z1, sideUv.u0, sideUv.v0, x1, y0, z1, sideUv.u1, sideUv.v0, x1, y1, z1, sideUv.u1, sideUv.v1, x0, y1, z1, sideUv.u0, sideUv.v1);
	}

	private static void emitDoubleSidedPlateZ(
			TransformedQuadSink sink,
			Matrix4f mat,
			UvRect uv,
			float x,
			float z,
			float w,
			float d,
			boolean horizontalXZ,
			int tint
	) {
		Matrix3f normMat = new Matrix3f();
		mat.normal(normMat);
		if (horizontalXZ) {
			float x0 = x, x1 = x + w, z0 = z, z1 = z + d;
			emitQuad(sink, mat, normMat, tint, 0, -1, 0, x1, 0.0F, z1, uv.u1, uv.v1, x0, 0.0F, z1, uv.u0, uv.v1, x0, 0.0F, z0, uv.u0, uv.v0, x1, 0.0F, z0, uv.u1, uv.v0);
			emitQuad(sink, mat, normMat, tint, 0, 1, 0, x1, 0.0F, z0, uv.u1, uv.v0, x0, 0.0F, z0, uv.u0, uv.v0, x0, 0.0F, z1, uv.u0, uv.v1, x1, 0.0F, z1, uv.u1, uv.v1);
		}
	}

	private static void emitQuad(
			TransformedQuadSink sink,
			Matrix4f mat,
			Matrix3f normMat,
			int tint,
			float nx, float ny, float nz,
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3
	) {
		Vector4f p0 = new Vector4f(x0, y0, z0, 1.0F).mul(mat);
		Vector4f p1 = new Vector4f(x1, y1, z1, 1.0F).mul(mat);
		Vector4f p2 = new Vector4f(x2, y2, z2, 1.0F).mul(mat);
		Vector4f p3 = new Vector4f(x3, y3, z3, 1.0F).mul(mat);
		Vector3f wn = new Vector3f(nx, ny, nz).mul(normMat);
		float len = wn.length();
		if (len > 1.0e-6F) {
			wn.div(len);
		}
		float cu = (u0 + u1 + u2 + u3) * 0.25F;
		float cv = (v0 + v1 + v2 + v3) * 0.25F;
		float s = 0.996F;
		sink.acceptQuad(
				p0.x, p0.y, p0.z, cu + (u0 - cu) * s, cv + (v0 - cv) * s,
				p1.x, p1.y, p1.z, cu + (u1 - cu) * s, cv + (v1 - cv) * s,
				p2.x, p2.y, p2.z, cu + (u2 - cu) * s, cv + (v2 - cv) * s,
				p3.x, p3.y, p3.z, cu + (u3 - cu) * s, cv + (v3 - cv) * s,
				wn.x, wn.y, wn.z,
				tint
		);
	}
}
