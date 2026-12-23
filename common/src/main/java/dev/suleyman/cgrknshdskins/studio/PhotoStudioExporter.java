package dev.suleyman.cgrknshdskins.studio;

import dev.suleyman.cgrknshdskins.CosmeticsCore;
import dev.suleyman.cgrknshdskins.companion.CommonCompanionMeshEngine;
import dev.suleyman.cgrknshdskins.companion.CompanionRenderSettings;
import dev.suleyman.cgrknshdskins.companion.CompanionStyle;
import dev.suleyman.cgrknshdskins.config.ConfigManager;
import dev.suleyman.cgrknshdskins.wing.CommonWingMeshEngine;
import dev.suleyman.cgrknshdskins.wing.WingRenderSettings;
import dev.suleyman.cgrknshdskins.wing.WingStyle;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Pure Java 21 3D Supersampled Character & Cosmetics Photo Studio Renderer.
 * Produces crisp 2x2-SSAA transparent or studio-lit PNG posters (up to 2048x2560)
 * of the player's HD skin (up to 2048x2048), 3D outer layers, waving HD cape, and 3D cosmetic wings
 * identically across Minecraft 1.21 through 26.4.1 without GPU backend readback issues.
 */
public final class PhotoStudioExporter {
	private static final DateTimeFormatter TS_FMT = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");

	public enum StudioPose {
		HEROIC("gui.cgrknshdskins.studio.pose.heroic"),
		VICTORY_WAVE("gui.cgrknshdskins.studio.pose.wave"),
		ACTION_WALK("gui.cgrknshdskins.studio.pose.walk"),
		SKY_GLIDE("gui.cgrknshdskins.studio.pose.glide"),
		BACK_SHOWCASE("gui.cgrknshdskins.studio.pose.back");

		private final String translationKey;

		StudioPose(String translationKey) {
			this.translationKey = translationKey;
		}

		public String translationKey() {
			return this.translationKey;
		}

		public StudioPose next() {
			StudioPose[] vals = values();
			return vals[(ordinal() + 1) % vals.length];
		}
	}

	public enum StudioBackdrop {
		TRANSPARENT("gui.cgrknshdskins.studio.bg.transparent"),
		MIDNIGHT_GLOW("gui.cgrknshdskins.studio.bg.midnight"),
		SUNSET_GOLD("gui.cgrknshdskins.studio.bg.sunset"),
		COLLECTOR_CARD("gui.cgrknshdskins.studio.bg.card");

		private final String translationKey;

		StudioBackdrop(String translationKey) {
			this.translationKey = translationKey;
		}

		public String translationKey() {
			return this.translationKey;
		}

		public StudioBackdrop next() {
			StudioBackdrop[] vals = values();
			return vals[(ordinal() + 1) % vals.length];
		}
	}

	public enum StudioResolution {
		HD_1024("1024x1280 (HD)", 1024, 1280),
		QHD_1600("1600x2000 (2K)", 1600, 2000),
		UHD_2048("2048x2560 (4K)", 2048, 2560);

		private final String label;
		private final int width;
		private final int height;

		StudioResolution(String label, int width, int height) {
			this.label = label;
			this.width = width;
			this.height = height;
		}

		public String label() {
			return this.label;
		}

		public int width() {
			return this.width;
		}

		public int height() {
			return this.height;
		}

		public StudioResolution next() {
			StudioResolution[] vals = values();
			return vals[(ordinal() + 1) % vals.length];
		}
	}

	public record StudioSceneInput(
			String playerName,
			BufferedImage skinImage,
			boolean slimModel,
			BufferedImage capeImage,
			WingRenderSettings wingSettings,
			WingStyle wingStyle,
			BufferedImage wingTextureImage,
			String wingSpriteCacheKey,
			String wingPresetClasspathRelPath,
			CompanionRenderSettings companionSettings,
			BufferedImage customCompanionSkinImage,
			StudioPose pose,
			StudioBackdrop backdrop,
			float cameraYawDeg,
			float cameraPitchDeg
	) {
		public StudioSceneInput(
				String playerName,
				BufferedImage skinImage,
				boolean slimModel,
				BufferedImage capeImage,
				WingRenderSettings wingSettings,
				WingStyle wingStyle,
				BufferedImage wingTextureImage,
				String wingSpriteCacheKey,
				String wingPresetClasspathRelPath,
				StudioPose pose,
				StudioBackdrop backdrop,
				float cameraYawDeg,
				float cameraPitchDeg
		) {
			this(
					playerName, skinImage, slimModel, capeImage,
					wingSettings, wingStyle, wingTextureImage, wingSpriteCacheKey, wingPresetClasspathRelPath,
					ConfigManager.getInstance().getConfig().buildLocalCompanionSettings(),
					loadLocalCustomCompanionImageIfAny(ConfigManager.getInstance().getConfig().getSelectedCompanionId()),
					pose, backdrop, cameraYawDeg, cameraPitchDeg
			);
		}
	}

	private static BufferedImage loadLocalCustomCompanionImageIfAny(String companionId) {
		if (companionId == null || !companionId.startsWith("custom:")) {
			return null;
		}
		String fn = companionId.substring("custom:".length()).trim();
		Path p = ConfigManager.getInstance().getCompanionsCustomDirectory().resolve(fn);
		if (Files.isRegularFile(p)) {
			try {
				return ImageIO.read(p.toFile());
			} catch (Exception ignored) {
			}
		}
		return null;
	}

	private record StudioTriangle(
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float nx, float ny, float nz,
			int tintArgb,
			BufferedImage texture,
			boolean translucentPass
	) {
	}

	private PhotoStudioExporter() {
	}

	public static Path getStudioExportsDir() {
		Path dir = ConfigManager.getInstance().getModConfigDir().resolve("studio");
		try {
			Files.createDirectories(dir);
		} catch (IOException ignored) {
		}
		return dir;
	}

	public static BufferedImage loadWingPresetImage(String assetRelPath) {
		if (assetRelPath == null || assetRelPath.isBlank()) {
			return null;
		}
		String full = "/assets/" + CosmeticsCore.MOD_ID + "/" + assetRelPath;
		try (InputStream in = PhotoStudioExporter.class.getResourceAsStream(full)) {
			return in != null ? ImageIO.read(in) : null;
		} catch (IOException e) {
			return null;
		}
	}

	public static BufferedImage createFallbackSkin() {
		BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		// Clean classic Steve-toned placeholder if offline skin isn't provided
		fillRect(img, 0, 0, 32, 16, 0xFFD2A382);
		fillRect(img, 8, 8, 8, 8, 0xFFE0B18E);
		fillRect(img, 8, 8, 8, 2, 0xFF3C281A);
		img.setRGB(10, 12, 0xFF3B4CC0);
		img.setRGB(13, 12, 0xFF3B4CC0);
		fillRect(img, 16, 16, 24, 16, 0xFF2890A8);
		fillRect(img, 40, 16, 16, 16, 0xFFD2A382);
		fillRect(img, 32, 48, 16, 16, 0xFFD2A382);
		fillRect(img, 0, 16, 16, 16, 0xFF383E82);
		fillRect(img, 16, 48, 16, 16, 0xFF383E82);
		return img;
	}

	private static void fillRect(BufferedImage img, int x, int y, int w, int h, int argb) {
		for (int py = y; py < y + h && py < img.getHeight(); py++) {
			for (int px = x; px < x + w && px < img.getWidth(); px++) {
				img.setRGB(px, py, argb);
			}
		}
	}

	public static byte[] renderPreviewPngBytes(StudioSceneInput input, int width, int height) throws IOException {
		BufferedImage rendered = renderStudioPoster(input, width, height, false);
		ByteArrayOutputStream out = new ByteArrayOutputStream(width * height);
		ImageIO.write(rendered, "PNG", out);
		return out.toByteArray();
	}

	public static Path exportHighResPoster(StudioSceneInput input, StudioResolution resolution) throws IOException {
		BufferedImage poster = renderStudioPoster(input, resolution.width(), resolution.height(), true);
		Path dir = getStudioExportsDir();
		String safeUser = (input.playerName() == null || input.playerName().isBlank() ? "player" : input.playerName())
				.replaceAll("[^a-zA-Z0-9_-]", "");
		String fileName = "poster_" + safeUser + "_" + input.pose().name().toLowerCase() + "_" + LocalDateTime.now().format(TS_FMT) + ".png";
		Path outFile = dir.resolve(fileName);
		ImageIO.write(poster, "PNG", outFile.toFile());
		return outFile;
	}

	public static BufferedImage renderStudioPoster(StudioSceneInput input, int outWidth, int outHeight, boolean supersample2x) {
		int ss = supersample2x ? 2 : 1;
		int w = outWidth * ss;
		int h = outHeight * ss;

		int[] colorBuf = new int[w * h];
		float[] depthBuf = new float[w * h];
		Arrays.fill(depthBuf, Float.POSITIVE_INFINITY);

		int accentRgb = (input.wingSettings() != null && !input.wingSettings().isEmpty())
				? (input.wingSettings().resolveArgbColor() & 0xFFFFFF)
				: 0x38B8FF;
		paintBackdrop(colorBuf, w, h, input.backdrop(), accentRgb, !supersample2x);

		// Build 3D Character + Outer Layers + Cape + 3D Wings triangles in world space (1 unit = 1 block, feet at y = 0, head top at y = +2.0)
		List<StudioTriangle> triangles = new ArrayList<>(2048);
		buildCharacterSceneTriangles(input, triangles);

		// Camera setup
		float yawRad = (float) Math.toRadians(input.cameraYawDeg());
		float pitchRad = (float) Math.toRadians(input.cameraPitchDeg());
		boolean hasWings = input.wingSettings() != null && !input.wingSettings().isEmpty();
		float camDist = hasWings ? 3.55F : 3.05F;
		float targetY = 1.00F;

		float camX = (float) (Math.sin(yawRad) * Math.cos(pitchRad) * camDist);
		float camY = targetY + (float) (Math.sin(pitchRad) * camDist);
		float camZ = (float) (Math.cos(yawRad) * Math.cos(pitchRad) * camDist);

		Matrix4f viewProj = new Matrix4f()
				.perspective((float) Math.toRadians(38.0), w / (float) h, 0.25F, 20.0F)
				.lookAt(camX, camY, camZ, 0.0F, targetY, 0.0F, 0.0F, 1.0F, 0.0F);

		// Soft contact shadow ellipse on the studio floor (y = 0)
		if (input.pose() != StudioPose.SKY_GLIDE) {
			paintFloorShadow(colorBuf, w, h, viewProj);
		}

		// Two-pass rasterization: Pass 0 = opaque & cutout (alpha >= 230), Pass 1 = back-to-front sorted translucent
		List<StudioTriangle> translucent = new ArrayList<>();
		Vector3f keyLight = new Vector3f(0.45F, 0.72F, 0.52F).normalize();
		Vector3f rimLight = new Vector3f(-0.55F, 0.35F, -0.75F).normalize();

		for (StudioTriangle tri : triangles) {
			if (tri.translucentPass) {
				translucent.add(tri);
			} else {
				rasterizeTriangle(tri, viewProj, colorBuf, depthBuf, w, h, keyLight, rimLight, false);
			}
		}

		if (!translucent.isEmpty()) {
			translucent.sort((a, b) -> {
				float da = distSqToCam(a, camX, camY, camZ);
				float db = distSqToCam(b, camX, camY, camZ);
				return Float.compare(db, da); // back-to-front
			});
			for (StudioTriangle tri : translucent) {
				rasterizeTriangle(tri, viewProj, colorBuf, depthBuf, w, h, keyLight, rimLight, true);
			}
		}

		if (!supersample2x) {
			BufferedImage out = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_ARGB);
			int[] dst = ((DataBufferInt) out.getRaster().getDataBuffer()).getData();
			System.arraycopy(colorBuf, 0, dst, 0, dst.length);
			return out;
		}

		// Premultiplied-alpha 2x2 SSAA downsample for ultra-smooth silhouette edges & crisp alpha channel!
		BufferedImage out = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_ARGB);
		int[] dst = ((DataBufferInt) out.getRaster().getDataBuffer()).getData();
		for (int y = 0; y < outHeight; y++) {
			int sy0 = (y * 2) * w;
			int sy1 = sy0 + w;
			int rowOff = y * outWidth;
			for (int x = 0; x < outWidth; x++) {
				int sx = x * 2;
				int c0 = colorBuf[sy0 + sx];
				int c1 = colorBuf[sy0 + sx + 1];
				int c2 = colorBuf[sy1 + sx];
				int c3 = colorBuf[sy1 + sx + 1];
				dst[rowOff + x] = averagePremultiplied4(c0, c1, c2, c3);
			}
		}
		return out;
	}

	private static int averagePremultiplied4(int c0, int c1, int c2, int c3) {
		int a0 = (c0 >>> 24) & 0xFF, a1 = (c1 >>> 24) & 0xFF, a2 = (c2 >>> 24) & 0xFF, a3 = (c3 >>> 24) & 0xFF;
		int aSum = a0 + a1 + a2 + a3;
		if (aSum == 0) {
			return 0;
		}
		int rPremul = ((c0 >>> 16) & 0xFF) * a0 + ((c1 >>> 16) & 0xFF) * a1 + ((c2 >>> 16) & 0xFF) * a2 + ((c3 >>> 16) & 0xFF) * a3;
		int gPremul = ((c0 >>> 8) & 0xFF) * a0 + ((c1 >>> 8) & 0xFF) * a1 + ((c2 >>> 8) & 0xFF) * a2 + ((c3 >>> 8) & 0xFF) * a3;
		int bPremul = (c0 & 0xFF) * a0 + (c1 & 0xFF) * a1 + (c2 & 0xFF) * a2 + (c3 & 0xFF) * a3;
		int outA = (aSum + 2) >> 2;
		int outR = Math.min(255, (rPremul + (aSum >> 1)) / aSum);
		int outG = Math.min(255, (gPremul + (aSum >> 1)) / aSum);
		int outB = Math.min(255, (bPremul + (aSum >> 1)) / aSum);
		return (outA << 24) | (outR << 16) | (outG << 8) | outB;
	}

	private static float distSqToCam(StudioTriangle t, float cx, float cy, float cz) {
		float mx = (t.x0 + t.x1 + t.x2) / 3.0F - cx;
		float my = (t.y0 + t.y1 + t.y2) / 3.0F - cy;
		float mz = (t.z0 + t.z1 + t.z2) / 3.0F - cz;
		return mx * mx + my * my + mz * mz;
	}

	private static void paintBackdrop(int[] buf, int w, int h, StudioBackdrop backdrop, int accentRgb, boolean drawPreviewCheckerboard) {
		if (backdrop == StudioBackdrop.TRANSPARENT) {
			if (!drawPreviewCheckerboard) {
				Arrays.fill(buf, 0x00000000);
				return;
			}
			// Subtle dark checkerboard in the in-GUI preview only so transparency is clearly visible
			int cell = Math.max(8, w / 22);
			for (int y = 0; y < h; y++) {
				int cy = y / cell;
				int row = y * w;
				for (int x = 0; x < w; x++) {
					boolean even = ((x / cell) + cy) % 2 == 0;
					buf[row + x] = even ? 0xFF14161C : 0xFF1D2028;
				}
			}
			return;
		}

		int ar = (accentRgb >>> 16) & 0xFF;
		int ag = (accentRgb >>> 8) & 0xFF;
		int ab = accentRgb & 0xFF;

		for (int y = 0; y < h; y++) {
			float ny = y / (float) Math.max(1, h - 1);
			int row = y * w;
			for (int x = 0; x < w; x++) {
				float nx = x / (float) Math.max(1, w - 1);
				float dx = nx - 0.5F;
				float dy = (ny - 0.46F) * 1.15F;
				float radial = Math.max(0.0F, 1.0F - (float) Math.sqrt(dx * dx + dy * dy) * 1.65F);

				int r, g, b;
				switch (backdrop) {
					case SUNSET_GOLD -> {
						r = (int) (26 + ny * 48 + radial * 115);
						g = (int) (14 + ny * 26 + radial * 62);
						b = (int) (36 + (1.0F - ny) * 42 + radial * 28);
					}
					case COLLECTOR_CARD -> {
						boolean border = x < w * 0.035F || x >= w * 0.965F || y < h * 0.028F || y >= h * 0.972F;
						boolean innerLine = !border && (x < w * 0.044F || x >= w * 0.956F || y < h * 0.036F || y >= h * 0.964F);
						if (border) {
							r = 12; g = 14; b = 20;
						} else if (innerLine) {
							r = 40 + (ar * 155) / 255;
							g = 44 + (ag * 155) / 255;
							b = 56 + (ab * 155) / 255;
						} else {
							r = (int) (14 + radial * (24 + ar * 0.32F));
							g = (int) (16 + radial * (26 + ag * 0.32F));
							b = (int) (24 + radial * (36 + ab * 0.32F));
						}
					}
					default -> { // MIDNIGHT_GLOW
						r = (int) (10 + radial * radial * (20 + ar * 0.42F));
						g = (int) (12 + radial * radial * (24 + ag * 0.42F));
						b = (int) (20 + radial * radial * (36 + ab * 0.42F));
					}
				}
				buf[row + x] = (0xFF << 24) | (Math.clamp(r, 0, 255) << 16) | (Math.clamp(g, 0, 255) << 8) | Math.clamp(b, 0, 255);
			}
		}
	}

	private static void paintFloorShadow(int[] colorBuf, int w, int h, Matrix4f viewProj) {
		Vector4f center = new Vector4f(0.0F, 0.0F, 0.0F, 1.0F).mul(viewProj);
		Vector4f edgeX = new Vector4f(0.48F, 0.0F, 0.0F, 1.0F).mul(viewProj);
		if (center.w <= 0.05F || edgeX.w <= 0.05F) {
			return;
		}
		float cx = (center.x / center.w * 0.5F + 0.5F) * w;
		float cy = (0.5F - center.y / center.w * 0.5F) * h;
		float rx = Math.max(12.0F, Math.abs((edgeX.x / edgeX.w * 0.5F + 0.5F) * w - cx));
		float ry = rx * 0.34F;

		int minX = Math.max(0, (int) (cx - rx));
		int maxX = Math.min(w - 1, (int) (cx + rx));
		int minY = Math.max(0, (int) (cy - ry));
		int maxY = Math.min(h - 1, (int) (cy + ry));

		for (int py = minY; py <= maxY; py++) {
			float dy = (py - cy) / ry;
			int row = py * w;
			for (int px = minX; px <= maxX; px++) {
				float dx = (px - cx) / rx;
				float d2 = dx * dx + dy * dy;
				if (d2 < 1.0F) {
					int shadowAlpha = (int) ((1.0F - d2) * (1.0F - d2) * 96.0F);
					colorBuf[row + px] = blendOver(colorBuf[row + px], shadowAlpha << 24);
				}
			}
		}
	}

	private static void buildCharacterSceneTriangles(StudioSceneInput input, List<StudioTriangle> out) {
		BufferedImage skin = input.skinImage() != null ? input.skinImage() : createFallbackSkin();
		boolean slim = input.slimModel();

		// Pose angles (in radians, standard Minecraft ModelPart space where +Y is down, -Z is front, +Z is back!)
		float bodyRotY = 0.0F, bodyPitchX = 0.0F, bodyOffsetY = 0.0F;
		float headPitch = -0.06F, headYaw = 0.16F, headRoll = 0.0F;
		float rArmX = -0.18F, rArmY = 0.0F, rArmZ = 0.08F;
		float lArmX = 0.14F, lArmY = 0.0F, lArmZ = -0.08F;
		float rLegX = 0.10F, rLegZ = 0.03F;
		float lLegX = -0.10F, lLegZ = -0.03F;
		float capePitch = 0.16F;
		float walkSpeed = 0.0F;
		float glideTicks = 0.0F;

		switch (input.pose()) {
			case HEROIC -> {
				bodyRotY = -0.32F;
				headYaw = 0.24F;
				headPitch = -0.07F;
				rArmX = -0.22F; rArmZ = 0.11F;
				lArmX = 0.18F;  lArmZ = -0.11F;
				rLegX = -0.12F; rLegZ = 0.04F;
				lLegX = 0.12F;  lLegZ = -0.04F;
				capePitch = 0.20F;
			}
			case VICTORY_WAVE -> {
				bodyRotY = -0.20F;
				headYaw = 0.14F;
				headPitch = -0.10F;
				headRoll = -0.07F;
				rArmX = -2.45F; rArmZ = 0.34F; // Cheerful raised wave!
				lArmX = 0.16F;  lArmZ = -0.10F;
				rLegX = -0.08F; rLegZ = 0.03F;
				lLegX = 0.10F;  lLegZ = -0.03F;
				capePitch = 0.18F;
			}
			case ACTION_WALK -> {
				bodyRotY = -0.45F;
				headYaw = 0.30F;
				headPitch = -0.04F;
				rArmX = 0.56F;  rArmZ = 0.08F;
				lArmX = -0.56F; lArmZ = -0.08F;
				rLegX = -0.54F;
				lLegX = 0.54F;
				capePitch = 0.44F;
				walkSpeed = 0.65F;
			}
			case SKY_GLIDE -> {
				bodyRotY = -0.35F;
				bodyPitchX = 0.42F;
				bodyOffsetY = -2.2F;
				headPitch = -0.32F;
				headYaw = 0.20F;
				rArmX = 0.28F; rArmZ = 0.48F;
				lArmX = 0.28F; lArmZ = -0.48F;
				rLegX = 0.24F; rLegZ = 0.05F;
				lLegX = 0.18F; lLegZ = -0.05F;
				capePitch = 0.58F;
				glideTicks = 10.0F;
			}
			case BACK_SHOWCASE -> {
				bodyRotY = 2.72F; // Showing back, wings & cape in full glory!
				headYaw = -0.52F; // Glancing back over shoulder
				headPitch = -0.05F;
				rArmX = -0.16F; rArmZ = 0.12F;
				lArmX = 0.16F;  lArmZ = -0.12F;
				rLegX = 0.10F;
				lLegX = -0.10F;
				capePitch = 0.18F;
			}
		}

		// World transform converting Minecraft model space (origin at neck y=0, +Y=down to feet at y=+24, -Z=front, +Z=back)
		// into Studio World Space (feet at y=0, +Y=UP, +Z=towards front camera at +Z!):
		// Specifically: studioX = -modelX / 16, studioY = (24 - modelY) / 16, studioZ = -modelZ / 16
		// Wait: scaling (-1/16, -1/16, -1/16) has det = -1 (flips winding), whereas rotateX(PI) * rotateY(PI) = (-1, -1, +1) has det = +1!!
		// Let's check rotateZ(PI) * rotateY(PI):
		// rotateZ(PI): (x, y, z) -> (-x, -y, z) [det = +1! +Y down becomes +Y UP! +X character-left becomes -X viewer-right!]
		// Wait: when looking at character's FRONT (-Z in model space), we want model -Z to face camera +Z:
		// rotateX(PI): (x, y, z) -> (x, -y, -z) [det = +1!!]:
		//   model y=+24 (feet) -> -24 (+24 translate = 0!)
		//   model y=-8 (top of head) -> +8 (+24 = +32 -> /16 = +2.0 blocks!)
		//   model z=-2 (chest/front) -> +2 (facing camera at +Z!)
		//   model z=+2 (back/wings)  -> -2 (behind character!)
		//   model x=+4 (character's left arm) -> +4 (to the viewer's right when facing character!)
		//   AND det(rotateX(PI)) = +1, so ALL triangle normals & CCW windings are 100% preserved!!
		Matrix4f rootWorld = new Matrix4f()
				.translate(0.0F, (24.0F - bodyOffsetY) / 16.0F, 0.0F)
				.scale(1.0F / 16.0F)
				.rotateX((float) Math.PI)
				.rotateY(bodyRotY)
				.rotateX(bodyPitchX);

		// 1) Head & 3D Hat (pivot 0, 0, 0)
		Matrix4f headMat = new Matrix4f(rootWorld).rotateY(headYaw).rotateX(headPitch).rotateZ(headRoll);
		addModelBox(out, headMat, skin, 64, 64, 0, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.0F, false);
		addModelBox(out, headMat, skin, 64, 64, 32, 0, -4.0F, -8.0F, -4.0F, 8, 8, 8, 0.5F, true);

		// 2) Torso & 3D Jacket (pivot 0, 0, 0)
		addModelBox(out, rootWorld, skin, 64, 64, 16, 16, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.0F, false);
		addModelBox(out, rootWorld, skin, 64, 64, 16, 32, -4.0F, 0.0F, -2.0F, 8, 12, 4, 0.25F, true);

		// 3) Right Arm (-X) & Left Arm (+X)
		int armW = slim ? 3 : 4;
		float rBoxX = slim ? -2.0F : -3.0F;
		Matrix4f rArmMat = new Matrix4f(rootWorld).translate(-5.0F, 2.0F, 0.0F).rotateX(rArmX).rotateY(rArmY).rotateZ(rArmZ);
		addModelBox(out, rArmMat, skin, 64, 64, 40, 16, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.0F, false);
		addModelBox(out, rArmMat, skin, 64, 64, 40, 32, rBoxX, -2.0F, -2.0F, armW, 12, 4, 0.25F, true);

		Matrix4f lArmMat = new Matrix4f(rootWorld).translate(5.0F, 2.0F, 0.0F).rotateX(lArmX).rotateY(lArmY).rotateZ(lArmZ);
		addModelBox(out, lArmMat, skin, 64, 64, 32, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.0F, false);
		addModelBox(out, lArmMat, skin, 64, 64, 48, 48, -1.0F, -2.0F, -2.0F, armW, 12, 4, 0.25F, true);

		// 4) Right Leg (-X) & Left Leg (+X) (pivot ±1.9, 12, 0)
		Matrix4f rLegMat = new Matrix4f(rootWorld).translate(-1.9F, 12.0F, 0.0F).rotateX(rLegX).rotateZ(rLegZ);
		addModelBox(out, rLegMat, skin, 64, 64, 0, 16, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F, false);
		addModelBox(out, rLegMat, skin, 64, 64, 0, 32, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F, true);

		Matrix4f lLegMat = new Matrix4f(rootWorld).translate(1.9F, 12.0F, 0.0F).rotateX(lLegX).rotateZ(lLegZ);
		addModelBox(out, lLegMat, skin, 64, 64, 16, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.0F, false);
		addModelBox(out, lLegMat, skin, 64, 64, 0, 48, -2.0F, 0.0F, -2.0F, 4, 12, 4, 0.25F, true);

		// 5) Optional 3D Waving Cape (attached to upper back z = +2.15, rotated so front motif faces outward +Z!)
		if (input.capeImage() != null) {
			Matrix4f capeMat = new Matrix4f(rootWorld)
					.translate(0.0F, 0.2F, 2.25F)
					.rotateX(capePitch)
					.rotateY((float) Math.PI); // Flip so cape UV front (1..11, 1..17) faces outward away from back!
			addModelBox(out, capeMat, input.capeImage(), 64, 32, 0, 0, -5.0F, 0.0F, -0.5F, 10, 16, 1, 0.0F, false);
		}

		// 6) Optional 3D Cosmetic Wings (exact CommonWingMeshEngine geometry!)
		if (input.wingSettings() != null && !input.wingSettings().isEmpty() && input.wingTextureImage() != null) {
			// CommonWingMeshEngine outputs in body-local BLOCK units (already scaled by 1/16), so multiply by rootWorld * scale(16)!
			Matrix4f wingBodyBlockMat = new Matrix4f(rootWorld).scale(16.0F);
			Matrix3f wingNormMat = new Matrix3f();
			wingBodyBlockMat.normal(wingNormMat);

			BufferedImage wingTex = input.wingTextureImage();
			WingStyle style = input.wingStyle() != null ? input.wingStyle() : WingStyle.PIXEL_FEATHER;

			CommonWingMeshEngine.emitWingQuadsInBodySpace(
					style,
					input.wingSpriteCacheKey(),
					input.wingPresetClasspathRelPath(),
					input.wingSettings(),
					false,
					false,
					walkSpeed,
					1.2F,
					glideTicks,
					glideTicks > 0.1F,
					0.85D,
					(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
						Vector4f p0 = new Vector4f(x0, y0, z0, 1.0F).mul(wingBodyBlockMat);
						Vector4f p1 = new Vector4f(x1, y1, z1, 1.0F).mul(wingBodyBlockMat);
						Vector4f p2 = new Vector4f(x2, y2, z2, 1.0F).mul(wingBodyBlockMat);
						Vector4f p3 = new Vector4f(x3, y3, z3, 1.0F).mul(wingBodyBlockMat);
						Vector3f wn = new Vector3f(nx, ny, nz).mul(wingNormMat).normalize();
						boolean trans = (style == WingStyle.SCULPTED_DRAGON || style == WingStyle.SCULPTED_CRYSTAL);
						addQuadAsTriangles(
								out, wingTex, argb, trans, wn.x, wn.y, wn.z,
								p0.x, p0.y, p0.z, u0, v0,
								p1.x, p1.y, p1.z, u1, v1,
								p2.x, p2.y, p2.z, u2, v2,
								p3.x, p3.y, p3.z, u3, v3
						);
					}
			);
		}

		// 7) Optional Floating Animated 3D Mini-Figurine Companion
		CompanionRenderSettings comp = input.companionSettings();
		if (comp != null && !comp.isEmpty()) {
			Matrix4f compBodyBlockMat = new Matrix4f(rootWorld).scale(16.0F);
			Matrix3f compNormMat = new Matrix3f();
			compBodyBlockMat.normal(compNormMat);

			CompanionStyle compStyle = CommonCompanionMeshEngine.resolveStyle(comp.companionId());
			if (compStyle == CompanionStyle.MINI_PLAYER) {
				BufferedImage dollSkin = comp.usesCustomSkinTexture() && input.customCompanionSkinImage() != null
						? input.customCompanionSkinImage()
						: skin;
				boolean dollSlim = comp.usesPlayerOwnSkin() && slim;
				CommonCompanionMeshEngine.emitMiniPlayerSkinQuadsInBodySpace(
						comp, dollSlim, false, walkSpeed, 1.2F, glideTicks, headYaw, headPitch, 2.0D,
						(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
							Vector4f p0 = new Vector4f(x0, y0, z0, 1.0F).mul(compBodyBlockMat);
							Vector4f p1 = new Vector4f(x1, y1, z1, 1.0F).mul(compBodyBlockMat);
							Vector4f p2 = new Vector4f(x2, y2, z2, 1.0F).mul(compBodyBlockMat);
							Vector4f p3 = new Vector4f(x3, y3, z3, 1.0F).mul(compBodyBlockMat);
							Vector3f wn = new Vector3f(nx, ny, nz).mul(compNormMat).normalize();
							addQuadAsTriangles(
									out, dollSkin, argb, true, wn.x, wn.y, wn.z,
									p0.x, p0.y, p0.z, u0, v0,
									p1.x, p1.y, p1.z, u1, v1,
									p2.x, p2.y, p2.z, u2, v2,
									p3.x, p3.y, p3.z, u3, v3
							);
						}
				);
			}

			BufferedImage creaturesTex = CommonCompanionMeshEngine.loadCreaturesAtlasImage();
			if (creaturesTex != null) {
				CommonCompanionMeshEngine.emitCreatureOrAccentQuadsInBodySpace(
						comp, false, walkSpeed, 1.2F, glideTicks, headYaw, headPitch, 2.0D,
						(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, argb) -> {
							Vector4f p0 = new Vector4f(x0, y0, z0, 1.0F).mul(compBodyBlockMat);
							Vector4f p1 = new Vector4f(x1, y1, z1, 1.0F).mul(compBodyBlockMat);
							Vector4f p2 = new Vector4f(x2, y2, z2, 1.0F).mul(compBodyBlockMat);
							Vector4f p3 = new Vector4f(x3, y3, z3, 1.0F).mul(compBodyBlockMat);
							Vector3f wn = new Vector3f(nx, ny, nz).mul(compNormMat).normalize();
							addQuadAsTriangles(
									out, creaturesTex, argb, true, wn.x, wn.y, wn.z,
									p0.x, p0.y, p0.z, u0, v0,
									p1.x, p1.y, p1.z, u1, v1,
									p2.x, p2.y, p2.z, u2, v2,
									p3.x, p3.y, p3.z, u3, v3
							);
						}
				);
			}
		}
	}

	private static void addModelBox(
			List<StudioTriangle> out,
			Matrix4f mat,
			BufferedImage tex,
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
			float inflate,
			boolean outerLayer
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

		// 6 standard Minecraft box faces
		emitBoxFace(out, mat, normMat, tex, outerLayer, 0, -1, 0, x1, y0, z1, u2, v1, x0, y0, z1, u1, v1, x0, y0, z0, u1, v0, x1, y0, z0, u2, v0); // Top (-Y)
		emitBoxFace(out, mat, normMat, tex, outerLayer, 0, 1, 0, x1, y1, z0, u3, v0, x0, y1, z0, u2, v0, x0, y1, z1, u2, v1, x1, y1, z1, u3, v1);  // Bottom (+Y)
		emitBoxFace(out, mat, normMat, tex, outerLayer, -1, 0, 0, x0, y0, z0, u0, v1, x0, y0, z1, u1, v1, x0, y1, z1, u1, v2, x0, y1, z0, u0, v2); // Right (-X)
		emitBoxFace(out, mat, normMat, tex, outerLayer, 0, 0, -1, x1, y0, z0, u2, v1, x0, y0, z0, u1, v1, x0, y1, z0, u1, v2, x1, y1, z0, u2, v2); // Front (-Z)
		emitBoxFace(out, mat, normMat, tex, outerLayer, 1, 0, 0, x1, y0, z1, u4, v1, x1, y0, z0, u2, v1, x1, y1, z0, u2, v2, x1, y1, z1, u4, v2);  // Left (+X)
		emitBoxFace(out, mat, normMat, tex, outerLayer, 0, 0, 1, x0, y0, z1, u4, v1, x1, y0, z1, u5, v1, x1, y1, z1, u5, v2, x0, y1, z1, u4, v2);  // Back (+Z)
	}

	private static void emitBoxFace(
			List<StudioTriangle> out,
			Matrix4f mat,
			Matrix3f normMat,
			BufferedImage tex,
			boolean outerLayer,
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
		Vector3f wn = new Vector3f(nx, ny, nz).mul(normMat).normalize();

		// Inset UVs slightly by 0.0002 to avoid sampling adjacent skin UV islands on NEAREST borders
		float cu = (u0 + u1 + u2 + u3) * 0.25F;
		float cv = (v0 + v1 + v2 + v3) * 0.25F;
		float s = 0.9985F;
		addQuadAsTriangles(
				out, tex, 0xFFFFFFFF, outerLayer, wn.x, wn.y, wn.z,
				p0.x, p0.y, p0.z, cu + (u0 - cu) * s, cv + (v0 - cv) * s,
				p1.x, p1.y, p1.z, cu + (u1 - cu) * s, cv + (v1 - cv) * s,
				p2.x, p2.y, p2.z, cu + (u2 - cu) * s, cv + (v2 - cv) * s,
				p3.x, p3.y, p3.z, cu + (u3 - cu) * s, cv + (v3 - cv) * s
		);
	}

	private static void addQuadAsTriangles(
			List<StudioTriangle> out,
			BufferedImage tex,
			int tintArgb,
			boolean translucent,
			float nx, float ny, float nz,
			float x0, float y0, float z0, float u0, float v0,
			float x1, float y1, float z1, float u1, float v1,
			float x2, float y2, float z2, float u2, float v2,
			float x3, float y3, float z3, float u3, float v3
	) {
		out.add(new StudioTriangle(x0, y0, z0, u0, v0, x1, y1, z1, u1, v1, x2, y2, z2, u2, v2, nx, ny, nz, tintArgb, tex, translucent));
		if (Math.abs(x2 - x3) > 1.0e-5F || Math.abs(y2 - y3) > 1.0e-5F || Math.abs(z2 - z3) > 1.0e-5F) {
			out.add(new StudioTriangle(x0, y0, z0, u0, v0, x2, y2, z2, u2, v2, x3, y3, z3, u3, v3, nx, ny, nz, tintArgb, tex, translucent));
		}
	}

	private static void rasterizeTriangle(
			StudioTriangle tri,
			Matrix4f viewProj,
			int[] colorBuf,
			float[] depthBuf,
			int w,
			int h,
			Vector3f keyLight,
			Vector3f rimLight,
			boolean blendTranslucent
	) {
		Vector4f c0 = new Vector4f(tri.x0, tri.y0, tri.z0, 1.0F).mul(viewProj);
		Vector4f c1 = new Vector4f(tri.x1, tri.y1, tri.z1, 1.0F).mul(viewProj);
		Vector4f c2 = new Vector4f(tri.x2, tri.y2, tri.z2, 1.0F).mul(viewProj);

		if (c0.w <= 0.1F || c1.w <= 0.1F || c2.w <= 0.1F) {
			return;
		}

		float invW0 = 1.0F / c0.w, invW1 = 1.0F / c1.w, invW2 = 1.0F / c2.w;
		float sx0 = (c0.x * invW0 * 0.5F + 0.5F) * w;
		float sy0 = (0.5F - c0.y * invW0 * 0.5F) * h;
		float sz0 = c0.z * invW0;

		float sx1 = (c1.x * invW1 * 0.5F + 0.5F) * w;
		float sy1 = (0.5F - c1.y * invW1 * 0.5F) * h;
		float sz1 = c1.z * invW1;

		float sx2 = (c2.x * invW2 * 0.5F + 0.5F) * w;
		float sy2 = (0.5F - c2.y * invW2 * 0.5F) * h;
		float sz2 = c2.z * invW2;

		float area = (sx1 - sx0) * (sy2 - sy0) - (sy1 - sy0) * (sx2 - sx0);
		if (Math.abs(area) < 1.0e-3F) {
			return;
		}
		// Cull backfaces on opaque solid body cubes, but render both sides of outer 3D skin layers & wings!
		if (!blendTranslucent && area > 0.0F) {
			return;
		}

		// Studio 3-point directional lighting
		float ndotlKey = Math.max(0.0F, tri.nx * keyLight.x + tri.ny * keyLight.y + tri.nz * keyLight.z);
		float ndotlRim = Math.max(0.0F, tri.nx * rimLight.x + tri.ny * rimLight.y + tri.nz * rimLight.z);
		float shade = Math.min(1.06F, 0.62F + ndotlKey * 0.36F + ndotlRim * 0.14F);

		int minX = Math.max(0, (int) Math.floor(Math.min(sx0, Math.min(sx1, sx2))));
		int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(sx0, Math.max(sx1, sx2))));
		int minY = Math.max(0, (int) Math.floor(Math.min(sy0, Math.min(sy1, sy2))));
		int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(sy0, Math.max(sy1, sy2))));

		float invArea = 1.0F / area;
		int texW = tri.texture.getWidth();
		int texH = tri.texture.getHeight();
		int tr = (tri.tintArgb >>> 16) & 0xFF;
		int tg = (tri.tintArgb >>> 8) & 0xFF;
		int tb = tri.tintArgb & 0xFF;

		float u0w = tri.u0 * invW0, u1w = tri.u1 * invW1, u2w = tri.u2 * invW2;
		float v0w = tri.v0 * invW0, v1w = tri.v1 * invW1, v2w = tri.v2 * invW2;

		for (int py = minY; py <= maxY; py++) {
			float fy = py + 0.5F;
			int rowOff = py * w;
			for (int px = minX; px <= maxX; px++) {
				float fx = px + 0.5F;

				float w0 = ((sx1 - fx) * (sy2 - fy) - (sy1 - fy) * (sx2 - fx)) * invArea;
				float w1 = ((sx2 - fx) * (sy0 - fy) - (sy2 - fy) * (sx0 - fx)) * invArea;
				float w2 = 1.0F - w0 - w1;
				if (w0 < -1.0e-4F || w1 < -1.0e-4F || w2 < -1.0e-4F) {
					continue;
				}

				float z = w0 * sz0 + w1 * sz1 + w2 * sz2;
				int idx = rowOff + px;
				if (z > depthBuf[idx]) {
					continue;
				}

				float perspW = 1.0F / (w0 * invW0 + w1 * invW1 + w2 * invW2);
				float u = (w0 * u0w + w1 * u1w + w2 * u2w) * perspW;
				float v = (w0 * v0w + w1 * v1w + w2 * v2w) * perspW;

				int tx = Math.clamp((int) (u * texW), 0, texW - 1);
				int ty = Math.clamp((int) (v * texH), 0, texH - 1);
				int texel = tri.texture.getRGB(tx, ty);
				int alpha = (texel >>> 24) & 0xFF;
				if (alpha < 18) {
					continue;
				}

				int r = Math.min(255, (int) ((((texel >>> 16) & 0xFF) * tr / 255.0F) * shade));
				int g = Math.min(255, (int) ((((texel >>> 8) & 0xFF) * tg / 255.0F) * shade));
				int b = Math.min(255, (int) (((texel & 0xFF) * tb / 255.0F) * shade));
				int shadedArgb = (alpha << 24) | (r << 16) | (g << 8) | b;

				if (!blendTranslucent || alpha >= 250) {
					depthBuf[idx] = z;
					colorBuf[idx] = (0xFF << 24) | (r << 16) | (g << 8) | b;
				} else {
					colorBuf[idx] = blendOver(colorBuf[idx], shadedArgb);
				}
			}
		}
	}

	private static int blendOver(int dst, int src) {
		int sa = (src >>> 24) & 0xFF;
		if (sa <= 0) return dst;
		if (sa >= 255) return src;
		int da = (dst >>> 24) & 0xFF;
		int invSa = 255 - sa;
		int outA = sa + (da * invSa + 127) / 255;
		if (outA == 0) return 0;

		int sr = (src >>> 16) & 0xFF, sg = (src >>> 8) & 0xFF, sb = src & 0xFF;
		int dr = (dst >>> 16) & 0xFF, dg = (dst >>> 8) & 0xFF, db = dst & 0xFF;

		int outR = (sr * sa * 255 + dr * da * invSa) / (outA * 255);
		int outG = (sg * sa * 255 + dg * da * invSa) / (outA * 255);
		int outB = (sb * sa * 255 + db * da * invSa) / (outA * 255);
		return (outA << 24) | (Math.min(255, outR) << 16) | (Math.min(255, outG) << 8) | Math.min(255, outB);
	}
}
