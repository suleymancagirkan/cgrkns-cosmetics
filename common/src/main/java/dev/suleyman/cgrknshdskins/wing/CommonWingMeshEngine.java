package dev.suleyman.cgrknshdskins.wing;

import dev.suleyman.cgrknshdskins.CosmeticsCore;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Pure Java 21 + JOML 3D Wing Geometry & Animation Engine shared across Minecraft 1.21 through 26.4.1
 * AND the in-game 3D Photo Studio transparent PNG character poster renderer.
 */
public final class CommonWingMeshEngine {
	private static final long START_NANOS = System.nanoTime();
	private static final Map<String, VoxelThreeSegmentWing> SPRITE_CACHE = new ConcurrentHashMap<>();

	public record PresetWingSpec(
			String id,
			String displayName,
			WingStyle style,
			String assetRelPath,
			int accentColor
	) {
	}

	public static final List<PresetWingSpec> PRESETS = List.of(
			new PresetWingSpec("preset:feathered", "Klasik Tüylü", WingStyle.PIXEL_FEATHER, "textures/wings/feathered.png", 0xFF38B8FF),
			new PresetWingSpec("preset:dragon", "Kemikli Ejderha", WingStyle.SCULPTED_DRAGON, "textures/wings/dragon.png", 0xFFE02838),
			new PresetWingSpec("preset:valkyrie", "Katmanlı Valkür", WingStyle.SCULPTED_VOXEL, "textures/wings/valkyrie.png", 0xFFF29B4B),
			new PresetWingSpec("preset:crystal_shard", "Kristal Parçalı", WingStyle.SCULPTED_CRYSTAL, "textures/wings/crystal_shard.png", 0xFF5CE1FF),
			new PresetWingSpec("preset:butterfly", "Peri Kelebek", WingStyle.PIXEL_FEATHER, "textures/wings/butterfly.png", 0xFFD67AFF)
	);

	@FunctionalInterface
	public interface TransformedQuadSink {
		void acceptQuad(
				float x0, float y0, float z0, float u0, float v0,
				float x1, float y1, float z1, float u1, float v1,
				float x2, float y2, float z2, float u2, float v2,
				float x3, float y3, float z3, float u3, float v3,
				float nx, float ny, float nz,
				int argbColor
		);
	}

	private static final UvRect SWATCH_CREST_BONE = UvRect.pixels64(1, 49, 15, 63);
	private static final UvRect SWATCH_DARK_MEMBRANE = UvRect.pixels64(17, 49, 31, 63);
	private static final UvRect SWATCH_HIGHLIGHT_PRIMARY = UvRect.pixels64(33, 49, 47, 63);
	private static final UvRect SWATCH_ACCENT_TIP = UvRect.pixels64(49, 49, 63, 63);

	private static final QuadMesh DRAGON_INNER_MESH = buildDragonInnerMesh();
	private static final QuadMesh DRAGON_OUTER_MESH = buildDragonOuterMesh();
	private static final QuadMesh VOXEL_INNER_MESH = buildSculptedVoxelInnerMesh();
	private static final QuadMesh VOXEL_OUTER_MESH = buildSculptedVoxelOuterMesh();
	private static final QuadMesh CRYSTAL_CORE_MESH = buildCrystalCoreMesh();
	private static final QuadMesh CRYSTAL_SHARDS_MESH = buildCrystalShardsMesh();

	private CommonWingMeshEngine() {
	}

	public static PresetWingSpec findPreset(String rawId) {
		String norm = CosmeticsCore.normalizeWingId(rawId);
		if (norm.isEmpty()) {
			return null;
		}
		for (PresetWingSpec p : PRESETS) {
			if (p.id().equals(norm)) {
				return p;
			}
		}
		return null;
	}

	public static void registerCustomSpriteBytes(String cacheKey, byte[] pngBytes) {
		if (cacheKey == null || pngBytes == null || pngBytes.length < 24) {
			return;
		}
		try {
			BufferedImage img = ImageIO.read(new ByteArrayInputStream(pngBytes));
			if (img != null) {
				SPRITE_CACHE.put(cacheKey, bakeVoxelSpriteWing(img, false));
			}
		} catch (Exception e) {
			CosmeticsCore.LOGGER.warn("Failed to bake 3D voxel mesh for {}", cacheKey, e);
		}
	}

	public static void evictSprite(String cacheKey) {
		if (cacheKey != null) {
			SPRITE_CACHE.remove(cacheKey);
		}
	}

	/**
	 * Emits all 3D wing quads in PlayerModel.body local block space (1.0 = 16 model pixels),
	 * with jitter-free 64-bit idle breathing, tilted V-dihedral mount, dynamic RGB/chroma tinting, and scale.
	 */
	public static void emitWingQuadsInBodySpace(
			WingStyle style,
			String spriteCacheKey,
			String classpathAssetPathIfPreset,
			WingRenderSettings settings,
			boolean wearingChestArmor,
			boolean crouching,
			float rawWalkAnimSpeed,
			float walkAnimPos,
			float fallFlyingTicks,
			boolean elytraEquipped,
			Double fixedTimeSecOverride,
			TransformedQuadSink sink
	) {
		if (settings == null || settings.isEmpty()) {
			return;
		}
		float backZ = wearingChestArmor ? 2.95F : 2.20F;
		double smoothSec = fixedTimeSecOverride != null
				? fixedTimeSecOverride
				: (System.nanoTime() - START_NANOS) * 1.0e-9D;

		float clampedRaw = Math.min(1.0F, Math.max(0.0F, rawWalkAnimSpeed));
		float moveSpeed = 0.0F;
		if (clampedRaw > 0.06F) {
			float norm = (clampedRaw - 0.06F) / 0.94F;
			moveSpeed = norm * norm * (3.0F - 2.0F * norm);
		}
		float walkPhase = walkAnimPos * 0.58F;

		float glideFactor = Math.min(1.0F, Math.max(0.0F, fallFlyingTicks / 8.0F));
		float showcaseSpread = (elytraEquipped && glideFactor < 0.05F) ? 0.55F : glideFactor;

		int primaryColor = settings.resolveArgbColor();
		int secondaryDarkColor = blendDarkMembraneTint(primaryColor);
		float scale = settings.scale();
		float tilt = settings.tilt();

		switch (style) {
			case SCULPTED_DRAGON -> emitTwoJointSculpted(
					DRAGON_INNER_MESH, DRAGON_OUTER_MESH,
					1.55F, 3.6F, backZ,
					9.5F, -5.0F, 0.30F,
					smoothSec, walkPhase, moveSpeed, showcaseSpread, crouching,
					scale, tilt, primaryColor, secondaryDarkColor, false, sink
			);
			case SCULPTED_VOXEL -> emitTwoJointSculpted(
					VOXEL_INNER_MESH, VOXEL_OUTER_MESH,
					1.35F, 3.8F, backZ,
					10.0F, -5.2F, 0.20F,
					smoothSec, walkPhase, moveSpeed, showcaseSpread, crouching,
					scale, tilt, primaryColor, primaryColor, false, sink
			);
			case SCULPTED_CRYSTAL -> emitTwoJointSculpted(
					CRYSTAL_CORE_MESH, CRYSTAL_SHARDS_MESH,
					1.40F, 4.0F, backZ + 0.35F,
					4.5F, -1.8F, 0.20F,
					smoothSec, walkPhase, moveSpeed, showcaseSpread, crouching,
					scale, tilt, primaryColor, primaryColor, true, sink
			);
			case PIXEL_FEATHER -> {
				VoxelThreeSegmentWing mesh = resolveSpriteMesh(spriteCacheKey, classpathAssetPathIfPreset);
				if (mesh != null) {
					emitThreeJointVoxelSprite(
							mesh,
							1.15F, 4.6F, backZ,
							smoothSec, walkPhase, moveSpeed, showcaseSpread, crouching,
							scale, tilt, primaryColor, sink
					);
				}
			}
		}
	}

	private static VoxelThreeSegmentWing resolveSpriteMesh(String cacheKey, String classpathAssetRelPath) {
		if (cacheKey != null) {
			VoxelThreeSegmentWing cached = SPRITE_CACHE.get(cacheKey);
			if (cached != null) {
				return cached;
			}
		}
		if (classpathAssetRelPath != null && !classpathAssetRelPath.isBlank()) {
			String fullRes = "/assets/" + CosmeticsCore.MOD_ID + "/" + classpathAssetRelPath;
			try (InputStream in = CommonWingMeshEngine.class.getResourceAsStream(fullRes)) {
				if (in != null) {
					BufferedImage img = ImageIO.read(in);
					if (img != null) {
						VoxelThreeSegmentWing baked = bakeVoxelSpriteWing(img, true);
						if (cacheKey != null) {
							SPRITE_CACHE.put(cacheKey, baked);
						}
						return baked;
					}
				}
			} catch (Exception e) {
				CosmeticsCore.LOGGER.warn("Failed to load preset wing resource {}", fullRes, e);
			}
		}
		return null;
	}

	public static int blendDarkMembraneTint(int primaryArgb) {
		int r = (primaryArgb >>> 16) & 0xFF;
		int g = (primaryArgb >>> 8) & 0xFF;
		int b = primaryArgb & 0xFF;
		int mr = Math.min(255, 28 + (r * 72) / 255);
		int mg = Math.min(255, 24 + (g * 60) / 255);
		int mb = Math.min(255, 34 + (b * 72) / 255);
		return 0xFF000000 | (mr << 16) | (mg << 8) | mb;
	}

	private static void emitThreeJointVoxelSprite(
			VoxelThreeSegmentWing wing,
			float pivotX,
			float pivotY,
			float backZ,
			double smoothSec,
			float walkPhase,
			float moveSpeed,
			float glideSpread,
			boolean crouching,
			float scale,
			float tilt,
			int argbColor,
			TransformedQuadSink sink
	) {
		float breath0 = (float) Math.sin(smoothSec * 1.15D);
		float breath1 = (float) Math.sin(smoothSec * 1.15D - 0.65D);
		float breath2 = (float) Math.sin(smoothSec * 1.15D - 1.25D);

		float run0 = (float) Math.sin(walkPhase) * moveSpeed;
		float run1 = (float) Math.sin(walkPhase - 0.55F) * moveSpeed;
		float run2 = (float) Math.sin(walkPhase - 1.10F) * moveSpeed;
		float glideFlutter = glideSpread > 0.6F ? (float) Math.sin(smoothSec * 7.5D) * 0.08F * glideSpread : 0.0F;

		float baseYaw = (0.36F + 0.08F * tilt) - glideSpread * 0.24F + breath0 * 0.032F + run0 * 0.16F + glideFlutter;
		float baseRoll = (-0.20F * tilt) - glideSpread * 0.14F + breath0 * 0.018F - moveSpeed * 0.05F;
		float basePitch = (crouching ? 0.34F : (0.16F + 0.10F * tilt)) + moveSpeed * 0.06F;

		float midYaw = 0.11F - glideSpread * 0.07F + breath1 * 0.036F + run1 * 0.15F;
		float midRoll = breath1 * 0.015F;

		float tipYaw = 0.09F - glideSpread * 0.06F + breath2 * 0.042F + run2 * 0.16F;
		float tipRoll = breath2 * 0.020F;

		Matrix4f mat = new Matrix4f();
		Matrix3f normMat = new Matrix3f();

		for (int side = 0; side < 2; side++) {
			boolean mirror = (side == 1);
			float sign = mirror ? -1.0F : 1.0F;

			mat.identity()
					.scale(1.0F / 16.0F)
					.translate(sign * pivotX, pivotY, backZ)
					.scale(scale)
					.rotateX(basePitch)
					.rotateY(-sign * baseYaw)
					.rotateZ(sign * baseRoll);
			mat.normal(normMat);
			emitTransformedMesh(mat, normMat, wing.seg0, mirror, argbColor, argbColor, sink);

			mat.translate(sign * wing.seg1PivotX, 0.0F, 0.0F)
					.rotateY(-sign * midYaw)
					.rotateZ(sign * midRoll);
			mat.normal(normMat);
			emitTransformedMesh(mat, normMat, wing.seg1, mirror, argbColor, argbColor, sink);

			mat.translate(sign * wing.seg2PivotX, 0.0F, 0.0F)
					.rotateY(-sign * tipYaw)
					.rotateZ(sign * tipRoll);
			mat.normal(normMat);
			emitTransformedMesh(mat, normMat, wing.seg2, mirror, argbColor, argbColor, sink);
		}
	}

	private static void emitTwoJointSculpted(
			QuadMesh innerMesh,
			QuadMesh outerMesh,
			float pivotX,
			float pivotY,
			float backZ,
			float knuckleX,
			float knuckleY,
			float knuckleZ,
			double smoothSec,
			float walkPhase,
			float moveSpeed,
			float glideSpread,
			boolean crouching,
			float scale,
			float tilt,
			int primaryArgb,
			int secondaryArgb,
			boolean crystalHover,
			TransformedQuadSink sink
	) {
		float breath0 = (float) Math.sin(smoothSec * 1.15D);
		float breath1 = (float) Math.sin(smoothSec * 1.15D - 0.70D);
		float run0 = (float) Math.sin(walkPhase) * moveSpeed;
		float run1 = (float) Math.sin(walkPhase - 0.60F) * moveSpeed;
		float glideBeat = glideSpread > 0.6F ? (float) Math.sin(smoothSec * 7.8D) * 0.11F * glideSpread : 0.0F;

		float innerYaw = (0.38F + 0.08F * tilt) - glideSpread * 0.26F + breath0 * 0.034F + run0 * 0.18F + glideBeat * 0.5F;
		float innerRoll = (-0.18F * tilt) - glideSpread * 0.15F + breath0 * 0.020F - moveSpeed * 0.06F - glideBeat * 0.35F;
		float innerPitch = (crouching ? 0.35F : (0.16F + 0.10F * tilt)) + moveSpeed * 0.06F;

		float outerYaw = 0.18F - glideSpread * 0.12F + breath1 * 0.045F + run1 * 0.19F + glideBeat * 0.65F;
		float outerRoll = 0.03F - glideSpread * 0.07F + breath1 * 0.022F;
		float hoverOffsetY = crystalHover ? (float) Math.sin(smoothSec * 1.9D) * 0.38F : 0.0F;
		float outerHoverY = crystalHover ? (float) Math.sin(smoothSec * 1.9D - 0.9D) * 0.32F : 0.0F;

		Matrix4f mat = new Matrix4f();
		Matrix3f normMat = new Matrix3f();

		for (int side = 0; side < 2; side++) {
			boolean mirror = (side == 1);
			float sign = mirror ? -1.0F : 1.0F;

			mat.identity()
					.scale(1.0F / 16.0F)
					.translate(sign * pivotX, pivotY + hoverOffsetY, backZ)
					.scale(scale)
					.rotateX(innerPitch)
					.rotateY(-sign * innerYaw)
					.rotateZ(sign * innerRoll);
			mat.normal(normMat);
			emitTransformedMesh(mat, normMat, innerMesh, mirror, primaryArgb, secondaryArgb, sink);

			mat.translate(sign * knuckleX, knuckleY + outerHoverY, knuckleZ)
					.rotateY(-sign * outerYaw)
					.rotateZ(sign * outerRoll);
			mat.normal(normMat);
			emitTransformedMesh(mat, normMat, outerMesh, mirror, primaryArgb, secondaryArgb, sink);
		}
	}

	private static void emitTransformedMesh(
			Matrix4f mat,
			Matrix3f normMat,
			QuadMesh mesh,
			boolean mirrorX,
			int primaryArgb,
			int secondaryArgb,
			TransformedQuadSink sink
	) {
		if (mesh.quadCount == 0) {
			return;
		}
		float[] d = mesh.data;
		int total = mesh.quadCount * 24;
		Vector4f v0 = new Vector4f();
		Vector4f v1 = new Vector4f();
		Vector4f v2 = new Vector4f();
		Vector4f v3 = new Vector4f();
		Vector3f n = new Vector3f();

		if (!mirrorX) {
			for (int base = 0; base < total; base += 24) {
				mat.transform(d[base], d[base + 1], d[base + 2], 1.0F, v0);
				mat.transform(d[base + 5], d[base + 6], d[base + 7], 1.0F, v1);
				mat.transform(d[base + 10], d[base + 11], d[base + 12], 1.0F, v2);
				mat.transform(d[base + 15], d[base + 16], d[base + 17], 1.0F, v3);
				normMat.transform(d[base + 20], d[base + 21], d[base + 22], n).normalize();
				int col = d[base + 23] > 0.5F ? primaryArgb : secondaryArgb;
				sink.acceptQuad(
						v0.x, v0.y, v0.z, d[base + 3], d[base + 4],
						v1.x, v1.y, v1.z, d[base + 8], d[base + 9],
						v2.x, v2.y, v2.z, d[base + 13], d[base + 14],
						v3.x, v3.y, v3.z, d[base + 18], d[base + 19],
						n.x, n.y, n.z, col
				);
			}
		} else {
			for (int base = 0; base < total; base += 24) {
				mat.transform(-d[base + 15], d[base + 16], d[base + 17], 1.0F, v0);
				mat.transform(-d[base + 10], d[base + 11], d[base + 12], 1.0F, v1);
				mat.transform(-d[base + 5], d[base + 6], d[base + 7], 1.0F, v2);
				mat.transform(-d[base], d[base + 1], d[base + 2], 1.0F, v3);
				normMat.transform(-d[base + 20], d[base + 21], d[base + 22], n).normalize();
				int col = d[base + 23] > 0.5F ? primaryArgb : secondaryArgb;
				sink.acceptQuad(
						v0.x, v0.y, v0.z, d[base + 18], d[base + 19],
						v1.x, v1.y, v1.z, d[base + 13], d[base + 14],
						v2.x, v2.y, v2.z, d[base + 8], d[base + 9],
						v3.x, v3.y, v3.z, d[base + 3], d[base + 4],
						n.x, n.y, n.z, col
				);
			}
		}
	}

	private static VoxelThreeSegmentWing bakeVoxelSpriteWing(BufferedImage img, boolean ignoreBottomSwatchRow) {
		int texW = img.getWidth();
		int texH = img.getHeight();
		int scanMaxY = (ignoreBottomSwatchRow && texH == 64) ? 46 : texH;

		int minX = texW;
		int maxX = -1;
		int minY = scanMaxY;
		int maxY = -1;

		for (int y = 0; y < scanMaxY; y++) {
			for (int x = 0; x < texW; x++) {
				int alpha = (img.getRGB(x, y) >>> 24) & 0xFF;
				if (alpha >= 20) {
					if (x < minX) minX = x;
					if (x > maxX) maxX = x;
					if (y < minY) minY = y;
					if (y > maxY) maxY = y;
				}
			}
		}

		if (maxX < minX || maxY < minY) {
			QuadMesh empty = new QuadMesh(new float[0], 0);
			return new VoxelThreeSegmentWing(empty, empty, empty, 7.5F, 7.5F);
		}

		int attachLimitX = Math.min(maxX, minX + 3);
		int sumY = 0;
		int countY = 0;
		for (int y = minY; y <= maxY; y++) {
			for (int x = minX; x <= attachLimitX; x++) {
				if (((img.getRGB(x, y) >>> 24) & 0xFF) >= 20) {
					sumY += y;
					countY++;
				}
			}
		}
		float attachY = countY > 0 ? (sumY / (float) countY) : ((minY + maxY) * 0.5F);

		int spanPx = Math.max(1, maxX - minX + 1);
		float targetSpanUnits = 23.0F;
		float pixelSize = targetSpanUnits / spanPx;

		int split1Col = minX + Math.max(1, Math.round(spanPx * 0.36F));
		int split2Col = minX + Math.max(2, Math.round(spanPx * 0.70F));

		float seg1OriginUnits = (split1Col - minX) * pixelSize;
		float seg2OriginUnits = (split2Col - minX) * pixelSize;

		QuadBuilder b0 = new QuadBuilder();
		QuadBuilder b1 = new QuadBuilder();
		QuadBuilder b2 = new QuadBuilder();

		float halfDepth = 0.42F;
		float epsU = 0.05F / texW;
		float epsV = 0.05F / texH;

		for (int py = minY; py <= maxY; py++) {
			for (int px = minX; px <= maxX; px++) {
				int alpha = (img.getRGB(px, py) >>> 24) & 0xFF;
				if (alpha < 20) {
					continue;
				}

				QuadBuilder target;
				float originX;
				if (px < split1Col) {
					target = b0;
					originX = 0.0F;
				} else if (px < split2Col) {
					target = b1;
					originX = seg1OriginUnits;
				} else {
					target = b2;
					originX = seg2OriginUnits;
				}

				float x0 = (px - minX) * pixelSize - originX;
				float x1 = (px + 1 - minX) * pixelSize - originX;
				float y0 = (py - attachY) * pixelSize;
				float y1 = (py + 1 - attachY) * pixelSize;
				float z0 = -halfDepth;
				float z1 = halfDepth;

				UvRect uv = new UvRect(
						(px / (float) texW) + epsU,
						(py / (float) texH) + epsV,
						((px + 1) / (float) texW) - epsU,
						((py + 1) / (float) texH) - epsV
				);

				target.addFaceZNeg(x0, y0, x1, y1, z0, uv, true);
				target.addFaceZPos(x0, y0, x1, y1, z1, uv, true);

				boolean leftOpen = (px == minX) || (px == split1Col) || (px == split2Col)
						|| (((img.getRGB(px - 1, py) >>> 24) & 0xFF) < 20);
				boolean rightOpen = (px == maxX) || (px + 1 == split1Col) || (px + 1 == split2Col)
						|| (((img.getRGB(px + 1, py) >>> 24) & 0xFF) < 20);
				boolean topOpen = (py == minY) || (((img.getRGB(px, py - 1) >>> 24) & 0xFF) < 20);
				boolean bottomOpen = (py == maxY) || (py + 1 >= scanMaxY)
						|| (((img.getRGB(px, py + 1) >>> 24) & 0xFF) < 20);

				if (leftOpen) target.addFaceXNeg(x0, y0, y1, z0, z1, uv, true);
				if (rightOpen) target.addFaceXPos(x1, y0, y1, z0, z1, uv, true);
				if (topOpen) target.addFaceYNeg(x0, x1, y0, z0, z1, uv, true);
				if (bottomOpen) target.addFaceYPos(x0, x1, y1, z0, z1, uv, true);
			}
		}

		return new VoxelThreeSegmentWing(
				b0.build(),
				b1.build(),
				b2.build(),
				seg1OriginUnits,
				seg2OriginUnits - seg1OriginUnits
		);
	}

	private static QuadMesh buildDragonInnerMesh() {
		QuadBuilder b = new QuadBuilder();
		Vector3f shoulder = new Vector3f(0.0F, 0.0F, 0.0F);
		Vector3f spineLow = new Vector3f(0.0F, 3.6F, 0.05F);
		Vector3f midArm = new Vector3f(4.8F, -2.5F, 0.15F);
		Vector3f knuckle = new Vector3f(9.5F, -5.0F, 0.30F);
		Vector3f rib1Tip = new Vector3f(3.8F, 9.6F, 0.42F);
		Vector3f knuckleWebEnd = new Vector3f(9.5F, 8.8F, 0.45F);

		b.addTaperedBeam(shoulder, midArm, 0.78F, 0.68F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(midArm, knuckle, 0.68F, 0.62F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(midArm, rib1Tip, 0.44F, 0.20F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);

		b.addScallopedMembraneFan(midArm, spineLow, rib1Tip, 2.2F, 7, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP, false);
		b.addDoubleSidedTriangle(midArm, knuckle, knuckleWebEnd, SWATCH_DARK_MEMBRANE, false);
		b.addScallopedMembraneFan(midArm, rib1Tip, knuckleWebEnd, 2.8F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP, false);
		return b.build();
	}

	private static QuadMesh buildDragonOuterMesh() {
		QuadBuilder b = new QuadBuilder();
		Vector3f knuckle = new Vector3f(0.0F, 0.0F, 0.0F);
		Vector3f innerJoinLow = new Vector3f(0.0F, 13.8F, 0.15F);
		Vector3f clawTip = new Vector3f(0.9F, -2.7F, -0.15F);
		Vector3f midForearm = new Vector3f(7.5F, -1.3F, 0.12F);
		Vector3f outerWingTip = new Vector3f(15.2F, -0.6F, 0.25F);
		Vector3f rib2Tip = new Vector3f(3.0F, 15.6F, 0.35F);
		Vector3f rib3Tip = new Vector3f(9.6F, 12.2F, 0.30F);

		b.addTaperedBeam(knuckle, clawTip, 0.45F, 0.12F, SWATCH_HIGHLIGHT_PRIMARY, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(knuckle, midForearm, 0.60F, 0.46F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(midForearm, outerWingTip, 0.46F, 0.20F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(knuckle, rib2Tip, 0.45F, 0.18F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);
		b.addTaperedBeam(knuckle, rib3Tip, 0.42F, 0.18F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY, true);

		b.addScallopedMembraneFan(knuckle, innerJoinLow, rib2Tip, 1.4F, 5, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP, false);
		b.addScallopedMembraneFan(knuckle, rib2Tip, rib3Tip, 3.5F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP, false);
		b.addDoubleSidedTriangle(knuckle, midForearm, rib3Tip, SWATCH_DARK_MEMBRANE, false);
		b.addScallopedMembraneFan(midForearm, rib3Tip, outerWingTip, 3.4F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP, false);
		return b.build();
	}

	private static QuadMesh buildSculptedVoxelInnerMesh() {
		QuadBuilder b = new QuadBuilder();
		b.addAngledVoxelBox(0.0F, -0.8F, -0.70F, 4.2F, 2.2F, 1.40F, -0.46F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);
		b.addAngledVoxelBox(3.4F, -2.5F, -0.68F, 4.2F, 2.1F, 1.36F, -0.48F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);
		b.addAngledVoxelBox(6.8F, -4.1F, -0.65F, 4.0F, 2.0F, 1.30F, -0.42F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);

		float[] fx = {0.8F, 2.6F, 4.5F, 6.5F, 8.4F};
		float[] fy = {0.8F, -0.2F, -1.3F, -2.4F, -3.4F};
		float[] flen = {8.2F, 9.8F, 11.4F, 12.6F, 13.4F};
		float[] fang = {0.14F, 0.08F, 0.02F, -0.04F, -0.10F};
		for (int i = 0; i < fx.length; i++) {
			addThreeToneVoxelFeather(b, fx[i], fy[i], 0.05F + (i % 2) * 0.08F, 2.25F, flen[i], 0.88F, fang[i]);
		}

		float[] cx = {1.0F, 3.3F, 5.7F, 8.0F};
		float[] cy = {0.2F, -1.0F, -2.2F, -3.4F};
		float[] clen = {4.4F, 5.0F, 5.4F, 5.6F};
		for (int i = 0; i < cx.length; i++) {
			b.addAngledVoxelBox(cx[i], cy[i], -0.60F, 2.4F, clen[i], 1.20F, -0.06F, SWATCH_CREST_BONE, SWATCH_ACCENT_TIP, true);
		}
		return b.build();
	}

	private static QuadMesh buildSculptedVoxelOuterMesh() {
		QuadBuilder b = new QuadBuilder();
		b.addAngledVoxelBox(-0.2F, -0.9F, -0.62F, 5.2F, 1.9F, 1.24F, -0.16F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);
		b.addAngledVoxelBox(4.6F, -1.6F, -0.58F, 5.2F, 1.8F, 1.16F, -0.10F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);
		b.addAngledVoxelBox(9.4F, -2.0F, -0.52F, 5.4F, 1.6F, 1.04F, -0.05F, SWATCH_CREST_BONE, SWATCH_CREST_BONE, true);

		float[] px = {0.2F, 2.2F, 4.3F, 6.5F, 8.8F, 11.1F, 13.2F};
		float[] py = {0.4F, 0.1F, -0.3F, -0.6F, -0.9F, -1.1F, -1.2F};
		float[] plen = {14.2F, 15.0F, 14.6F, 13.6F, 12.0F, 9.8F, 7.2F};
		float[] pang = {-0.14F, -0.24F, -0.36F, -0.50F, -0.66F, -0.84F, -1.02F};
		for (int i = 0; i < px.length; i++) {
			addThreeToneVoxelFeather(b, px[i], py[i], (i % 2) * 0.08F, 2.35F, plen[i], 0.84F, pang[i]);
		}

		float[] cx = {0.4F, 3.2F, 6.2F, 9.2F};
		float[] cy = {0.0F, -0.4F, -0.8F, -1.1F};
		float[] clen = {5.4F, 5.2F, 4.6F, 3.8F};
		float[] cang = {-0.18F, -0.32F, -0.48F, -0.66F};
		for (int i = 0; i < cx.length; i++) {
			b.addAngledVoxelBox(cx[i], cy[i], -0.56F, 2.8F, clen[i], 1.12F, cang[i], SWATCH_HIGHLIGHT_PRIMARY, SWATCH_CREST_BONE, true);
		}
		return b.build();
	}

	private static QuadMesh buildCrystalCoreMesh() {
		QuadBuilder b = new QuadBuilder();
		b.addCrystalShard(new Vector3f(2.2F, -2.6F, 0.0F), new Vector3f(2.2F, 2.6F, 0.0F), 1.45F, 0.95F);
		b.addCrystalShard(new Vector3f(3.6F, -4.6F, 0.15F), new Vector3f(8.2F, -8.2F, 0.25F), 1.05F, 0.70F);
		b.addCrystalShard(new Vector3f(3.4F, 2.4F, 0.15F), new Vector3f(7.2F, 7.2F, 0.25F), 1.00F, 0.65F);
		return b.build();
	}

	private static QuadMesh buildCrystalShardsMesh() {
		QuadBuilder b = new QuadBuilder();
		b.addCrystalShard(new Vector3f(1.2F, -3.2F, 0.05F), new Vector3f(11.8F, -9.8F, 0.25F), 1.35F, 0.85F);
		b.addCrystalShard(new Vector3f(2.0F, -1.2F, -0.05F), new Vector3f(17.2F, -5.8F, 0.15F), 1.55F, 0.95F);
		b.addCrystalShard(new Vector3f(2.2F, 1.2F, 0.10F), new Vector3f(19.6F, -0.4F, 0.30F), 1.65F, 1.00F);
		b.addCrystalShard(new Vector3f(1.8F, 3.4F, -0.05F), new Vector3f(16.4F, 5.2F, 0.15F), 1.45F, 0.88F);
		b.addCrystalShard(new Vector3f(1.0F, 5.2F, 0.10F), new Vector3f(11.4F, 9.8F, 0.25F), 1.25F, 0.78F);
		return b.build();
	}

	private static void addThreeToneVoxelFeather(
			QuadBuilder b,
			float pivotX,
			float pivotY,
			float zCenter,
			float width,
			float totalLen,
			float depth,
			float zAngleRad
	) {
		float cos = (float) Math.cos(zAngleRad);
		float sin = (float) Math.sin(zAngleRad);
		float rootLen = totalLen * 0.20F;
		float bodyLen = totalLen * 0.54F;
		float tipLen = totalLen * 0.28F;

		b.addAngledVoxelBox(pivotX, pivotY, zCenter - depth * 0.5F, width, rootLen + 0.15F, depth, zAngleRad, SWATCH_DARK_MEMBRANE, SWATCH_DARK_MEMBRANE, true);
		float bodyX = pivotX - sin * rootLen;
		float bodyY = pivotY + cos * rootLen;
		b.addAngledVoxelBox(bodyX, bodyY, zCenter - depth * 0.5F, width, bodyLen + 0.15F, depth, zAngleRad, SWATCH_HIGHLIGHT_PRIMARY, SWATCH_HIGHLIGHT_PRIMARY, true);

		float tipOffset = rootLen + bodyLen;
		float tipW = width * 0.84F;
		float narrowShift = (width - tipW) * 0.5F;
		float tipX = pivotX - sin * tipOffset + cos * narrowShift;
		float tipY = pivotY + cos * tipOffset + sin * narrowShift;
		b.addAngledVoxelBox(tipX, tipY, zCenter - depth * 0.46F, tipW, tipLen, depth * 0.92F, zAngleRad, SWATCH_ACCENT_TIP, SWATCH_ACCENT_TIP, true);
	}

	private record UvRect(float u0, float v0, float u1, float v1) {
		static UvRect pixels64(float x0, float y0, float x1, float y1) {
			return new UvRect(x0 / 64.0F, y0 / 64.0F, x1 / 64.0F, y1 / 64.0F);
		}
	}

	private record QuadMesh(float[] data, int quadCount) {
	}

	private record VoxelThreeSegmentWing(
			QuadMesh seg0,
			QuadMesh seg1,
			QuadMesh seg2,
			float seg1PivotX,
			float seg2PivotX
	) {
	}

	private static final class QuadBuilder {
		private final List<Float> floats = new ArrayList<>(4096);
		private int count = 0;

		void addQuad(
				float x0, float y0, float z0, float u0, float v0,
				float x1, float y1, float z1, float u1, float v1,
				float x2, float y2, float z2, float u2, float v2,
				float x3, float y3, float z3, float u3, float v3,
				float nx, float ny, float nz,
				boolean primaryTint
		) {
			this.floats.add(x0); this.floats.add(y0); this.floats.add(z0); this.floats.add(u0); this.floats.add(v0);
			this.floats.add(x1); this.floats.add(y1); this.floats.add(z1); this.floats.add(u1); this.floats.add(v1);
			this.floats.add(x2); this.floats.add(y2); this.floats.add(z2); this.floats.add(u2); this.floats.add(v2);
			this.floats.add(x3); this.floats.add(y3); this.floats.add(z3); this.floats.add(u3); this.floats.add(v3);
			this.floats.add(nx); this.floats.add(ny); this.floats.add(nz);
			this.floats.add(primaryTint ? 1.0F : 0.0F);
			this.count++;
		}

		void addFaceZNeg(float x0, float y0, float x1, float y1, float z, UvRect uv, boolean primary) {
			addQuad(x1, y0, z, uv.u1, uv.v0, x0, y0, z, uv.u0, uv.v0, x0, y1, z, uv.u0, uv.v1, x1, y1, z, uv.u1, uv.v1, 0.0F, 0.0F, -1.0F, primary);
		}

		void addFaceZPos(float x0, float y0, float x1, float y1, float z, UvRect uv, boolean primary) {
			addQuad(x0, y0, z, uv.u0, uv.v0, x1, y0, z, uv.u1, uv.v0, x1, y1, z, uv.u1, uv.v1, x0, y1, z, uv.u0, uv.v1, 0.0F, 0.0F, 1.0F, primary);
		}

		void addFaceXNeg(float x, float y0, float y1, float z0, float z1, UvRect uv, boolean primary) {
			addQuad(x, y0, z0, uv.u0, uv.v0, x, y0, z1, uv.u1, uv.v0, x, y1, z1, uv.u1, uv.v1, x, y1, z0, uv.u0, uv.v1, -1.0F, 0.0F, 0.0F, primary);
		}

		void addFaceXPos(float x, float y0, float y1, float z0, float z1, UvRect uv, boolean primary) {
			addQuad(x, y0, z1, uv.u0, uv.v0, x, y0, z0, uv.u1, uv.v0, x, y1, z0, uv.u1, uv.v1, x, y1, z1, uv.u0, uv.v1, 1.0F, 0.0F, 0.0F, primary);
		}

		void addFaceYNeg(float x0, float x1, float y, float z0, float z1, UvRect uv, boolean primary) {
			addQuad(x1, y, z1, uv.u1, uv.v1, x0, y, z1, uv.u0, uv.v1, x0, y, z0, uv.u0, uv.v0, x1, y, z0, uv.u1, uv.v0, 0.0F, -1.0F, 0.0F, primary);
		}

		void addFaceYPos(float x0, float x1, float y, float z0, float z1, UvRect uv, boolean primary) {
			addQuad(x1, y, z0, uv.u1, uv.v0, x0, y, z0, uv.u0, uv.v0, x0, y, z1, uv.u0, uv.v1, x1, y, z1, uv.u1, uv.v1, 0.0F, 1.0F, 0.0F, primary);
		}

		void addAngledVoxelBox(float originX, float originY, float z0, float w, float h, float depth, float zAngleRad, UvRect mainUv, UvRect topEdgeUv, boolean primaryTint) {
			float cos = (float) Math.cos(zAngleRad);
			float sin = (float) Math.sin(zAngleRad);
			float z1 = z0 + depth;
			float tlX = originX, tlY = originY;
			float trX = originX + cos * w, trY = originY + sin * w;
			float brX = trX - sin * h, brY = trY + cos * h;
			float blX = originX - sin * h, blY = originY + cos * h;
			float upNx = sin, upNy = -cos;
			float rightNx = cos, rightNy = sin;

			addQuad(tlX, tlY, z1, mainUv.u0, mainUv.v0, trX, trY, z1, mainUv.u1, mainUv.v0, brX, brY, z1, mainUv.u1, mainUv.v1, blX, blY, z1, mainUv.u0, mainUv.v1, 0.0F, 0.0F, 1.0F, primaryTint);
			addQuad(trX, trY, z0, mainUv.u1, mainUv.v0, tlX, tlY, z0, mainUv.u0, mainUv.v0, blX, blY, z0, mainUv.u0, mainUv.v1, brX, brY, z0, mainUv.u1, mainUv.v1, 0.0F, 0.0F, -1.0F, primaryTint);
			addQuad(trX, trY, z1, topEdgeUv.u1, topEdgeUv.v1, tlX, tlY, z1, topEdgeUv.u0, topEdgeUv.v1, tlX, tlY, z0, topEdgeUv.u0, topEdgeUv.v0, trX, trY, z0, topEdgeUv.u1, topEdgeUv.v0, upNx, upNy, 0.0F, primaryTint);
			addQuad(brX, brY, z0, topEdgeUv.u1, topEdgeUv.v0, blX, blY, z0, topEdgeUv.u0, topEdgeUv.v0, blX, blY, z1, topEdgeUv.u0, topEdgeUv.v1, brX, brY, z1, topEdgeUv.u1, topEdgeUv.v1, -upNx, -upNy, 0.0F, primaryTint);
			addQuad(tlX, tlY, z0, mainUv.u0, mainUv.v0, tlX, tlY, z1, mainUv.u1, mainUv.v0, blX, blY, z1, mainUv.u1, mainUv.v1, blX, blY, z0, mainUv.u0, mainUv.v1, -rightNx, -rightNy, 0.0F, primaryTint);
			addQuad(trX, trY, z1, mainUv.u0, mainUv.v0, trX, trY, z0, mainUv.u1, mainUv.v0, brX, brY, z0, mainUv.u1, mainUv.v1, brX, brY, z1, mainUv.u0, mainUv.v1, rightNx, rightNy, 0.0F, primaryTint);
		}

		void addCrystalShard(Vector3f baseTip, Vector3f outerTip, float halfWidth, float halfDepth) {
			Vector3f axis = new Vector3f(outerTip).sub(baseTip);
			float len = axis.length();
			if (len < 1.0e-4F) return;
			Vector3f dir = new Vector3f(axis).div(len);
			Vector3f perp = new Vector3f(-dir.y, dir.x, 0.0F);
			if (perp.lengthSquared() < 1.0e-4F) perp.set(0.0F, 1.0F, 0.0F); else perp.normalize();
			Vector3f zAxis = new Vector3f(0.0F, 0.0F, 1.0F);

			Vector3f cA = new Vector3f(baseTip).fma(len * 0.26F, dir);
			Vector3f cB = new Vector3f(baseTip).fma(len * 0.68F, dir);

			Vector3f aTop = corner(cA, perp, zAxis, halfWidth, 0.0F);
			Vector3f aBack = corner(cA, perp, zAxis, 0.0F, halfDepth);
			Vector3f aBot = corner(cA, perp, zAxis, -halfWidth, 0.0F);
			Vector3f aFront = corner(cA, perp, zAxis, 0.0F, -halfDepth);

			Vector3f bTop = corner(cB, perp, zAxis, halfWidth * 0.85F, 0.0F);
			Vector3f bBack = corner(cB, perp, zAxis, 0.0F, halfDepth * 0.85F);
			Vector3f bBot = corner(cB, perp, zAxis, -halfWidth * 0.85F, 0.0F);
			Vector3f bFront = corner(cB, perp, zAxis, 0.0F, -halfDepth * 0.85F);

			addOrientedTriangle(baseTip, aBack, aTop, SWATCH_HIGHLIGHT_PRIMARY, true);
			addOrientedTriangle(baseTip, aBot, aBack, SWATCH_CREST_BONE, true);
			addOrientedTriangle(baseTip, aFront, aBot, SWATCH_DARK_MEMBRANE, true);
			addOrientedTriangle(baseTip, aTop, aFront, SWATCH_HIGHLIGHT_PRIMARY, true);

			addOrientedQuad(aTop, aBack, bBack, bTop, SWATCH_HIGHLIGHT_PRIMARY, true);
			addOrientedQuad(aBack, aBot, bBot, bBack, SWATCH_ACCENT_TIP, true);
			addOrientedQuad(aBot, aFront, bFront, bBot, SWATCH_DARK_MEMBRANE, true);
			addOrientedQuad(aFront, aTop, bTop, bFront, SWATCH_CREST_BONE, true);

			addOrientedTriangle(outerTip, bTop, bBack, SWATCH_HIGHLIGHT_PRIMARY, true);
			addOrientedTriangle(outerTip, bBack, bBot, SWATCH_CREST_BONE, true);
			addOrientedTriangle(outerTip, bBot, bFront, SWATCH_DARK_MEMBRANE, true);
			addOrientedTriangle(outerTip, bFront, bTop, SWATCH_HIGHLIGHT_PRIMARY, true);
		}

		void addOrientedTriangle(Vector3f p0, Vector3f p1, Vector3f p2, UvRect uv, boolean primaryTint) {
			Vector3f e1 = new Vector3f(p1).sub(p0);
			Vector3f e2 = new Vector3f(p2).sub(p0);
			Vector3f n = e1.cross(e2);
			if (n.lengthSquared() < 1.0e-6F) return;
			n.normalize();
			addQuad(p0.x, p0.y, p0.z, uv.u0, uv.v0, p1.x, p1.y, p1.z, uv.u1, uv.v0, p2.x, p2.y, p2.z, uv.u1, uv.v1, p2.x, p2.y, p2.z, uv.u0, uv.v1, n.x, n.y, n.z, primaryTint);
		}

		void addTaperedBeam(Vector3f a, Vector3f b, float rA, float rB, UvRect sideUv, UvRect topHighlightUv, boolean primaryTint) {
			Vector3f dir = new Vector3f(b).sub(a);
			if (dir.lengthSquared() < 1.0e-5F) return;
			dir.normalize();
			Vector3f perp = new Vector3f(dir.y, -dir.x, 0.0F);
			if (perp.lengthSquared() < 1.0e-5F) perp.set(0.0F, -1.0F, 0.0F); else { perp.normalize(); if (perp.y > 0.0F) perp.negate(); }
			Vector3f sideZ = new Vector3f(0.0F, 0.0F, 1.0F);

			Vector3f a0 = corner(a, perp, sideZ, rA, -rA * 0.85F);
			Vector3f a1 = corner(a, perp, sideZ, rA, rA * 0.85F);
			Vector3f a2 = corner(a, perp, sideZ, -rA, rA * 0.85F);
			Vector3f a3 = corner(a, perp, sideZ, -rA, -rA * 0.85F);
			Vector3f b0 = corner(b, perp, sideZ, rB, -rB * 0.85F);
			Vector3f b1 = corner(b, perp, sideZ, rB, rB * 0.85F);
			Vector3f b2 = corner(b, perp, sideZ, -rB, rB * 0.85F);
			Vector3f b3 = corner(b, perp, sideZ, -rB, -rB * 0.85F);

			addOrientedQuad(a1, b1, b0, a0, topHighlightUv, primaryTint);
			addOrientedQuad(a2, b2, b1, a1, sideUv, primaryTint);
			addOrientedQuad(a3, b3, b2, a2, sideUv, primaryTint);
			addOrientedQuad(a0, b0, b3, a3, sideUv, primaryTint);
			addOrientedQuad(a0, a3, a2, a1, sideUv, primaryTint);
			addOrientedQuad(b1, b2, b3, b0, sideUv, primaryTint);
		}

		private static Vector3f corner(Vector3f c, Vector3f u, Vector3f v, float su, float sv) {
			return new Vector3f(c.x + u.x * su + v.x * sv, c.y + u.y * su + v.y * sv, c.z + u.z * su + v.z * sv);
		}

		void addScallopedMembraneFan(Vector3f hub, Vector3f pStart, Vector3f pEnd, float archDepth, int slices, UvRect innerUv, UvRect edgeUv, boolean primaryTint) {
			Vector3f mid = new Vector3f(pStart).add(pEnd).mul(0.5F);
			Vector3f pullDir = new Vector3f(hub).sub(mid);
			if (pullDir.lengthSquared() > 1.0e-5F) pullDir.normalize();
			Vector3f prev = pStart;
			for (int i = 1; i <= slices; i++) {
				float t = i / (float) slices;
				float parabola = 4.0F * t * (1.0F - t);
				Vector3f cur = new Vector3f(
						pStart.x + (pEnd.x - pStart.x) * t + pullDir.x * archDepth * parabola,
						pStart.y + (pEnd.y - pStart.y) * t + pullDir.y * archDepth * parabola,
						pStart.z + (pEnd.z - pStart.z) * t + pullDir.z * (archDepth * 0.15F) * parabola
				);
				addDoubleSidedTriangle(hub, prev, cur, (i % 2 == 0) ? innerUv : edgeUv, primaryTint);
				prev = cur;
			}
		}

		void addDoubleSidedTriangle(Vector3f p0, Vector3f p1, Vector3f p2, UvRect uv, boolean primaryTint) {
			Vector3f e1 = new Vector3f(p1).sub(p0);
			Vector3f e2 = new Vector3f(p2).sub(p0);
			Vector3f n = e1.cross(e2);
			if (n.lengthSquared() < 1.0e-6F) return;
			n.normalize();
			addQuad(p0.x, p0.y, p0.z, uv.u0, uv.v0, p1.x, p1.y, p1.z, uv.u1, uv.v0, p2.x, p2.y, p2.z, uv.u1, uv.v1, p2.x, p2.y, p2.z, uv.u0, uv.v1, n.x, n.y, n.z, primaryTint);
			addQuad(p0.x, p0.y, p0.z, uv.u0, uv.v0, p2.x, p2.y, p2.z, uv.u1, uv.v1, p1.x, p1.y, p1.z, uv.u1, uv.v0, p1.x, p1.y, p1.z, uv.u0, uv.v1, -n.x, -n.y, -n.z, primaryTint);
		}

		void addOrientedQuad(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, UvRect uv, boolean primaryTint) {
			Vector3f e1 = new Vector3f(p1).sub(p0);
			Vector3f e2 = new Vector3f(p3).sub(p0);
			Vector3f n = e1.cross(e2);
			if (n.lengthSquared() < 1.0e-6F) n.set(0.0F, 0.0F, 1.0F); else n.normalize();
			addQuad(p0.x, p0.y, p0.z, uv.u0, uv.v0, p1.x, p1.y, p1.z, uv.u1, uv.v0, p2.x, p2.y, p2.z, uv.u1, uv.v1, p3.x, p3.y, p3.z, uv.u0, uv.v1, n.x, n.y, n.z, primaryTint);
		}

		QuadMesh build() {
			float[] arr = new float[this.floats.size()];
			for (int i = 0; i < arr.length; i++) {
				arr[i] = this.floats.get(i);
			}
			return new QuadMesh(arr, this.count);
		}
	}
}
