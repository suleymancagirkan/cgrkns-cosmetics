package dev.suleyman.cgrknshdskins.wing;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.suleyman.cgrknshdskins.CgrknSHdSkins;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.world.item.Items;
import org.joml.Vector3f;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * High-craft 3D Wing Geometry Engine supporting three distinct Minecraft cosmetic wing architectures:
 * <ol>
 *   <li><b>PIXEL_FEATHER</b>: CraftRise-style high-detail pixel-art sprites (and custom uploaded PNGs)
 *       extruded into solid 3D voxels across 3 articulated ripple-flapping joints.</li>
 *   <li><b>SCULPTED_DRAGON</b>: Classic 3D Dragon/Bat wing ("Kanat Modu") with tapered 3D bone beams,
 *       knuckle horn claw, 3 radiating 3D finger ribs, and curved parabolic scalloped membranes.</li>
 *   <li><b>SCULPTED_VOXEL</b>: Multi-layered 3D Blockbench-style voxel feather glider (Phoenix / Archangel)
 *       with stepped 3D crest armor, covert plumes, and 12 fanned 3D flight feather blades per wing.</li>
 * </ol>
 */
public final class WingGeometryRenderer {
	private static final Map<Identifier, VoxelThreeSegmentWing> VOXEL_SPRITE_CACHE = new ConcurrentHashMap<>();

	// Material swatch UVs in the bottom row (y = 48..63 of 64x64) of preset textures:
	// Swatch 0 (x=0..15): Bone / Crest
	// Swatch 1 (x=16..31): Dark Membrane / Root Shadow
	// Swatch 2 (x=32..47): Bone Highlight / Primary Feather Body
	// Swatch 3 (x=48..63): Mid Membrane / Accent Feather Tip
	private static final UvRect SWATCH_CREST_BONE = UvRect.pixels64(1, 49, 15, 63);
	private static final UvRect SWATCH_DARK_MEMBRANE = UvRect.pixels64(17, 49, 31, 63);
	private static final UvRect SWATCH_HIGHLIGHT_PRIMARY = UvRect.pixels64(33, 49, 47, 63);
	private static final UvRect SWATCH_ACCENT_TIP = UvRect.pixels64(49, 49, 63, 63);

	private static final QuadMesh DRAGON_INNER_MESH = buildDragonInnerMesh();
	private static final QuadMesh DRAGON_OUTER_MESH = buildDragonOuterMesh();
	private static final QuadMesh VOXEL_INNER_MESH = buildSculptedVoxelInnerMesh();
	private static final QuadMesh VOXEL_OUTER_MESH = buildSculptedVoxelOuterMesh();

	private WingGeometryRenderer() {
	}

	public static void registerCustomWingBytes(Identifier textureId, byte[] pngBytes) {
		if (textureId == null || pngBytes == null || pngBytes.length < 24) {
			return;
		}
		try (NativeImage img = NativeImage.read(pngBytes)) {
			VOXEL_SPRITE_CACHE.put(textureId, bakeVoxelSpriteWing(img, false));
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to bake 3D voxel mesh for custom wing {}", textureId, e);
		}
	}

	public static void evictTexture(Identifier textureId) {
		if (textureId != null) {
			VOXEL_SPRITE_CACHE.remove(textureId);
		}
	}

	public static void clearCache() {
		VOXEL_SPRITE_CACHE.clear();
	}

	public static void submitWing(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			AvatarRenderState state,
			WingStyle style,
			Identifier texture
	) {
		boolean wearingChestArmor = !state.chestEquipment.isEmpty() && !state.chestEquipment.is(Items.ELYTRA);
		float backZ = wearingChestArmor ? 2.95F : 2.20F;

		float time = state.ageInTicks;
		float moveSpeed = Math.min(1.0F, state.walkAnimationSpeed);
		boolean elytraEquipped = state.chestEquipment.is(Items.ELYTRA);
		float glideFactor = Math.min(1.0F, state.fallFlyingTimeInTicks / 8.0F);
		// In GUI Elytra preview mode, chestEquipment is ELYTRA with fallFlyingTimeInTicks == 0; spread wings slightly too!
		float showcaseSpread = (elytraEquipped && glideFactor < 0.05F) ? 0.55F : glideFactor;

		poseStack.pushPose();
		// Convert PoseStack from block units (1.0 = 16px) to standard Minecraft model pixel units (1.0 = 1px)
		poseStack.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);

		switch (style) {
			case SCULPTED_DRAGON -> renderTwoJointSculpted(
					poseStack, collector, packedLight, texture,
					DRAGON_INNER_MESH, DRAGON_OUTER_MESH,
					1.55F, 3.6F, backZ,
					9.5F, -5.0F, 0.30F,
					time, moveSpeed, showcaseSpread, state.isCrouching
			);
			case SCULPTED_VOXEL -> renderTwoJointSculpted(
					poseStack, collector, packedLight, texture,
					VOXEL_INNER_MESH, VOXEL_OUTER_MESH,
					1.35F, 3.8F, backZ,
					10.0F, -5.2F, 0.20F,
					time, moveSpeed, showcaseSpread, state.isCrouching
			);
			case PIXEL_FEATHER -> {
				VoxelThreeSegmentWing mesh = getOrBakePresetOrCustomSprite(texture);
				if (mesh != null) {
					renderThreeJointVoxelSprite(
							poseStack, collector, packedLight, texture, mesh,
							1.10F, 4.7F, backZ,
							time, moveSpeed, showcaseSpread, state.isCrouching
					);
				}
			}
		}

		poseStack.popPose();
	}

	// =========================================================================
	// 1) 3-Joint Voxel-Extruded Pixel-Art Renderer (CraftRise + Custom PNGs)
	// =========================================================================

	private static void renderThreeJointVoxelSprite(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			Identifier texture,
			VoxelThreeSegmentWing wing,
			float pivotX,
			float pivotY,
			float backZ,
			float time,
			float moveSpeed,
			float glideSpread,
			boolean crouching
	) {
		float idleWave0 = (float) Math.sin(time * 0.085F);
		float idleWave1 = (float) Math.sin(time * 0.085F - 0.65F);
		float idleWave2 = (float) Math.sin(time * 0.085F - 1.25F);

		float runWave0 = (float) Math.sin(time * 0.34F) * moveSpeed;
		float runWave1 = (float) Math.sin(time * 0.34F - 0.55F) * moveSpeed;
		float runWave2 = (float) Math.sin(time * 0.34F - 1.10F) * moveSpeed;

		float baseYaw = 0.40F - glideSpread * 0.25F + idleWave0 * 0.075F + runWave0 * 0.20F;
		float baseRoll = -0.05F - glideSpread * 0.16F + idleWave0 * 0.035F - moveSpeed * 0.06F;
		float basePitch = crouching ? 0.22F : (0.07F + moveSpeed * 0.06F);

		float midYaw = 0.12F - glideSpread * 0.08F + idleWave1 * 0.085F + runWave1 * 0.18F;
		float midRoll = idleWave1 * 0.03F;

		float tipYaw = 0.10F - glideSpread * 0.07F + idleWave2 * 0.095F + runWave2 * 0.20F;
		float tipRoll = idleWave2 * 0.04F;

		var renderType = RenderTypes.entityTranslucent(texture);

		// Left Wing (+X) and Right Wing (-X, mirrored)
		for (int side = 0; side < 2; side++) {
			boolean mirror = (side == 1);
			float sign = mirror ? -1.0F : 1.0F;

			poseStack.pushPose();
			poseStack.translate(sign * pivotX, pivotY, backZ);
			poseStack.rotate(Axis.XP.rotation(basePitch));
			poseStack.rotate(Axis.YP.rotation(-sign * baseYaw));
			poseStack.rotate(Axis.ZP.rotation(sign * baseRoll));
			submitQuadMesh(poseStack, collector, renderType, wing.seg0, packedLight, mirror);

			poseStack.translate(sign * wing.seg1PivotX, 0.0F, 0.0F);
			poseStack.rotate(Axis.YP.rotation(-sign * midYaw));
			poseStack.rotate(Axis.ZP.rotation(sign * midRoll));
			submitQuadMesh(poseStack, collector, renderType, wing.seg1, packedLight, mirror);

			poseStack.translate(sign * wing.seg2PivotX, 0.0F, 0.0F);
			poseStack.rotate(Axis.YP.rotation(-sign * tipYaw));
			poseStack.rotate(Axis.ZP.rotation(sign * tipRoll));
			submitQuadMesh(poseStack, collector, renderType, wing.seg2, packedLight, mirror);

			poseStack.popPose();
		}
	}

	private static VoxelThreeSegmentWing getOrBakePresetOrCustomSprite(Identifier textureId) {
		VoxelThreeSegmentWing cached = VOXEL_SPRITE_CACHE.get(textureId);
		if (cached != null) {
			return cached;
		}
		Minecraft mc = Minecraft.getInstance();
		if (mc == null || mc.getResourceManager() == null) {
			return null;
		}
		Optional<Resource> resOpt = mc.getResourceManager().getResource(textureId);
		if (resOpt.isEmpty()) {
			return null;
		}
		boolean isBuiltInPreset = CgrknSHdSkins.MOD_ID.equals(textureId.getNamespace())
				&& textureId.getPath().startsWith("textures/wings/");
		try (InputStream in = resOpt.get().open(); NativeImage img = NativeImage.read(in)) {
			VoxelThreeSegmentWing baked = bakeVoxelSpriteWing(img, isBuiltInPreset);
			VOXEL_SPRITE_CACHE.put(textureId, baked);
			return baked;
		} catch (Exception e) {
			CgrknSHdSkins.LOGGER.warn("Failed to read wing sprite resource {}", textureId, e);
			return null;
		}
	}

	private static VoxelThreeSegmentWing bakeVoxelSpriteWing(NativeImage img, boolean ignoreBottomSwatchRow) {
		int texW = img.getWidth();
		int texH = img.getHeight();
		int scanMaxY = (ignoreBottomSwatchRow && texH == 64) ? 46 : texH;

		int minX = texW;
		int maxX = -1;
		int minY = scanMaxY;
		int maxY = -1;

		for (int y = 0; y < scanMaxY; y++) {
			for (int x = 0; x < texW; x++) {
				int alpha = (img.getPixel(x, y) >>> 24) & 0xFF;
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

		// Find vertical center of shoulder attachment near minX..minX+3
		int attachLimitX = Math.min(maxX, minX + 3);
		int sumY = 0;
		int countY = 0;
		for (int y = minY; y <= maxY; y++) {
			for (int x = minX; x <= attachLimitX; x++) {
				if (((img.getPixel(x, y) >>> 24) & 0xFF) >= 20) {
					sumY += y;
					countY++;
				}
			}
		}
		float attachY = countY > 0 ? (sumY / (float) countY) : ((minY + maxY) * 0.5F);

		int spanPx = Math.max(1, maxX - minX + 1);
		float targetSpanUnits = 23.0F; // ~1.44 blocks per wing -> ~3.0 blocks full CraftRise wingspan
		float pixelSize = targetSpanUnits / spanPx;

		int split1Col = minX + Math.max(1, Math.round(spanPx * 0.36F));
		int split2Col = minX + Math.max(2, Math.round(spanPx * 0.70F));

		float seg1OriginUnits = (split1Col - minX) * pixelSize;
		float seg2OriginUnits = (split2Col - minX) * pixelSize;

		QuadBuilder b0 = new QuadBuilder();
		QuadBuilder b1 = new QuadBuilder();
		QuadBuilder b2 = new QuadBuilder();

		float halfDepth = 0.42F; // 0.84 model-pixel solid 3D voxel extrusion
		float epsU = 0.05F / texW;
		float epsV = 0.05F / texH;

		for (int py = minY; py <= maxY; py++) {
			for (int px = minX; px <= maxX; px++) {
				int alpha = (img.getPixel(px, py) >>> 24) & 0xFF;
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

				// Front (-Z) & Back (+Z) voxel faces
				target.addFaceZNeg(x0, y0, x1, y1, z0, uv);
				target.addFaceZPos(x0, y0, x1, y1, z1, uv);

				// 3D silhouette & joint side walls
				boolean leftOpen = (px == minX) || (px == split1Col) || (px == split2Col)
						|| (((img.getPixel(px - 1, py) >>> 24) & 0xFF) < 20);
				boolean rightOpen = (px == maxX) || (px + 1 == split1Col) || (px + 1 == split2Col)
						|| (((img.getPixel(px + 1, py) >>> 24) & 0xFF) < 20);
				boolean topOpen = (py == minY) || (((img.getPixel(px, py - 1) >>> 24) & 0xFF) < 20);
				boolean bottomOpen = (py == maxY) || (py + 1 >= scanMaxY)
						|| (((img.getPixel(px, py + 1) >>> 24) & 0xFF) < 20);

				if (leftOpen) target.addFaceXNeg(x0, y0, y1, z0, z1, uv);
				if (rightOpen) target.addFaceXPos(x1, y0, y1, z0, z1, uv);
				if (topOpen) target.addFaceYNeg(x0, x1, y0, z0, z1, uv);
				if (bottomOpen) target.addFaceYPos(x0, x1, y1, z0, z1, uv);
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

	// =========================================================================
	// 2) 2-Joint Sculpted 3D Renderer (Dragon Bone & Layered Voxel Feather)
	// =========================================================================

	private static void renderTwoJointSculpted(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			int packedLight,
			Identifier texture,
			QuadMesh innerMesh,
			QuadMesh outerMesh,
			float pivotX,
			float pivotY,
			float backZ,
			float knuckleX,
			float knuckleY,
			float knuckleZ,
			float time,
			float moveSpeed,
			float glideSpread,
			boolean crouching
	) {
		float idle0 = (float) Math.sin(time * 0.085F);
		float idle1 = (float) Math.sin(time * 0.085F - 0.70F);
		float run0 = (float) Math.sin(time * 0.36F) * moveSpeed;
		float run1 = (float) Math.sin(time * 0.36F - 0.65F) * moveSpeed;
		float glideBeat = glideSpread > 0.6F ? (float) Math.sin(time * 0.44F) * 0.14F * glideSpread : 0.0F;

		float innerYaw = 0.44F - glideSpread * 0.30F + idle0 * 0.08F + run0 * 0.22F + glideBeat * 0.5F;
		float innerRoll = -0.06F - glideSpread * 0.18F + idle0 * 0.04F - moveSpeed * 0.08F - glideBeat * 0.4F;
		float innerPitch = crouching ? 0.24F : (0.08F + moveSpeed * 0.07F);

		float outerYaw = 0.20F - glideSpread * 0.14F + idle1 * 0.11F + run1 * 0.24F + glideBeat * 0.7F;
		float outerRoll = 0.04F - glideSpread * 0.08F + idle1 * 0.05F;

		var renderType = RenderTypes.entityTranslucent(texture);

		for (int side = 0; side < 2; side++) {
			boolean mirror = (side == 1);
			float sign = mirror ? -1.0F : 1.0F;

			poseStack.pushPose();
			poseStack.translate(sign * pivotX, pivotY, backZ);
			poseStack.rotate(Axis.XP.rotation(innerPitch));
			poseStack.rotate(Axis.YP.rotation(-sign * innerYaw));
			poseStack.rotate(Axis.ZP.rotation(sign * innerRoll));
			submitQuadMesh(poseStack, collector, renderType, innerMesh, packedLight, mirror);

			poseStack.translate(sign * knuckleX, knuckleY, knuckleZ);
			poseStack.rotate(Axis.YP.rotation(-sign * outerYaw));
			poseStack.rotate(Axis.ZP.rotation(sign * outerRoll));
			submitQuadMesh(poseStack, collector, renderType, outerMesh, packedLight, mirror);

			poseStack.popPose();
		}
	}

	// =========================================================================
	// Sculpted Geometry Builders: Classic 3D Dragon & 3D Layered Voxel Feathers
	// =========================================================================

	private static QuadMesh buildDragonInnerMesh() {
		QuadBuilder b = new QuadBuilder();

		Vector3f shoulder = new Vector3f(0.0F, 0.0F, 0.0F);
		Vector3f spineLow = new Vector3f(0.0F, 3.6F, 0.05F);
		Vector3f midArm = new Vector3f(4.8F, -2.5F, 0.15F);
		Vector3f knuckle = new Vector3f(9.5F, -5.0F, 0.30F);
		Vector3f rib1Tip = new Vector3f(3.8F, 9.6F, 0.42F);
		Vector3f knuckleWebEnd = new Vector3f(9.5F, 8.8F, 0.45F);

		// Thick 3D tapered humerus bone + shoulder joint socket + inner finger rib 1
		b.addTaperedBeam(shoulder, midArm, 0.78F, 0.68F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);
		b.addTaperedBeam(midArm, knuckle, 0.68F, 0.62F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);
		b.addTaperedBeam(midArm, rib1Tip, 0.44F, 0.20F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);

		// Scalloped bat membrane webs (double-sided smooth parabolic arches!)
		b.addScallopedMembraneFan(midArm, spineLow, rib1Tip, 2.2F, 7, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP);
		// Upper triangle between midArm, knuckle, and rib1Tip/knuckleWebEnd
		b.addDoubleSidedTriangle(midArm, knuckle, knuckleWebEnd, SWATCH_DARK_MEMBRANE);
		b.addScallopedMembraneFan(midArm, rib1Tip, knuckleWebEnd, 2.8F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP);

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

		// 3D Knuckle Claw Spike + Leading-Edge Forearm Bone + 2 Radiating Outer Finger Ribs
		b.addTaperedBeam(knuckle, clawTip, 0.45F, 0.12F, SWATCH_HIGHLIGHT_PRIMARY, SWATCH_HIGHLIGHT_PRIMARY);
		b.addTaperedBeam(knuckle, midForearm, 0.60F, 0.46F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);
		b.addTaperedBeam(midForearm, outerWingTip, 0.46F, 0.20F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);

		b.addTaperedBeam(knuckle, rib2Tip, 0.45F, 0.18F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);
		b.addTaperedBeam(knuckle, rib3Tip, 0.42F, 0.18F, SWATCH_CREST_BONE, SWATCH_HIGHLIGHT_PRIMARY);

		// Seamless bridge web + two deep dramatic parabolic bat-wing membrane arches
		b.addScallopedMembraneFan(knuckle, innerJoinLow, rib2Tip, 1.4F, 5, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP);
		b.addScallopedMembraneFan(knuckle, rib2Tip, rib3Tip, 3.5F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP);
		b.addDoubleSidedTriangle(knuckle, midForearm, rib3Tip, SWATCH_DARK_MEMBRANE);
		b.addScallopedMembraneFan(midForearm, rib3Tip, outerWingTip, 3.4F, 8, SWATCH_DARK_MEMBRANE, SWATCH_ACCENT_TIP);

		return b.build();
	}

	private static QuadMesh buildSculptedVoxelInnerMesh() {
		QuadBuilder b = new QuadBuilder();

		// 1) Stepped 3D Upper Crest Armor Ridge rising from (0,0) to (10.0, -5.2)
		b.addAngledVoxelBox(0.0F, -0.8F, -0.70F, 4.2F, 2.2F, 1.40F, -0.46F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);
		b.addAngledVoxelBox(3.4F, -2.5F, -0.68F, 4.2F, 2.1F, 1.36F, -0.48F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);
		b.addAngledVoxelBox(6.8F, -4.1F, -0.65F, 4.0F, 2.0F, 1.30F, -0.42F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);

		// 2) 5 Stepped 3D Secondary Flight Feathers (3-tier shaded voxel blocks: shadow root + primary body + accent tip)
		float[] fx = {0.8F, 2.6F, 4.5F, 6.5F, 8.4F};
		float[] fy = {0.8F, -0.2F, -1.3F, -2.4F, -3.4F};
		float[] flen = {8.2F, 9.8F, 11.4F, 12.6F, 13.4F};
		float[] fang = {0.14F, 0.08F, 0.02F, -0.04F, -0.10F};

		for (int i = 0; i < fx.length; i++) {
			addThreeToneVoxelFeather(b, fx[i], fy[i], 0.05F + (i % 2) * 0.08F, 2.25F, flen[i], 0.88F, fang[i]);
		}

		// 3) Overlapping 3D Upper Covert Plume Voxels (sit slightly thicker in Z for real 3D layered relief!)
		float[] cx = {1.0F, 3.3F, 5.7F, 8.0F};
		float[] cy = {0.2F, -1.0F, -2.2F, -3.4F};
		float[] clen = {4.4F, 5.0F, 5.4F, 5.6F};
		for (int i = 0; i < cx.length; i++) {
			b.addAngledVoxelBox(cx[i], cy[i], -0.60F, 2.4F, clen[i], 1.20F, -0.06F, SWATCH_CREST_BONE, SWATCH_ACCENT_TIP);
		}

		return b.build();
	}

	private static QuadMesh buildSculptedVoxelOuterMesh() {
		QuadBuilder b = new QuadBuilder();

		// 1) Stepped 3D Outer Crest Ridge sweeping out from (0,0) to (14.5, -1.6)
		b.addAngledVoxelBox(-0.2F, -0.9F, -0.62F, 5.2F, 1.9F, 1.24F, -0.16F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);
		b.addAngledVoxelBox(4.6F, -1.6F, -0.58F, 5.2F, 1.8F, 1.16F, -0.10F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);
		b.addAngledVoxelBox(9.4F, -2.0F, -0.52F, 5.4F, 1.6F, 1.04F, -0.05F, SWATCH_CREST_BONE, SWATCH_CREST_BONE);

		// 2) 7 Fanned Stepped 3D Primary Flight Feather Blades (exact Reference 3 voxel glider steps!)
		float[] px = {0.2F, 2.2F, 4.3F, 6.5F, 8.8F, 11.1F, 13.2F};
		float[] py = {0.4F, 0.1F, -0.3F, -0.6F, -0.9F, -1.1F, -1.2F};
		float[] plen = {14.2F, 15.0F, 14.6F, 13.6F, 12.0F, 9.8F, 7.2F};
		float[] pang = {-0.14F, -0.24F, -0.36F, -0.50F, -0.66F, -0.84F, -1.02F};

		for (int i = 0; i < px.length; i++) {
			addThreeToneVoxelFeather(b, px[i], py[i], (i % 2) * 0.08F, 2.35F, plen[i], 0.84F, pang[i]);
		}

		// 3) Outer 3D Covert Layer Voxels
		float[] cx = {0.4F, 3.2F, 6.2F, 9.2F};
		float[] cy = {0.0F, -0.4F, -0.8F, -1.1F};
		float[] clen = {5.4F, 5.2F, 4.6F, 3.8F};
		float[] cang = {-0.18F, -0.32F, -0.48F, -0.66F};
		for (int i = 0; i < cx.length; i++) {
			b.addAngledVoxelBox(cx[i], cy[i], -0.56F, 2.8F, clen[i], 1.12F, cang[i], SWATCH_HIGHLIGHT_PRIMARY, SWATCH_CREST_BONE);
		}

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

		// Root shadow segment
		b.addAngledVoxelBox(
				pivotX, pivotY, zCenter - depth * 0.5F,
				width, rootLen + 0.15F, depth, zAngleRad,
				SWATCH_DARK_MEMBRANE, SWATCH_DARK_MEMBRANE
		);

		// Main primary feather segment (offset along rotated +Y feather axis: dx = -sin*L, dy = cos*L)
		float bodyX = pivotX - sin * rootLen;
		float bodyY = pivotY + cos * rootLen;
		b.addAngledVoxelBox(
				bodyX, bodyY, zCenter - depth * 0.5F,
				width, bodyLen + 0.15F, depth, zAngleRad,
				SWATCH_HIGHLIGHT_PRIMARY, SWATCH_HIGHLIGHT_PRIMARY
		);

		// Stepped slightly narrower accent tip segment
		float tipOffset = rootLen + bodyLen;
		float tipW = width * 0.84F;
		float narrowShift = (width - tipW) * 0.5F;
		float tipX = pivotX - sin * tipOffset + cos * narrowShift;
		float tipY = pivotY + cos * tipOffset + sin * narrowShift;
		b.addAngledVoxelBox(
				tipX, tipY, zCenter - depth * 0.46F,
				tipW, tipLen, depth * 0.92F, zAngleRad,
				SWATCH_ACCENT_TIP, SWATCH_ACCENT_TIP
		);
	}

	// =========================================================================
	// Low-Allocation Pre-Baked Quad Mesh Submission
	// =========================================================================

	private static void submitQuadMesh(
			PoseStack poseStack,
			SubmitNodeCollector collector,
			net.minecraft.client.renderer.rendertype.RenderType renderType,
			QuadMesh mesh,
			int packedLight,
			boolean mirrorX
	) {
		if (mesh.quadCount == 0) {
			return;
		}
		collector.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> {
			float[] d = mesh.data;
			int total = mesh.quadCount * 23;
			if (!mirrorX) {
				for (int base = 0; base < total; base += 23) {
					float nx = d[base + 20];
					float ny = d[base + 21];
					float nz = d[base + 22];
					emitVertex(consumer, pose, d[base], d[base + 1], d[base + 2], d[base + 3], d[base + 4], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, d[base + 5], d[base + 6], d[base + 7], d[base + 8], d[base + 9], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, d[base + 10], d[base + 11], d[base + 12], d[base + 13], d[base + 14], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, d[base + 15], d[base + 16], d[base + 17], d[base + 18], d[base + 19], packedLight, nx, ny, nz);
				}
			} else {
				// Mirror across X=0 and reverse vertex order (3 -> 2 -> 1 -> 0) to preserve outward CCW winding!
				for (int base = 0; base < total; base += 23) {
					float nx = -d[base + 20];
					float ny = d[base + 21];
					float nz = d[base + 22];
					emitVertex(consumer, pose, -d[base + 15], d[base + 16], d[base + 17], d[base + 18], d[base + 19], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, -d[base + 10], d[base + 11], d[base + 12], d[base + 13], d[base + 14], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, -d[base + 5], d[base + 6], d[base + 7], d[base + 8], d[base + 9], packedLight, nx, ny, nz);
					emitVertex(consumer, pose, -d[base], d[base + 1], d[base + 2], d[base + 3], d[base + 4], packedLight, nx, ny, nz);
				}
			}
		});
	}

	private static void emitVertex(
			VertexConsumer consumer,
			PoseStack.Pose pose,
			float x,
			float y,
			float z,
			float u,
			float v,
			int packedLight,
			float nx,
			float ny,
			float nz
	) {
		consumer.addVertex(pose, x, y, z)
				.setColor(-1)
				.setUv(u, v)
				.setOverlay(OverlayTexture.NO_OVERLAY)
				.setLight(packedLight)
				.setNormal(pose, nx, ny, nz);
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
		// 23 floats per quad: 4 * (x, y, z, u, v) + (nx, ny, nz)
		private final List<Float> floats = new ArrayList<>(4096);
		private int count = 0;

		void addQuad(
				float x0, float y0, float z0, float u0, float v0,
				float x1, float y1, float z1, float u1, float v1,
				float x2, float y2, float z2, float u2, float v2,
				float x3, float y3, float z3, float u3, float v3,
				float nx, float ny, float nz
		) {
			this.floats.add(x0); this.floats.add(y0); this.floats.add(z0); this.floats.add(u0); this.floats.add(v0);
			this.floats.add(x1); this.floats.add(y1); this.floats.add(z1); this.floats.add(u1); this.floats.add(v1);
			this.floats.add(x2); this.floats.add(y2); this.floats.add(z2); this.floats.add(u2); this.floats.add(v2);
			this.floats.add(x3); this.floats.add(y3); this.floats.add(z3); this.floats.add(u3); this.floats.add(v3);
			this.floats.add(nx); this.floats.add(ny); this.floats.add(nz);
			this.count++;
		}

		// Exact ModelPart$Cube right-handed face windings verified against 26.4.1 bytecode:
		void addFaceZNeg(float x0, float y0, float x1, float y1, float z, UvRect uv) {
			addQuad(
					x1, y0, z, uv.u1, uv.v0,
					x0, y0, z, uv.u0, uv.v0,
					x0, y1, z, uv.u0, uv.v1,
					x1, y1, z, uv.u1, uv.v1,
					0.0F, 0.0F, -1.0F
			);
		}

		void addFaceZPos(float x0, float y0, float x1, float y1, float z, UvRect uv) {
			addQuad(
					x0, y0, z, uv.u0, uv.v0,
					x1, y0, z, uv.u1, uv.v0,
					x1, y1, z, uv.u1, uv.v1,
					x0, y1, z, uv.u0, uv.v1,
					0.0F, 0.0F, 1.0F
			);
		}

		void addFaceXNeg(float x, float y0, float y1, float z0, float z1, UvRect uv) {
			addQuad(
					x, y0, z0, uv.u0, uv.v0,
					x, y0, z1, uv.u1, uv.v0,
					x, y1, z1, uv.u1, uv.v1,
					x, y1, z0, uv.u0, uv.v1,
					-1.0F, 0.0F, 0.0F
			);
		}

		void addFaceXPos(float x, float y0, float y1, float z0, float z1, UvRect uv) {
			addQuad(
					x, y0, z1, uv.u0, uv.v0,
					x, y0, z0, uv.u1, uv.v0,
					x, y1, z0, uv.u1, uv.v1,
					x, y1, z1, uv.u0, uv.v1,
					1.0F, 0.0F, 0.0F
			);
		}

		void addFaceYNeg(float x0, float x1, float y, float z0, float z1, UvRect uv) {
			addQuad(
					x1, y, z1, uv.u1, uv.v1,
					x0, y, z1, uv.u0, uv.v1,
					x0, y, z0, uv.u0, uv.v0,
					x1, y, z0, uv.u1, uv.v0,
					0.0F, -1.0F, 0.0F
			);
		}

		void addFaceYPos(float x0, float x1, float y, float z0, float z1, UvRect uv) {
			addQuad(
					x1, y, z0, uv.u1, uv.v0,
					x0, y, z0, uv.u0, uv.v0,
					x0, y, z1, uv.u0, uv.v1,
					x1, y, z1, uv.u1, uv.v1,
					0.0F, 1.0F, 0.0F
			);
		}

		void addAngledVoxelBox(
				float originX,
				float originY,
				float z0,
				float w,
				float h,
				float depth,
				float zAngleRad,
				UvRect mainUv,
				UvRect topEdgeUv
		) {
			float cos = (float) Math.cos(zAngleRad);
			float sin = (float) Math.sin(zAngleRad);
			float z1 = z0 + depth;

			// 4 rotated XY corners: TL(0,0), TR(w,0), BR(w,h), BL(0,h)
			float tlX = originX, tlY = originY;
			float trX = originX + cos * w, trY = originY + sin * w;
			float brX = trX - sin * h, brY = trY + cos * h;
			float blX = originX - sin * h, blY = originY + cos * h;

			float upNx = sin, upNy = -cos;
			float rightNx = cos, rightNy = sin;

			// +Z Back face
			addQuad(
					tlX, tlY, z1, mainUv.u0, mainUv.v0,
					trX, trY, z1, mainUv.u1, mainUv.v0,
					brX, brY, z1, mainUv.u1, mainUv.v1,
					blX, blY, z1, mainUv.u0, mainUv.v1,
					0.0F, 0.0F, 1.0F
			);
			// -Z Front face
			addQuad(
					trX, trY, z0, mainUv.u1, mainUv.v0,
					tlX, tlY, z0, mainUv.u0, mainUv.v0,
					blX, blY, z0, mainUv.u0, mainUv.v1,
					brX, brY, z0, mainUv.u1, mainUv.v1,
					0.0F, 0.0F, -1.0F
			);
			// Top face
			addQuad(
					trX, trY, z1, topEdgeUv.u1, topEdgeUv.v1,
					tlX, tlY, z1, topEdgeUv.u0, topEdgeUv.v1,
					tlX, tlY, z0, topEdgeUv.u0, topEdgeUv.v0,
					trX, trY, z0, topEdgeUv.u1, topEdgeUv.v0,
					upNx, upNy, 0.0F
			);
			// Bottom face
			addQuad(
					brX, brY, z0, topEdgeUv.u1, topEdgeUv.v0,
					blX, blY, z0, topEdgeUv.u0, topEdgeUv.v0,
					blX, blY, z1, topEdgeUv.u0, topEdgeUv.v1,
					brX, brY, z1, topEdgeUv.u1, topEdgeUv.v1,
					-upNx, -upNy, 0.0F
			);
			// Left face
			addQuad(
					tlX, tlY, z0, mainUv.u0, mainUv.v0,
					tlX, tlY, z1, mainUv.u1, mainUv.v0,
					blX, blY, z1, mainUv.u1, mainUv.v1,
					blX, blY, z0, mainUv.u0, mainUv.v1,
					-rightNx, -rightNy, 0.0F
			);
			// Right face
			addQuad(
					trX, trY, z1, mainUv.u0, mainUv.v0,
					trX, trY, z0, mainUv.u1, mainUv.v0,
					brX, brY, z0, mainUv.u1, mainUv.v1,
					brX, brY, z1, mainUv.u0, mainUv.v1,
					rightNx, rightNy, 0.0F
			);
		}

		void addTaperedBeam(Vector3f a, Vector3f b, float rA, float rB, UvRect sideUv, UvRect topHighlightUv) {
			Vector3f dir = new Vector3f(b).sub(a);
			if (dir.lengthSquared() < 1.0e-5F) {
				return;
			}
			dir.normalize();
			// Perpendicular in XY plane pointing "upward" (-Y) for bone top highlight
			Vector3f perp = new Vector3f(dir.y, -dir.x, 0.0F);
			if (perp.lengthSquared() < 1.0e-5F) {
				perp.set(0.0F, -1.0F, 0.0F);
			} else {
				perp.normalize();
				if (perp.y > 0.0F) {
					perp.negate();
				}
			}
			Vector3f sideZ = new Vector3f(0.0F, 0.0F, 1.0F);

			// 4 corners around A and 4 corners around B
			Vector3f a0 = corner(a, perp, sideZ, rA, -rA * 0.85F);
			Vector3f a1 = corner(a, perp, sideZ, rA, rA * 0.85F);
			Vector3f a2 = corner(a, perp, sideZ, -rA, rA * 0.85F);
			Vector3f a3 = corner(a, perp, sideZ, -rA, -rA * 0.85F);

			Vector3f b0 = corner(b, perp, sideZ, rB, -rB * 0.85F);
			Vector3f b1 = corner(b, perp, sideZ, rB, rB * 0.85F);
			Vector3f b2 = corner(b, perp, sideZ, -rB, rB * 0.85F);
			Vector3f b3 = corner(b, perp, sideZ, -rB, -rB * 0.85F);

			addOrientedQuad(a1, b1, b0, a0, topHighlightUv); // Top ridge highlight
			addOrientedQuad(a2, b2, b1, a1, sideUv);         // +Z Back face
			addOrientedQuad(a3, b3, b2, a2, sideUv);         // Bottom ridge
			addOrientedQuad(a0, b0, b3, a3, sideUv);         // -Z Front face
			addOrientedQuad(a0, a3, a2, a1, sideUv);         // Start cap
			addOrientedQuad(b1, b2, b3, b0, sideUv);         // End cap
		}

		private static Vector3f corner(Vector3f c, Vector3f u, Vector3f v, float su, float sv) {
			return new Vector3f(
					c.x + u.x * su + v.x * sv,
					c.y + u.y * su + v.y * sv,
					c.z + u.z * su + v.z * sv
			);
		}

		void addScallopedMembraneFan(
				Vector3f hub,
				Vector3f pStart,
				Vector3f pEnd,
				float archDepth,
				int slices,
				UvRect innerUv,
				UvRect edgeUv
		) {
			// Direction pulling the midpoint of (pStart..pEnd) inward toward hub for a classic concave bat-wing scallop!
			Vector3f mid = new Vector3f(pStart).add(pEnd).mul(0.5F);
			Vector3f pullDir = new Vector3f(hub).sub(mid);
			if (pullDir.lengthSquared() > 1.0e-5F) {
				pullDir.normalize();
			}

			Vector3f prev = pStart;
			for (int i = 1; i <= slices; i++) {
				float t = i / (float) slices;
				float parabola = 4.0F * t * (1.0F - t); // 0 at ends, 1.0 at center of arch
				Vector3f cur = new Vector3f(
						pStart.x + (pEnd.x - pStart.x) * t + pullDir.x * archDepth * parabola,
						pStart.y + (pEnd.y - pStart.y) * t + pullDir.y * archDepth * parabola,
						pStart.z + (pEnd.z - pStart.z) * t + pullDir.z * (archDepth * 0.15F) * parabola
				);
				UvRect uv = (i % 2 == 0) ? innerUv : edgeUv;
				addDoubleSidedTriangle(hub, prev, cur, uv);
				prev = cur;
			}
		}

		void addDoubleSidedTriangle(Vector3f p0, Vector3f p1, Vector3f p2, UvRect uv) {
			Vector3f e1 = new Vector3f(p1).sub(p0);
			Vector3f e2 = new Vector3f(p2).sub(p0);
			Vector3f n = e1.cross(e2);
			if (n.lengthSquared() < 1.0e-6F) {
				return;
			}
			n.normalize();

			// Front side (CCW along +n, degenerate quad p0 -> p1 -> p2 -> p2)
			addQuad(
					p0.x, p0.y, p0.z, uv.u0, uv.v0,
					p1.x, p1.y, p1.z, uv.u1, uv.v0,
					p2.x, p2.y, p2.z, uv.u1, uv.v1,
					p2.x, p2.y, p2.z, uv.u0, uv.v1,
					n.x, n.y, n.z
			);
			// Back side (CCW along -n, reversed p0 -> p2 -> p1 -> p1)
			addQuad(
					p0.x, p0.y, p0.z, uv.u0, uv.v0,
					p2.x, p2.y, p2.z, uv.u1, uv.v1,
					p1.x, p1.y, p1.z, uv.u1, uv.v0,
					p1.x, p1.y, p1.z, uv.u0, uv.v1,
					-n.x, -n.y, -n.z
			);
		}

		void addOrientedQuad(Vector3f p0, Vector3f p1, Vector3f p2, Vector3f p3, UvRect uv) {
			Vector3f e1 = new Vector3f(p1).sub(p0);
			Vector3f e2 = new Vector3f(p3).sub(p0);
			Vector3f n = e1.cross(e2);
			if (n.lengthSquared() < 1.0e-6F) {
				n.set(0.0F, 0.0F, 1.0F);
			} else {
				n.normalize();
			}
			addQuad(
					p0.x, p0.y, p0.z, uv.u0, uv.v0,
					p1.x, p1.y, p1.z, uv.u1, uv.v0,
					p2.x, p2.y, p2.z, uv.u1, uv.v1,
					p3.x, p3.y, p3.z, uv.u0, uv.v1,
					n.x, n.y, n.z
			);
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
