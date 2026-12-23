package dev.suleyman.cgrknshdskins.wardrobe;

import dev.suleyman.cgrknshdskins.companion.CommonCompanionMeshEngine;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.companion.CompanionStyle;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Real-time 3D Interactive Minecraft Wardrobe Chamber ("3B Dolap & Giyinme Odası") Renderer & 3D Raycast Picker.
 *
 * <p>Renders a warm lantern-lit 3D room containing:
 * <ul>
 *   <li>A central Dark-Oak & Gold turntable with the player's live 3D character (HD Skin, Cape, 3D Wings, Floating Mini Companion),</li>
 *   <li>An interactive 3D Double-Door Wooden Wardrobe Cabinet whose doors swing open when hovered/selected,</li>
 *   <li>A 3D Royal Cape Hanger Stand,</li>
 *   <li>A 3D Sculpted Wing Wall Trophy Mount,</li>
 *   <li>A 3D Enchanted Quartz Pedestal with a floating 3D Mini-Figurine Companion,</li>
 *   <li>4 live 3D Armor-Stand Mannequins displaying the player's 4 saved {@link WardrobePreset} outfits in 3D!</li>
 * </ul>
 * Every pixel records its {@link RoomStation} ID in a hit-buffer for pixel-accurate 3D mouse hover & click selection.</p>
 */
public final class WardrobeRoomEngine {

	public enum RoomStation {
		NONE(0, "", 0.0F, 1.05F, -0.45F, 0.0F, 13.0F, 4.35F),
		PLAYER_STAGE(1, "gui.cgrknshdskins.wardrobe.station.player", 0.0F, 1.02F, -0.35F, 0.0F, 12.5F, 4.15F),
		WARDROBE_CABINET(2, "gui.cgrknshdskins.wardrobe.station.wardrobe", -1.25F, 1.08F, -0.45F, -18.0F, 11.0F, 3.55F),
		CAPE_STAND(3, "gui.cgrknshdskins.wardrobe.station.capes", -0.85F, 1.12F, -1.25F, -10.0F, 11.5F, 3.65F),
		WING_MOUNT(4, "gui.cgrknshdskins.wardrobe.station.wings", 0.85F, 1.15F, -1.25F, 10.0F, 11.5F, 3.65F),
		COMPANION_PEDESTAL(5, "gui.cgrknshdskins.wardrobe.station.companions", 1.25F, 1.05F, -0.45F, 18.0F, 11.5F, 3.50F),
		MANNEQUIN_1(6, "gui.cgrknshdskins.wardrobe.station.mannequin1", -0.45F, 1.06F, -1.55F, -6.0F, 11.0F, 3.45F),
		MANNEQUIN_2(7, "gui.cgrknshdskins.wardrobe.station.mannequin2", 0.45F, 1.06F, -1.55F, 6.0F, 11.0F, 3.45F),
		MANNEQUIN_3(8, "gui.cgrknshdskins.wardrobe.station.mannequin3", -1.35F, 1.00F, 0.25F, -22.0F, 12.0F, 3.55F),
		MANNEQUIN_4(9, "gui.cgrknshdskins.wardrobe.station.mannequin4", 1.35F, 1.00F, 0.25F, 22.0F, 12.0F, 3.55F);

		private final short hitId;
		private final String translationKey;
		private final float focusX, focusY, focusZ;
		private final float idealYawDeg, idealPitchDeg, idealDist;

		RoomStation(int hitId, String translationKey, float focusX, float focusY, float focusZ, float idealYawDeg, float idealPitchDeg, float idealDist) {
			this.hitId = (short) hitId;
			this.translationKey = translationKey;
			this.focusX = focusX;
			this.focusY = focusY;
			this.focusZ = focusZ;
			this.idealYawDeg = idealYawDeg;
			this.idealPitchDeg = idealPitchDeg;
			this.idealDist = idealDist;
		}

		public short hitId() {
			return this.hitId;
		}

		public String translationKey() {
			return this.translationKey;
		}

		public float focusX() {
			return this.focusX;
		}

		public float focusY() {
			return this.focusY;
		}

		public float focusZ() {
			return this.focusZ;
		}

		public float idealYawDeg() {
			return this.idealYawDeg;
		}

		public float idealPitchDeg() {
			return this.idealPitchDeg;
		}

		public float idealDist() {
			return this.idealDist;
		}

		public boolean isMannequin() {
			return this == MANNEQUIN_1 || this == MANNEQUIN_2 || this == MANNEQUIN_3 || this == MANNEQUIN_4;
		}

		public int mannequinIndex() {
			return switch (this) {
				case MANNEQUIN_1 -> 0;
				case MANNEQUIN_2 -> 1;
				case MANNEQUIN_3 -> 2;
				case MANNEQUIN_4 -> 3;
				default -> -1;
			};
		}

		public static RoomStation fromMannequinIndex(int index) {
			return switch (index) {
				case 0 -> MANNEQUIN_1;
				case 1 -> MANNEQUIN_2;
				case 2 -> MANNEQUIN_3;
				case 3 -> MANNEQUIN_4;
				default -> MANNEQUIN_1;
			};
		}

		public static RoomStation fromHitId(short id) {
			for (RoomStation s : values()) {
				if (s.hitId == id) {
					return s;
				}
			}
			return NONE;
		}
	}

	/**
	 * Direct {@code int[]} ARGB texture wrapper avoiding {@code BufferedImage.getRGB} overhead inside the pixel loop.
	 */
	public static final class FastTex {
		public final int width;
		public final int height;
		public final int[] pixels;

		public FastTex(int width, int height, int[] pixels) {
			this.width = width;
			this.height = height;
			this.pixels = pixels;
		}

		public static FastTex fromBufferedImage(BufferedImage img) {
			if (img == null) {
				return null;
			}
			int w = img.getWidth();
			int h = img.getHeight();
			int[] px = new int[w * h];
			img.getRGB(0, 0, w, h, px, 0, w);
			return new FastTex(w, h, px);
		}
	}

	public record CharacterVisualData(
			boolean occupied,
			FastTex skinTex,
			boolean slimModel,
			FastTex capeTex,
			WingRenderSettings wingSettings,
			WingStyle wingStyle,
			FastTex wingTex,
			String wingCacheKey,
			String wingPresetRelPath,
			CompanionRenderSettings companionSettings,
			FastTex customCompanionSkinTex
	) {
	}

	public record RoomRenderInput(
			CharacterVisualData activePlayer,
			CharacterVisualData[] mannequins,
			float playerTurntableYawDeg,
			float cameraFocusX,
			float cameraFocusY,
			float cameraFocusZ,
			float cameraYawDeg,
			float cameraPitchDeg,
			float cameraDist,
			float wardrobeDoorOpenAmount,
			RoomStation hoveredStation,
			RoomStation selectedStation,
			double timeSeconds
	) {
	}

	private record RoomTri(
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float nx, float ny, float nz,
			int tintArgb,
			FastTex tex,
			short hitId,
			boolean translucent,
			boolean emissive
	) {
	}

	// Procedural Authentic 16x16 Minecraft Block Textures
	private static final FastTex TEX_DARK_OAK = buildWoodTex(0x3D2814, 0x4E341B, 0x2C1C0D);
	private static final FastTex TEX_SPRUCE = buildWoodTex(0x6E4F2E, 0x825E38, 0x543B21);
	private static final FastTex TEX_GOLD = buildGoldTex();
	private static final FastTex TEX_FLOOR = buildCheckeredFloorTex();
	private static final FastTex TEX_CARPET = buildCarpetTex();
	private static final FastTex TEX_STONE_WAINSCOT = buildStoneBrickTex();
	private static final FastTex TEX_UPPER_WALL = buildPlasterWallTex();
	private static final FastTex TEX_QUARTZ = buildQuartzTex();
	private static final FastTex TEX_LANTERN = buildLanternTex();
	private static final FastTex TEX_HANGING_CLOTHES = buildHangingClothesTex();
	private static final FastTex TEX_ROYAL_DEFAULT_CAPE = buildDefaultCapeTex();
	private static final FastTex TEX_MANNEQUIN_WOOD = buildWoodTex(0x9C7B4E, 0xB38F5D, 0x7A5E39);
	private static volatile FastTex cachedCreaturesFastTex;
	private static volatile FastTex cachedDefaultWingFastTex;

	// Reusable Framebuffer & Hit-Buffer Instance
	private final int width;
	private final int height;
	private final int[] colorBuffer;
	private final float[] depthBuffer;
	private final short[] hitIdBuffer;
	private final List<RoomTri> triList = new ArrayList<>(2048);
	private final List<RoomTri> transList = new ArrayList<>(512);

	public WardrobeRoomEngine(int width, int height) {
		this.width = width;
		this.height = height;
		this.colorBuffer = new int[width * height];
		this.depthBuffer = new float[width * height];
		this.hitIdBuffer = new short[width * height];
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public int[] colorBuffer() {
		return this.colorBuffer;
	}

	public RoomStation pickStationAt(int pixelX, int pixelY) {
		if (pixelX < 0 || pixelX >= this.width || pixelY < 0 || pixelY >= this.height) {
			return RoomStation.NONE;
		}
		return RoomStation.fromHitId(this.hitIdBuffer[pixelY * this.width + pixelX]);
	}

	private static FastTex getCreaturesFastTex() {
		FastTex c = cachedCreaturesFastTex;
		if (c != null) {
			return c;
		}
		BufferedImage img = CommonCompanionMeshEngine.loadCreaturesAtlasImage();
		if (img != null) {
			c = FastTex.fromBufferedImage(img);
			cachedCreaturesFastTex = c;
		}
		return c;
	}

	private static FastTex getDefaultWingFastTex() {
		FastTex w = cachedDefaultWingFastTex;
		if (w != null) {
			return w;
		}
		BufferedImage img = dev.suleyman.cgrknshdskins.studio.PhotoStudioExporter.loadWingPresetImage("textures/wings/valkyrie.png");
		if (img != null) {
			w = FastTex.fromBufferedImage(img);
			cachedDefaultWingFastTex = w;
		}
		return w;
	}

	/**
	 * Renders the full 3D Wardrobe Room frame into {@link #colorBuffer()} and updates {@link #hitIdBuffer()}.
	 */
	public void renderFrame(RoomRenderInput in) {
		Arrays.fill(this.colorBuffer, 0xFF141118);
		Arrays.fill(this.depthBuffer, Float.POSITIVE_INFINITY);
		Arrays.fill(this.hitIdBuffer, (short) 0);
		this.triList.clear();
		this.transList.clear();

		// 1) Static Cozy 3D Room Architecture (Floor, Carpet, Walls, Beams, Ceiling Lanterns)
		emitRoomArchitecture();

		// 2) Central Turntable Stage + Active Live 3D Player
		emitCentralTurntableAndPlayer(in);

		// 3) Left Wall: Grand 3D Double-Door Wooden Wardrobe Cabinet ("DOLAP" - HD Skins)
		emitWoodenWardrobeCabinet(in.wardrobeDoorOpenAmount(), stationHighlightTint(RoomStation.WARDROBE_CABINET, in));

		// 4) Back-Left: 3D Royal Cape Hanger Stand ("PELERİN ASKISI")
		FastTex activeCape = (in.activePlayer() != null && in.activePlayer().capeTex() != null)
				? in.activePlayer().capeTex()
				: TEX_ROYAL_DEFAULT_CAPE;
		emitCapeHangerStand(activeCape, in.timeSeconds(), stationHighlightTint(RoomStation.CAPE_STAND, in));

		// 5) Back-Right: 3D Sculpted Wing Wall Trophy Mount ("3B KANAT VİTRİNİ")
		emitWingTrophyMount(in.activePlayer(), in.timeSeconds(), stationHighlightTint(RoomStation.WING_MOUNT, in));

		// 6) Right Wall: 3D Enchanted Floating Companion Pedestal ("MİNİ YOLDAŞ KÜRSÜSÜ")
		emitCompanionPedestal(in.activePlayer(), in.timeSeconds(), stationHighlightTint(RoomStation.COMPANION_PEDESTAL, in));

		// 7) 4 Interactive 3D Outfit Mannequin Stands ("MANKEN 1..4")
		float[][] mCoords = {
				{-0.56F, -2.28F, 14.0F},
				{0.56F, -2.28F, -14.0F},
				{-2.22F, 0.72F, 58.0F},
				{2.22F, 0.72F, -58.0F}
		};
		for (int i = 0; i < 4; i++) {
			RoomStation st = RoomStation.fromMannequinIndex(i);
			CharacterVisualData mData = (in.mannequins() != null && i < in.mannequins().length) ? in.mannequins()[i] : null;
			emitOutfitMannequinStand(
					st,
					mData,
					mCoords[i][0],
					mCoords[i][1],
					mCoords[i][2],
					in.timeSeconds(),
					stationHighlightTint(st, in)
			);
		}

		// Camera & Perspective Projection
		float yawRad = (float) Math.toRadians(in.cameraYawDeg());
		float pitchRad = (float) Math.toRadians(in.cameraPitchDeg());
		float dist = Math.clamp(in.cameraDist(), 2.2F, 5.5F);
		float camX = in.cameraFocusX() + (float) (Math.sin(yawRad) * Math.cos(pitchRad)) * dist;
		float camY = Math.clamp(in.cameraFocusY() + (float) Math.sin(pitchRad) * dist, 0.45F, 3.05F);
		float camZ = Math.clamp(in.cameraFocusZ() + (float) (Math.cos(yawRad) * Math.cos(pitchRad)) * dist, -1.5F, 3.65F);

		Matrix4f viewProj = new Matrix4f()
				.perspective((float) Math.toRadians(42.0F), this.width / (float) this.height, 0.15F, 18.0F)
				.lookAt(camX, camY, camZ, in.cameraFocusX(), in.cameraFocusY(), in.cameraFocusZ(), 0.0F, 1.0F, 0.0F);

		Vector3f keyLight = new Vector3f(0.28F, 0.72F, 0.62F).normalize();

		for (int i = 0, n = this.triList.size(); i < n; i++) {
			RoomTri tri = this.triList.get(i);
			if (tri.translucent) {
				this.transList.add(tri);
			} else {
				rasterizeTri(tri, viewProj, keyLight, false);
			}
		}

		if (!this.transList.isEmpty()) {
			this.transList.sort((a, b) -> {
				float da = distSq(a, camX, camY, camZ);
				float db = distSq(b, camX, camY, camZ);
				return Float.compare(db, da);
			});
			for (int i = 0, n = this.transList.size(); i < n; i++) {
				rasterizeTri(this.transList.get(i), viewProj, keyLight, true);
			}
		}
	}

	private static int stationHighlightTint(RoomStation station, RoomRenderInput in) {
		if (station == in.hoveredStation()) {
			return 0xFFFFF0B8; // Warm golden hover highlight
		}
		if (station == in.selectedStation()) {
			return 0xFFE6F4FF; // Crisp active highlight
		}
		return 0xFFDCD6CE; // Cozy ambient room tone
	}

	private static float distSq(RoomTri t, float cx, float cy, float cz) {
		float mx = (t.x0 + t.x1 + t.x2) * (1.0F / 3.0F) - cx;
		float my = (t.y0 + t.y1 + t.y2) * (1.0F / 3.0F) - cy;
		float mz = (t.z0 + t.z1 + t.z2) * (1.0F / 3.0F) - cz;
		return mx * mx + my * my + mz * mz;
	}

	// =========================================================================
	// 3D Room Architecture & Interactive Furniture Builders
	// =========================================================================

	private void emitRoomArchitecture() {
		// Tiled Checkered Floor (-3.4..+3.4, z = -3.0..+3.2)
		int tilesX = 6, tilesZ = 6;
		float xStart = -3.3F, zStart = -2.9F;
		float tileW = 6.6F / tilesX, tileD = 6.1F / tilesZ;
		for (int gz = 0; gz < tilesZ; gz++) {
			for (int gx = 0; gx < tilesX; gx++) {
				float x0 = xStart + gx * tileW;
				float z0 = zStart + gz * tileD;
				float distCenter = (float) Math.sqrt((x0 + tileW * 0.5F) * (x0 + tileW * 0.5F) + (z0 + tileD * 0.5F) * (z0 + tileD * 0.5F));
				int shade = shadeRgb(0xFFFFFFFF, Math.clamp(1.06F - distCenter * 0.13F, 0.52F, 1.0F));
				emitWorldQuad(TEX_FLOOR, (short) 0, shade, false, false, 0, 1, 0,
						x0, 0.0F, z0 + tileD, 0, 1,
						x0 + tileW, 0.0F, z0 + tileD, 1, 1,
						x0 + tileW, 0.0F, z0, 1, 0,
						x0, 0.0F, z0, 0, 0);
			}
		}

		// Royal Red & Gold Carpet Runner leading to the central stage
		emitWorldBox(new Matrix4f(), TEX_CARPET, (short) 0, 0xFFFFFFFF, -0.78F, 0.005F, -1.35F, 1.56F, 0.02F, 3.65F);

		// Back Wall (z = -2.90): Stone Wainscoting (y = 0..0.95) + Warm Timber Plaster (y = 0.95..3.30)
		for (int i = 0; i < 6; i++) {
			float wx = -3.3F + i * 1.1F;
			int shade = shadeRgb(0xFFFFFFFF, 0.96F - Math.abs(i - 2.5F) * 0.08F);
			emitWorldQuad(TEX_STONE_WAINSCOT, (short) 0, shade, false, false, 0, 0, 1,
					wx, 0.95F, -2.90F, 0, 0,
					wx, 0.0F, -2.90F, 0, 1,
					wx + 1.1F, 0.0F, -2.90F, 1, 1,
					wx + 1.1F, 0.95F, -2.90F, 1, 0);
			emitWorldQuad(TEX_UPPER_WALL, (short) 0, shade, false, false, 0, 0, 1,
					wx, 3.25F, -2.90F, 0, 0,
					wx, 0.95F, -2.90F, 0, 1,
					wx + 1.1F, 0.95F, -2.90F, 1, 1,
					wx + 1.1F, 3.25F, -2.90F, 1, 0);
		}

		// Left Wall (x = -3.30) & Right Wall (x = +3.30)
		for (int i = 0; i < 5; i++) {
			float wz = -2.9F + i * 1.2F;
			int shade = shadeRgb(0xFFFFFFFF, 0.88F - Math.abs(i - 1.5F) * 0.07F);
			// Left wall (+X normal)
			emitWorldQuad(TEX_STONE_WAINSCOT, (short) 0, shade, false, false, 1, 0, 0,
					-3.30F, 0.95F, wz + 1.2F, 0, 0,
					-3.30F, 0.0F, wz + 1.2F, 0, 1,
					-3.30F, 0.0F, wz, 1, 1,
					-3.30F, 0.95F, wz, 1, 0);
			emitWorldQuad(TEX_UPPER_WALL, (short) 0, shade, false, false, 1, 0, 0,
					-3.30F, 3.25F, wz + 1.2F, 0, 0,
					-3.30F, 0.95F, wz + 1.2F, 0, 1,
					-3.30F, 0.95F, wz, 1, 1,
					-3.30F, 3.25F, wz, 1, 0);
			// Right wall (-X normal)
			emitWorldQuad(TEX_STONE_WAINSCOT, (short) 0, shade, false, false, -1, 0, 0,
					3.30F, 0.95F, wz, 0, 0,
					3.30F, 0.0F, wz, 0, 1,
					3.30F, 0.0F, wz + 1.2F, 1, 1,
					3.30F, 0.95F, wz + 1.2F, 1, 0);
			emitWorldQuad(TEX_UPPER_WALL, (short) 0, shade, false, false, -1, 0, 0,
					3.30F, 3.25F, wz, 0, 0,
					3.30F, 0.95F, wz, 0, 1,
					3.30F, 0.95F, wz + 1.2F, 1, 1,
					3.30F, 3.25F, wz + 1.2F, 1, 0);
		}

		// Ceiling Dark-Oak Rafters & 2 Glowing Hanging Gold Lanterns
		Matrix4f id = new Matrix4f();
		emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFB8ACA0, -3.3F, 3.15F, -2.9F, 6.6F, 0.25F, 6.0F);
		float[] pilarXs = {-3.22F, -1.12F, 1.12F, 3.04F};
		for (float px : pilarXs) {
			emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFD8CFC4, px, 0.0F, -2.89F, 0.18F, 3.15F, 0.16F);
		}
		// Wainscot horizontal oak molding ledge
		emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFE0D6CA, -3.28F, 0.92F, -2.88F, 6.56F, 0.08F, 0.10F);
		emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFD4C8BC, -3.28F, 0.92F, -2.88F, 0.10F, 0.08F, 5.80F);
		emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFD4C8BC, 3.18F, 0.92F, -2.88F, 0.10F, 0.08F, 5.80F);

		// 2 Warm Hanging Gold Lanterns
		for (int side = -1; side <= 1; side += 2) {
			float lx = side * 1.45F;
			float lz = -1.15F;
			emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFF909098, lx - 0.025F, 2.78F, lz - 0.025F, 0.05F, 0.38F, 0.05F);
			emitWorldBox(id, TEX_GOLD, (short) 0, 0xFFFFFFFF, lx - 0.12F, 2.72F, lz - 0.12F, 0.24F, 0.06F, 0.24F);
			emitEmissiveBox(id, TEX_LANTERN, (short) 0, 0xFFFFFFFF, lx - 0.10F, 2.50F, lz - 0.10F, 0.20F, 0.22F, 0.20F);
			emitWorldBox(id, TEX_DARK_OAK, (short) 0, 0xFFFFFFFF, lx - 0.12F, 2.45F, lz - 0.12F, 0.24F, 0.05F, 0.24F);
		}
	}

	private void emitCentralTurntableAndPlayer(RoomRenderInput in) {
		short hit = RoomStation.PLAYER_STAGE.hitId();
		int stageTint = stationHighlightTint(RoomStation.PLAYER_STAGE, in);
		Matrix4f stageMat = new Matrix4f();

		// Two-tier Dark Oak & Gold Turntable Pedestal
		emitWorldBox(stageMat, TEX_DARK_OAK, hit, stageTint, -0.78F, 0.0F, -0.78F, 1.56F, 0.10F, 1.56F);
		emitWorldBox(stageMat, TEX_GOLD, hit, stageTint, -0.64F, 0.10F, -0.64F, 1.28F, 0.035F, 1.28F);
		emitWorldBox(stageMat, TEX_SPRUCE, hit, stageTint, -0.58F, 0.135F, -0.58F, 1.16F, 0.045F, 1.16F);

		if (in.activePlayer() != null && in.activePlayer().skinTex() != null) {
			emitCharacterModel(
					in.activePlayer(),
					hit,
					0.0F,
					0.18F,
					0.0F,
					in.playerTurntableYawDeg(),
					1.0F,
					in.timeSeconds(),
					true
			);
		}
	}

	/**
	 * Left Wall: Real 3D Double-Door Wooden Wardrobe Cabinet ("DOLAP" - HD Skins).
	 * Features upper crown molding, bottom drawer, lit interior with golden clothes rod & hanging tunics,
	 * and two hinged paneled wooden doors with golden handles that swing open in 3D!
	 */
	private void emitWoodenWardrobeCabinet(float openAmount, int tint) {
		short hit = RoomStation.WARDROBE_CABINET.hitId();
		Matrix4f cab = new Matrix4f()
				.translate(-2.38F, 0.0F, -0.82F)
				.rotateY((float) Math.toRadians(54.0F));

		// Outer Cabinet Shell (width 1.44, height 2.24, depth 0.64)
		// Bottom plinth + drawer with golden pulls
		emitWorldBox(cab, TEX_DARK_OAK, hit, tint, -0.74F, 0.0F, -0.34F, 1.48F, 0.34F, 0.68F);
		emitWorldBox(cab, TEX_SPRUCE, hit, tint, -0.64F, 0.07F, 0.345F, 1.28F, 0.20F, 0.03F);
		emitWorldBox(cab, TEX_GOLD, hit, 0xFFFFFFFF, -0.32F, 0.15F, 0.375F, 0.12F, 0.04F, 0.03F);
		emitWorldBox(cab, TEX_GOLD, hit, 0xFFFFFFFF, 0.20F, 0.15F, 0.375F, 0.12F, 0.04F, 0.03F);

		// Left, Right, Back walls & Top Crown Molding
		emitWorldBox(cab, TEX_DARK_OAK, hit, tint, -0.72F, 0.34F, -0.32F, 0.10F, 1.76F, 0.62F); // Left side
		emitWorldBox(cab, TEX_DARK_OAK, hit, tint, 0.62F, 0.34F, -0.32F, 0.10F, 1.76F, 0.62F);  // Right side
		emitWorldBox(cab, TEX_SPRUCE, hit, tint, -0.62F, 0.34F, -0.32F, 1.24F, 1.76F, 0.08F);   // Interior back panel
		emitWorldBox(cab, TEX_SPRUCE, hit, tint, -0.62F, 1.56F, -0.24F, 1.24F, 0.06F, 0.50F);   // Upper hat shelf
		emitWorldBox(cab, TEX_DARK_OAK, hit, tint, -0.78F, 2.10F, -0.38F, 1.56F, 0.14F, 0.76F); // Crown molding
		emitWorldBox(cab, TEX_GOLD, hit, 0xFFFFFFFF, -0.75F, 2.07F, -0.35F, 1.50F, 0.03F, 0.70F); // Gold trim line

		// Golden Hanging Rod + Folded/Hanging Tunics inside the Wardrobe!
		emitWorldBox(cab, TEX_GOLD, hit, 0xFFFFFFFF, -0.60F, 1.44F, -0.02F, 1.20F, 0.045F, 0.045F);
		for (int h = 0; h < 4; h++) {
			float hx = -0.44F + h * 0.29F;
			int clothTint = switch (h) {
				case 0 -> 0xFF38B8FF;
				case 1 -> 0xFFEE3B4B;
				case 2 -> 0xFF36D994;
				default -> 0xFFFFC845;
			};
			emitWorldBox(cab, TEX_GOLD, hit, 0xFFFFFFFF, hx - 0.015F, 1.35F, -0.015F, 0.03F, 0.10F, 0.03F);
			emitWorldBox(cab, TEX_HANGING_CLOTHES, hit, clothTint, hx - 0.06F, 0.62F, -0.15F, 0.12F, 0.74F, 0.30F);
		}

		// Animated Hinged Left & Right Wooden Doors (open 22° at rest so clothes peek out, 102° when active!)
		float doorDeg = 22.0F + Math.clamp(openAmount, 0.0F, 1.0F) * 82.0F;
		float doorRad = (float) Math.toRadians(doorDeg);

		// Left Door (hinged at x = -0.62, z = +0.30, swings outward -doorRad around Y)
		Matrix4f leftDoor = new Matrix4f(cab).translate(-0.62F, 0.34F, 0.30F).rotateY(-doorRad);
		emitWorldBox(leftDoor, TEX_DARK_OAK, hit, tint, 0.0F, 0.0F, -0.03F, 0.61F, 1.75F, 0.06F);
		emitWorldBox(leftDoor, TEX_SPRUCE, hit, tint, 0.07F, 0.12F, -0.04F, 0.47F, 0.70F, 0.08F);
		emitWorldBox(leftDoor, TEX_SPRUCE, hit, tint, 0.07F, 0.94F, -0.04F, 0.47F, 0.68F, 0.08F);
		emitWorldBox(leftDoor, TEX_GOLD, hit, 0xFFFFFFFF, 0.51F, 0.82F, 0.03F, 0.04F, 0.16F, 0.04F);

		// Right Door (hinged at x = +0.62, z = +0.30, swings outward +doorRad around Y)
		Matrix4f rightDoor = new Matrix4f(cab).translate(0.62F, 0.34F, 0.30F).rotateY(doorRad);
		emitWorldBox(rightDoor, TEX_DARK_OAK, hit, tint, -0.61F, 0.0F, -0.03F, 0.61F, 1.75F, 0.06F);
		emitWorldBox(rightDoor, TEX_SPRUCE, hit, tint, -0.54F, 0.12F, -0.04F, 0.47F, 0.70F, 0.08F);
		emitWorldBox(rightDoor, TEX_SPRUCE, hit, tint, -0.54F, 0.94F, -0.04F, 0.47F, 0.68F, 0.08F);
		emitWorldBox(rightDoor, TEX_GOLD, hit, 0xFFFFFFFF, -0.55F, 0.82F, 0.03F, 0.04F, 0.16F, 0.04F);
	}

	/**
	 * Back-Left: 3D Royal Cape Hanger Stand displaying the active 2:1 HD Cape gently waving.
	 */
	private void emitCapeHangerStand(FastTex capeTex, double t, int tint) {
		short hit = RoomStation.CAPE_STAND.hitId();
		Matrix4f stand = new Matrix4f()
				.translate(-1.58F, 0.0F, -2.08F)
				.rotateY((float) Math.toRadians(26.0F));

		emitWorldBox(stand, TEX_DARK_OAK, hit, tint, -0.36F, 0.0F, -0.26F, 0.72F, 0.08F, 0.52F);
		emitWorldBox(stand, TEX_DARK_OAK, hit, tint, -0.05F, 0.08F, -0.08F, 0.10F, 1.78F, 0.10F);
		emitWorldBox(stand, TEX_GOLD, hit, 0xFFFFFFFF, -0.46F, 1.78F, -0.04F, 0.92F, 0.07F, 0.07F);
		emitWorldBox(stand, TEX_GOLD, hit, 0xFFFFFFFF, -0.50F, 1.76F, -0.06F, 0.07F, 0.11F, 0.11F);
		emitWorldBox(stand, TEX_GOLD, hit, 0xFFFFFFFF, 0.43F, 1.76F, -0.06F, 0.07F, 0.11F, 0.11F);

		// Hanging 3D Cape Cloth (front motif UV 1/64..11/64, 1/32..17/32 facing forward +Z!)
		float sway = (float) Math.sin(t * 1.8D) * 0.06F;
		Matrix4f cloth = new Matrix4f(stand)
				.translate(0.0F, 1.78F, 0.03F)
				.rotateX(0.05F + sway)
				.scale(1.12F / 16.0F)
				.rotateX((float) Math.PI)
				.rotateY((float) Math.PI);
		emitMinecraftSkinOrCapeBox(cloth, capeTex, hit, 0xFFFFFFFF, false, 64.0F, 32.0F, 0, 0, -5.0F, 0.0F, -0.5F, 10, 16, 1, 0.0F);
	}

	/**
	 * Back-Right: 3D Sculpted Wing Wall Trophy Mount displaying live 3D Wings!
	 */
	private void emitWingTrophyMount(CharacterVisualData player, double t, int tint) {
		short hit = RoomStation.WING_MOUNT.hitId();
		Matrix4f mount = new Matrix4f()
				.translate(1.58F, 0.0F, -2.08F)
				.rotateY((float) Math.toRadians(-26.0F));

		// Floor pedestal + Trophy Shield Plaque
		emitWorldBox(mount, TEX_DARK_OAK, hit, tint, -0.36F, 0.0F, -0.26F, 0.72F, 0.08F, 0.52F);
		emitWorldBox(mount, TEX_DARK_OAK, hit, tint, -0.06F, 0.08F, -0.10F, 0.12F, 1.32F, 0.12F);
		emitWorldBox(mount, TEX_STONE_WAINSCOT, hit, tint, -0.44F, 1.12F, -0.06F, 0.88F, 0.72F, 0.10F);
		emitWorldBox(mount, TEX_GOLD, hit, 0xFFFFFFFF, -0.48F, 1.08F, -0.08F, 0.96F, 0.05F, 0.12F);
		emitWorldBox(mount, TEX_GOLD, hit, 0xFFFFFFFF, -0.48F, 1.83F, -0.08F, 0.96F, 0.05F, 0.12F);

		// Render live 3D Wings on the plaque (or showcase golden valkyrie wings if none equipped!)
		WingRenderSettings ws = (player != null && player.wingSettings() != null && !player.wingSettings().isEmpty())
				? player.wingSettings()
				: new WingRenderSettings("preset:valkyrie", 0x38B8FF, false, 0.85F, 1.0F);
		WingStyle style = (player != null && player.wingSettings() != null && !player.wingSettings().isEmpty())
				? player.wingStyle()
				: WingStyle.SCULPTED_VOXEL;
		FastTex wTex = (player != null && player.wingTex() != null) ? player.wingTex() : getDefaultWingFastTex();
		String wKey = (player != null && player.wingTex() != null) ? player.wingCacheKey() : "preset:valkyrie";
		String wRel = (player != null && player.wingTex() != null) ? player.wingPresetRelPath() : "textures/wings/valkyrie.png";

		if (wTex != null) {
			// Transform body-block space (+Z back, +Y down) so wings spread forward (+Z) from plaque!
			Matrix4f wingMat = new Matrix4f(mount)
					.translate(0.0F, 1.66F, -0.06F)
					.scale(0.72F)
					.rotateX((float) Math.PI);
			Matrix3f normMat = new Matrix3f();
			wingMat.normal(normMat);
			boolean trans = (style == WingStyle.SCULPTED_DRAGON || style == WingStyle.SCULPTED_CRYSTAL);

			CommonWingMeshEngine.emitWingQuadsInBodySpace(
					style, wKey, wRel, ws, false, false, 0.0F, 0.0F, 3.5F, true, t,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) ->
							emitTransformedQuad(wingMat, normMat, wTex, hit, argb, trans, false, nx, ny, nz,
									x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3)
			);
		}
	}

	/**
	 * Right Wall: 3D Enchanted Quartz & Gold Companion Pedestal with floating 3D Mini Figurine!
	 */
	private void emitCompanionPedestal(CharacterVisualData player, double t, int tint) {
		short hit = RoomStation.COMPANION_PEDESTAL.hitId();
		Matrix4f ped = new Matrix4f()
				.translate(2.35F, 0.0F, -0.80F)
				.rotateY((float) Math.toRadians(-54.0F));

		emitWorldBox(ped, TEX_QUARTZ, hit, tint, -0.40F, 0.0F, -0.40F, 0.80F, 0.12F, 0.80F);
		emitWorldBox(ped, TEX_QUARTZ, hit, tint, -0.26F, 0.12F, -0.26F, 0.52F, 0.72F, 0.52F);
		emitWorldBox(ped, TEX_GOLD, hit, 0xFFFFFFFF, -0.36F, 0.84F, -0.36F, 0.72F, 0.08F, 0.72F);
		emitEmissiveBox(ped, TEX_LANTERN, hit, 0xFF78E8FF, -0.24F, 0.92F, -0.24F, 0.48F, 0.03F, 0.48F);

		// Hover a live 3D Mini Figurine above the pedestal (active companion, or Mini-Me preview if none equipped!)
		CompanionRenderSettings cs = (player != null && player.companionSettings() != null && !player.companionSettings().isEmpty())
				? player.companionSettings()
				: new CompanionRenderSettings("preset:mini_me", 0x38B8FF, false, 1.0F, dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide.RIGHT);

		// Offset so the companion's right-shoulder offset (-0.58, -0.46, -0.10) centers right above the pedestal!
		CompanionRenderSettings centeredSettings = new CompanionRenderSettings(
				cs.companionId(), cs.colorRgb(), cs.chroma(), 1.25F, dev.suleyman.cgrknshdskins.companion.CompanionAnchorSide.RIGHT
		);
		Matrix4f compMat = new Matrix4f(ped)
				.translate(0.0F, 0.76F, 0.0F)
				.rotateX((float) Math.PI)
				.rotateY((float) Math.PI)
				.translate(0.58F * 1.0F, 0.0F, 0.10F);
		emitCompanionForCharacter(compMat, hit, centeredSettings, player, t);
	}

	/**
	 * 3D Armor-Stand Mannequin displaying one of the 4 saved {@link WardrobePreset} outfits!
	 */
	private void emitOutfitMannequinStand(
			RoomStation station,
			CharacterVisualData outfit,
			float x,
			float z,
			float yawDeg,
			double t,
			int tint
	) {
		short hit = station.hitId();
		Matrix4f stand = new Matrix4f()
				.translate(x, 0.0F, z)
				.rotateY((float) Math.toRadians(yawDeg));

		// Smooth Stone & Gold Mannequin Base Plate
		emitWorldBox(stand, TEX_STONE_WAINSCOT, hit, tint, -0.42F, 0.0F, -0.42F, 0.84F, 0.08F, 0.84F);
		boolean occupied = outfit != null && outfit.occupied() && outfit.skinTex() != null;
		emitWorldBox(stand, occupied ? TEX_GOLD : TEX_DARK_OAK, hit, 0xFFFFFFFF, -0.34F, 0.08F, -0.34F, 0.68F, 0.03F, 0.68F);

		if (occupied) {
			emitCharacterModel(outfit, hit, x, 0.11F, z, yawDeg, 0.84F, t, false);
		} else {
			// Carved Wooden Minecraft Armor-Stand Mannequin Silhouette awaiting an outfit!
			emitWorldBox(stand, TEX_MANNEQUIN_WOOD, hit, tint, -0.04F, 0.11F, -0.04F, 0.08F, 0.75F, 0.08F); // Center post
			emitWorldBox(stand, TEX_MANNEQUIN_WOOD, hit, tint, -0.30F, 1.18F, -0.05F, 0.60F, 0.08F, 0.10F); // Shoulder crossbar
			emitWorldBox(stand, TEX_MANNEQUIN_WOOD, hit, tint, -0.18F, 0.78F, -0.04F, 0.36F, 0.40F, 0.08F); // Wooden chest form
			emitWorldBox(stand, TEX_MANNEQUIN_WOOD, hit, tint, -0.12F, 1.30F, -0.12F, 0.24F, 0.26F, 0.24F); // Carved wooden head
		}
	}

	private void emitCharacterModel(
			CharacterVisualData data,
			short hitId,
			float posX,
			float floorY,
			float posZ,
			float yawDeg,
			float scale,
			double t,
			boolean animatedHero
	) {
		FastTex skin = data.skinTex();
		if (skin == null) {
			return;
		}
		float breath = animatedHero ? (float) Math.sin(t * 2.1D) * 0.035F : 0.0F;
		Matrix4f root = new Matrix4f()
				.translate(posX, floorY + (24.0F / 16.0F) * scale, posZ)
				.rotateY((float) Math.toRadians(yawDeg))
				.scale((1.0F / 16.0F) * scale)
				.rotateX((float) Math.PI)
				.rotateY((float) Math.PI);

		// Head & 3D Hat
		Matrix4f headMat = new Matrix4f(root).rotateY(breath * 1.4F).rotateX(-0.04F + breath * 0.5F);
		emitMinecraftSkinOrCapeBox(headMat, skin, hitId, 0xFFFFFFFF, false, 64, 64, 0, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F);
		emitMinecraftSkinOrCapeBox(headMat, skin, hitId, 0xFFFFFFFF, true, 64, 64, 32, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.5F);

		// Torso & 3D Jacket
		emitMinecraftSkinOrCapeBox(root, skin, hitId, 0xFFFFFFFF, false, 64, 64, 16, 16, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F);
		emitMinecraftSkinOrCapeBox(root, skin, hitId, 0xFFFFFFFF, true, 64, 64, 16, 32, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F);

		// Arms & 3D Sleeves
		int armW = data.slimModel() ? 3 : 4;
		float rBoxX = data.slimModel() ? -2.0F : -3.0F;
		Matrix4f rArm = new Matrix4f(root).translate(-5.0F, 2.0F, 0.0F).rotateZ(-0.06F - breath).rotateX(-0.05F);
		emitMinecraftSkinOrCapeBox(rArm, skin, hitId, 0xFFFFFFFF, false, 64, 64, 40, 16, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.0F);
		emitMinecraftSkinOrCapeBox(rArm, skin, hitId, 0xFFFFFFFF, true, 64, 64, 40, 32, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.25F);

		Matrix4f lArm = new Matrix4f(root).translate(5.0F, 2.0F, 0.0F).rotateZ(0.06F + breath).rotateX(0.05F);
		emitMinecraftSkinOrCapeBox(lArm, skin, hitId, 0xFFFFFFFF, false, 64, 64, 32, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.0F);
		emitMinecraftSkinOrCapeBox(lArm, skin, hitId, 0xFFFFFFFF, true, 64, 64, 48, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.25F);

		// Legs & 3D Pants
		Matrix4f rLeg = new Matrix4f(root).translate(-1.9F, 12.0F, 0.0F).rotateZ(-0.02F);
		emitMinecraftSkinOrCapeBox(rLeg, skin, hitId, 0xFFFFFFFF, false, 64, 64, 0, 16, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
		emitMinecraftSkinOrCapeBox(rLeg, skin, hitId, 0xFFFFFFFF, true, 64, 64, 0, 32, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);

		Matrix4f lLeg = new Matrix4f(root).translate(1.9F, 12.0F, 0.0F).rotateZ(0.02F);
		emitMinecraftSkinOrCapeBox(lLeg, skin, hitId, 0xFFFFFFFF, false, 64, 64, 16, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F);
		emitMinecraftSkinOrCapeBox(lLeg, skin, hitId, 0xFFFFFFFF, true, 64, 64, 0, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F);

		// Cape
		if (data.capeTex() != null) {
			float capeWave = animatedHero ? (0.14F + (float) Math.sin(t * 2.0D) * 0.04F) : 0.12F;
			Matrix4f capeMat = new Matrix4f(root)
					.translate(0.0F, 0.2F, 2.25F)
					.rotateX(capeWave)
					.rotateY((float) Math.PI);
			emitMinecraftSkinOrCapeBox(capeMat, data.capeTex(), hitId, 0xFFFFFFFF, false, 64, 32, 0, 0, -5.0F, 0.0F, -0.5F, 10, 16, 1, 0.0F);
		}

		// 3D Cosmetic Wings
		Matrix4f bodyBlockMat = new Matrix4f(root).scale(16.0F);
		if (data.wingSettings() != null && !data.wingSettings().isEmpty() && data.wingTex() != null) {
			Matrix3f wingNorm = new Matrix3f();
			bodyBlockMat.normal(wingNorm);
			WingStyle ws = data.wingStyle() != null ? data.wingStyle() : WingStyle.PIXEL_FEATHER;
			boolean trans = (ws == WingStyle.SCULPTED_DRAGON || ws == WingStyle.SCULPTED_CRYSTAL);
			CommonWingMeshEngine.emitWingQuadsInBodySpace(
					ws, data.wingCacheKey(), data.wingPresetRelPath(), data.wingSettings(),
					false, false, 0.0F, 0.0F, 0.0F, false, t,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) ->
							emitTransformedQuad(bodyBlockMat, wingNorm, data.wingTex(), hitId, argb, trans, false, nx, ny, nz,
									x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3)
			);
		}

		// Floating Animated 3D Mini Companion
		if (data.companionSettings() != null && !data.companionSettings().isEmpty()) {
			emitCompanionForCharacter(bodyBlockMat, hitId, data.companionSettings(), data, t);
		}
	}

	private void emitCompanionForCharacter(
			Matrix4f bodyBlockMat,
			short hitId,
			CompanionRenderSettings cs,
			CharacterVisualData ownerData,
			double t
	) {
		Matrix3f compNorm = new Matrix3f();
		bodyBlockMat.normal(compNorm);

		CompanionStyle style = CommonCompanionMeshEngine.resolveStyle(cs.companionId());
		if (style == CompanionStyle.MINI_PLAYER) {
			FastTex dollSkin = (cs.usesCustomSkinTexture() && ownerData != null && ownerData.customCompanionSkinTex() != null)
					? ownerData.customCompanionSkinTex()
					: (ownerData != null && ownerData.skinTex() != null ? ownerData.skinTex() : TEX_MANNEQUIN_WOOD);
			boolean dollSlim = cs.usesPlayerOwnSkin() && ownerData != null && ownerData.slimModel();
			CommonCompanionMeshEngine.emitMiniPlayerSkinQuadsInBodySpace(
					cs, dollSlim, false, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, t,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) ->
							emitTransformedQuad(bodyBlockMat, compNorm, dollSkin, hitId, argb, true, false, nx, ny, nz,
									x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3)
			);
		}

		FastTex creaturesTex = getCreaturesFastTex();
		if (creaturesTex != null) {
			CommonCompanionMeshEngine.emitCreatureOrAccentQuadsInBodySpace(
					cs, false, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, t,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) ->
							emitTransformedQuad(bodyBlockMat, compNorm, creaturesTex, hitId, argb, true, false, nx, ny, nz,
									x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3)
			);
		}
	}

	// =========================================================================
	// Geometry Primitives & High-Speed Direct-Array Rasterizer
	// =========================================================================

	private void emitWorldBox(Matrix4f mat, FastTex tex, short hitId, int tint, float x, float y, float z, float w, float h, float d) {
		emitWorldBoxInternal(mat, tex, hitId, tint, false, x, y, z, w, h, d);
	}

	private void emitEmissiveBox(Matrix4f mat, FastTex tex, short hitId, int tint, float x, float y, float z, float w, float h, float d) {
		emitWorldBoxInternal(mat, tex, hitId, tint, true, x, y, z, w, h, d);
	}

	private void emitWorldBoxInternal(Matrix4f mat, FastTex tex, short hitId, int tint, boolean emissive, float x, float y, float z, float w, float h, float d) {
		float x0 = x, y0 = y, z0 = z;
		float x1 = x + w, y1 = y + h, z1 = z + d;
		Matrix3f normMat = new Matrix3f();
		mat.normal(normMat);

		// +Y UP World-Space CCW Box Faces!
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, 0, 1, 0, x0, y1, z1, 0, 1, x1, y1, z1, 1, 1, x1, y1, z0, 1, 0, x0, y1, z0, 0, 0);  // Top (+Y)
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, 0, -1, 0, x0, y0, z0, 0, 0, x1, y0, z0, 1, 0, x1, y0, z1, 1, 1, x0, y0, z1, 0, 1); // Bottom (-Y)
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, 0, 0, 1, x0, y1, z1, 0, 0, x0, y0, z1, 0, 1, x1, y0, z1, 1, 1, x1, y1, z1, 1, 0);  // Front (+Z)
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, 0, 0, -1, x1, y1, z0, 0, 0, x1, y0, z0, 0, 1, x0, y0, z0, 1, 1, x0, y1, z0, 1, 0); // Back (-Z)
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, -1, 0, 0, x0, y1, z0, 0, 0, x0, y0, z0, 0, 1, x0, y0, z1, 1, 1, x0, y1, z1, 1, 0); // Left (-X)
		emitTransformedQuad(mat, normMat, tex, hitId, tint, false, emissive, 1, 0, 0, x1, y1, z1, 0, 0, x1, y0, z1, 0, 1, x1, y0, z0, 1, 1, x1, y1, z0, 1, 0);  // Right (+X)
	}

	private void emitMinecraftSkinOrCapeBox(
			Matrix4f mat,
			FastTex tex,
			short hitId,
			int tint,
			boolean translucentOuter,
			float uvBaseW,
			float uvBaseH,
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

		float u0 = texU / uvBaseW;
		float u1 = (texU + d) / uvBaseW;
		float u2 = (texU + d + w) / uvBaseW;
		float u3 = (texU + d + w + w) / uvBaseW;
		float u4 = (texU + d + w + d) / uvBaseW;
		float u5 = (texU + d + w + d + w) / uvBaseW;

		float v0 = texV / uvBaseH;
		float v1 = (texV + d) / uvBaseH;
		float v2 = (texV + d + h) / uvBaseH;

		Matrix3f normMat = new Matrix3f();
		mat.normal(normMat);

		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, 0, -1, 0, x1, y0, z1, u2, v1, x0, y0, z1, u1, v1, x0, y0, z0, u1, v0, x1, y0, z0, u2, v0);
		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, 0, 1, 0, x1, y1, z0, u3, v0, x0, y1, z0, u2, v0, x0, y1, z1, u2, v1, x1, y1, z1, u3, v1);
		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, -1, 0, 0, x0, y0, z0, u0, v1, x0, y0, z1, u1, v1, x0, y1, z1, u1, v2, x0, y1, z0, u0, v2);
		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, 0, 0, -1, x1, y0, z0, u2, v1, x0, y0, z0, u1, v1, x0, y1, z0, u1, v2, x1, y1, z0, u2, v2);
		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, 1, 0, 0, x1, y0, z1, u4, v1, x1, y0, z0, u2, v1, x1, y1, z0, u2, v2, x1, y1, z1, u4, v2);
		emitInsetQuad(mat, normMat, tex, hitId, tint, translucentOuter, 0, 0, 1, x0, y0, z1, u4, v1, x1, y0, z1, u5, v1, x1, y1, z1, u5, v2, x0, y1, z1, u4, v2);
	}

	private void emitInsetQuad(
			Matrix4f mat, Matrix3f normMat, FastTex tex, short hitId, int tint, boolean trans,
			float nx, float ny, float nz,
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3
	) {
		float cu = (u0 + u1 + u2 + u3) * 0.25F;
		float cv = (v0 + v1 + v2 + v3) * 0.25F;
		float s = 0.997F;
		emitTransformedQuad(mat, normMat, tex, hitId, tint, trans, false, nx, ny, nz,
				x0, y0, z0, cu + (u0 - cu) * s, cv + (v0 - cv) * s,
				x1, y1, z1, cu + (u1 - cu) * s, cv + (v1 - cv) * s,
				x2, y2, z2, cu + (u2 - cu) * s, cv + (v2 - cv) * s,
				x3, y3, z3, cu + (u3 - cu) * s, cv + (v3 - cv) * s);
	}

	private void emitTransformedQuad(
			Matrix4f mat, Matrix3f normMat, FastTex tex, short hitId, int tint, boolean trans, boolean emissive,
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
		emitWorldQuad(tex, hitId, tint, trans, emissive, wn.x, wn.y, wn.z,
				p0.x, p0.y, p0.z, u0, v0,
				p1.x, p1.y, p1.z, u1, v1,
				p2.x, p2.y, p2.z, u2, v2,
				p3.x, p3.y, p3.z, u3, v3);
	}

	private void emitWorldQuad(
			FastTex tex, short hitId, int tint, boolean trans, boolean emissive,
			float nx, float ny, float nz,
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3
	) {
		this.triList.add(new RoomTri(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, nx, ny, nz, tint, tex, hitId, trans, emissive));
		if (Math.abs(x2 - x3) > 1.0e-5F || Math.abs(y2 - y3) > 1.0e-5F || Math.abs(z2 - z3) > 1.0e-5F) {
			this.triList.add(new RoomTri(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, tint, tex, hitId, trans, emissive));
		}
	}

	private void rasterizeTri(RoomTri tri, Matrix4f viewProj, Vector3f keyLight, boolean alphaBlend) {
		if (tri.tex == null) {
			return;
		}
		Vector4f c0 = new Vector4f(tri.x0, tri.y0, tri.z0, 1.0F).mul(viewProj);
		Vector4f c1 = new Vector4f(tri.x1, tri.y1, tri.z1, 1.0F).mul(viewProj);
		Vector4f c2 = new Vector4f(tri.x2, tri.y2, tri.z2, 1.0F).mul(viewProj);

		// Simple near-plane guard (room stays cleanly beyond 0.15m near plane)
		if (c0.w <= 0.08F || c1.w <= 0.08F || c2.w <= 0.08F) {
			return;
		}

		float invW0 = 1.0F / c0.w, invW1 = 1.0F / c1.w, invW2 = 1.0F / c2.w;
		float sx0 = (c0.x * invW0 * 0.5F + 0.5F) * this.width;
		float sy0 = (0.5F - c0.y * invW0 * 0.5F) * this.height;
		float sz0 = c0.z * invW0;

		float sx1 = (c1.x * invW1 * 0.5F + 0.5F) * this.width;
		float sy1 = (0.5F - c1.y * invW1 * 0.5F) * this.height;
		float sz1 = c1.z * invW1;

		float sx2 = (c2.x * invW2 * 0.5F + 0.5F) * this.width;
		float sy2 = (0.5F - c2.y * invW2 * 0.5F) * this.height;
		float sz2 = c2.z * invW2;

		float area = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0);
		if (Math.abs(area) < 1.0e-4F) {
			return;
		}
		if (!alphaBlend && area > 0.0F) {
			// Screen-space Y is downward, so front-facing CCW in 3D maps to negative signed screen area
			return;
		}

		int minX = Math.max(0, (int) Math.floor(Math.min(sx0, Math.min(sx1, sx2))));
		int maxX = Math.min(this.width - 1, (int) Math.ceil(Math.max(sx0, Math.max(sx1, sx2))));
		int minY = Math.max(0, (int) Math.floor(Math.min(sy0, Math.min(sy1, sy2))));
		int maxY = Math.min(this.height - 1, (int) Math.ceil(Math.max(sy0, Math.max(sy1, sy2))));
		if (minX > maxX || minY > maxY) {
			return;
		}

		float light;
		if (tri.emissive) {
			light = 1.0F;
		} else {
			float ndotl = tri.nx * keyLight.x + tri.ny * keyLight.y + tri.nz * keyLight.z;
			if (alphaBlend) {
				ndotl = Math.abs(ndotl);
			}
			light = Math.clamp(0.56F + Math.max(0.0F, ndotl) * 0.44F + (tri.ny > 0.5F ? 0.06F : 0.0F), 0.38F, 1.05F);
		}

		int tr = Math.min(255, (int) (((tri.tintArgb >>> 16) & 0xFF) * light));
		int tg = Math.min(255, (int) (((tri.tintArgb >>> 8) & 0xFF) * light));
		int tb = Math.min(255, (int) ((tri.tintArgb & 0xFF) * light));
		int ta = (tri.tintArgb >>> 24) & 0xFF;

		float invArea = 1.0F / area;
		float u0w = tri.u0 * invW0, u1w = tri.u1 * invW1, u2w = tri.u2 * invW2;
		float v0w = tri.v0 * invW0, v1w = tri.v1 * invW1, v2w = tri.v2 * invW2;

		int texW = tri.tex.width;
		int texH = tri.tex.height;
		int[] texPx = tri.tex.pixels;
		short hit = tri.hitId;

		for (int py = minY; py <= maxY; py++) {
			float fy = py + 0.5F;
			int row = py * this.width;
			for (int px = minX; px <= maxX; px++) {
				float fx = px + 0.5F;
				float w0 = ((sx1 - fx) * (sy2 - fy) - (sy1 - fy) * (sx2 - fx)) * invArea;
				float w1 = ((sx2 - fx) * (sy0 - fy) - (sy2 - fy) * (sx0 - fx)) * invArea;
				float w2 = 1.0F - w0 - w1;
				if (w0 < -1.0e-4F || w1 < -1.0e-4F || w2 < -1.0e-4F) {
					continue;
				}
				float z = w0 * sz0 + w1 * sz1 + w2 * sz2;
				int idx = row + px;
				if (z > this.depthBuffer[idx]) {
					continue;
				}

				float interpInvW = w0 * invW0 + w1 * invW1 + w2 * invW2;
				if (interpInvW <= 1.0e-7F) {
					continue;
				}
				float u = (w0 * u0w + w1 * u1w + w2 * u2w) / interpInvW;
				float v = (w0 * v0w + w1 * v1w + w2 * v2w) / interpInvW;

				int tx = Math.clamp((int) (u * texW), 0, texW - 1);
				int ty = Math.clamp((int) (v * texH), 0, texH - 1);
				int texel = texPx[ty * texW + tx];
				int sa = (((texel >>> 24) & 0xFF) * ta) / 255;
				if (sa < 14) {
					continue;
				}

				int sr = (((texel >>> 16) & 0xFF) * tr) / 255;
				int sg = (((texel >>> 8) & 0xFF) * tg) / 255;
				int sb = ((texel & 0xFF) * tb) / 255;

				if (!alphaBlend || sa >= 250) {
					this.depthBuffer[idx] = z;
					this.colorBuffer[idx] = (0xFF << 24) | (sr << 16) | (sg << 8) | sb;
					if (hit != 0) {
						this.hitIdBuffer[idx] = hit;
					}
				} else {
					int dst = this.colorBuffer[idx];
					int invA = 255 - sa;
					int or = (sr * sa + ((dst >>> 16) & 0xFF) * invA) / 255;
					int og = (sg * sa + ((dst >>> 8) & 0xFF) * invA) / 255;
					int ob = (sb * sa + (dst & 0xFF) * invA) / 255;
					this.colorBuffer[idx] = (0xFF << 24) | (or << 16) | (og << 8) | ob;
					if (hit != 0 && this.hitIdBuffer[idx] == 0) {
						this.hitIdBuffer[idx] = hit;
					}
				}
			}
		}
	}

	// =========================================================================
	// Procedural 16x16 Authentic Minecraft Block Textures
	// =========================================================================

	private static int shadeRgb(int rgb, float factor) {
		int r = Math.clamp((int) (((rgb >>> 16) & 0xFF) * factor), 0, 255);
		int g = Math.clamp((int) (((rgb >>> 8) & 0xFF) * factor), 0, 255);
		int b = Math.clamp((int) ((rgb & 0xFF) * factor), 0, 255);
		return (0xFF << 24) | (r << 16) | (g << 8) | b;
	}

	private static FastTex buildWoodTex(int base, int light, int seam) {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean plankSeam = (y % 4 == 0) || (x == ((y / 4) * 7) % 16);
				boolean grain = ((x * 3 + y * 5) % 7 == 0);
				px[y * 16 + x] = 0xFF000000 | (plankSeam ? seam : (grain ? light : base));
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildGoldTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean hi = (x <= 1 || y <= 1);
				boolean lo = (x >= 14 || y >= 14);
				boolean sheen = ((x + y) % 6 == 0);
				int c = hi ? 0xFFF396 : (lo ? 0xBA8418 : (sheen ? 0xFFE25C : 0xE6B632));
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildCheckeredFloorTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean q = ((x / 8) + (y / 8)) % 2 == 0;
				boolean border = (x % 8 == 0 || y % 8 == 0);
				int c = border ? 0x1A1C22 : (q ? 0x2B2E38 : 0x383C48);
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildCarpetTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean goldTrim = (x == 1 || x == 14);
				boolean darkEdge = (x == 0 || x == 15);
				int c = goldTrim ? 0xE2B23B : (darkEdge ? 0x5E141C : (((x + y) & 1) == 0 ? 0x9A1F2B : 0x881A24));
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildStoneBrickTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				int brickX = (x + ((y / 8) * 8)) % 16;
				boolean mortar = (y % 8 == 0) || (brickX == 0);
				int c = mortar ? 0x1F2028 : (((x * 5 + y * 3) % 5 == 0) ? 0x3E414F : 0x333642);
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildPlasterWallTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean frame = (x == 0 || x == 15 || y == 0 || y == 15);
				int c = frame ? 0x3B2816 : (((x * 7 + y * 11) % 9 == 0) ? 0x5E4B3C : 0x534234);
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildQuartzTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean flute = (x % 4 == 0);
				boolean trim = (y == 0 || y == 15);
				int c = trim ? 0xC6BEB0 : (flute ? 0xD4CCC0 : 0xEAE3D8);
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildLanternTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean bar = (x <= 1 || x >= 14 || y <= 1 || y >= 14);
				int c = bar ? 0x4A3A28 : ((x >= 5 && x <= 10 && y >= 4 && y <= 11) ? 0xFFF8D6 : 0xFFC44D);
				px[y * 16 + x] = 0xFF000000 | c;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildHangingClothesTex() {
		int[] px = new int[16 * 16];
		for (int y = 0; y < 16; y++) {
			for (int x = 0; x < 16; x++) {
				boolean fold = (x % 4 == 0);
				boolean belt = (y == 9);
				int v = belt ? 0x98 : (fold ? 0xCE : 0xF4);
				px[y * 16 + x] = (0xFF << 24) | (v << 16) | (v << 8) | v;
			}
		}
		return new FastTex(16, 16, px);
	}

	private static FastTex buildDefaultCapeTex() {
		int[] px = new int[64 * 32];
		Arrays.fill(px, 0xFF7A1824);
		// Front cape region x=1..10, y=1..16 with golden border & central 4-pointed star!
		for (int y = 1; y <= 16; y++) {
			for (int x = 1; x <= 10; x++) {
				boolean border = (x == 1 || x == 10 || y == 1 || y == 16);
				boolean star = (x >= 5 && x <= 6 && y >= 6 && y <= 11) || (y >= 8 && y <= 9 && x >= 3 && x <= 8);
				px[y * 64 + x] = border ? 0xFFE6B632 : (star ? 0xFF5CE1FF : 0xFF981E2C);
			}
		}
		return new FastTex(64, 32, px);
	}
}
