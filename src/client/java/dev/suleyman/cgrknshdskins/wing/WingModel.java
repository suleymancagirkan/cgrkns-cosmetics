package dev.suleyman.cgrknshdskins.wing;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * CraftRise / Dragon-Wings style articulated 3D pixel-art wing model.
 * Uses a 2-segment hinged wing blade (inner 10x20 + outer 14x20 = 24x20px per wing)
 * reinforced with a 3D upper bone strut and smooth idle/run/glide animations.
 */
public final class WingModel extends Model<AvatarRenderState> {
	private final ModelPart leftWingInner;
	private final ModelPart leftWingOuter;
	private final ModelPart rightWingInner;
	private final ModelPart rightWingOuter;

	public WingModel(ModelPart root) {
		super(root, RenderTypes::entityTranslucent);
		this.leftWingInner = root.getChild("left_wing_inner");
		this.leftWingOuter = this.leftWingInner.getChild("left_wing_outer");
		this.rightWingInner = root.getChild("right_wing_inner");
		this.rightWingOuter = this.rightWingInner.getChild("right_wing_outer");
	}

	public static LayerDefinition createWingLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Left wing (extends toward +X, sweeps outward & slightly back)
		PartDefinition leftInner = root.addOrReplaceChild(
				"left_wing_inner",
				CubeListBuilder.create()
						.texOffs(0, 0)
						.addBox(0.0F, -2.5F, -0.55F, 10.0F, 1.5F, 1.1F)
						.texOffs(0, 10)
						.addBox(0.0F, -2.0F, -0.35F, 10.0F, 20.0F, 0.7F),
				PartPose.offsetAndRotation(1.2F, 2.0F, 2.1F, 0.10F, -0.45F, -0.10F)
		);

		leftInner.addOrReplaceChild(
				"left_wing_outer",
				CubeListBuilder.create()
						.texOffs(10, 0)
						.addBox(0.0F, -2.5F, -0.45F, 13.0F, 1.2F, 0.9F)
						.texOffs(10, 10)
						.addBox(0.0F, -2.0F, -0.35F, 14.0F, 20.0F, 0.7F),
				PartPose.offsetAndRotation(9.8F, 0.0F, 0.0F, 0.0F, -0.18F, 0.04F)
		);

		// Right wing (mirrored along -X)
		PartDefinition rightInner = root.addOrReplaceChild(
				"right_wing_inner",
				CubeListBuilder.create()
						.mirror()
						.texOffs(0, 0)
						.addBox(-10.0F, -2.5F, -0.55F, 10.0F, 1.5F, 1.1F)
						.texOffs(0, 10)
						.addBox(-10.0F, -2.0F, -0.35F, 10.0F, 20.0F, 0.7F),
				PartPose.offsetAndRotation(-1.2F, 2.0F, 2.1F, 0.10F, 0.45F, 0.10F)
		);

		rightInner.addOrReplaceChild(
				"right_wing_outer",
				CubeListBuilder.create()
						.mirror()
						.texOffs(10, 0)
						.addBox(-13.0F, -2.5F, -0.45F, 13.0F, 1.2F, 0.9F)
						.texOffs(10, 10)
						.addBox(-14.0F, -2.0F, -0.35F, 14.0F, 20.0F, 0.7F),
				PartPose.offsetAndRotation(-9.8F, 0.0F, 0.0F, 0.0F, 0.18F, -0.04F)
		);

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(AvatarRenderState state) {
		super.setupAnim(state);

		float time = state.ageInTicks;
		float moveSpeed = Math.min(1.0F, state.walkAnimationSpeed);
		float glideFactor = Math.min(1.0F, state.fallFlyingTimeInTicks / 10.0F);

		float idleFlap = (float) Math.sin(time * 0.09F) * 0.10F;
		float runFlap = (float) Math.sin(time * 0.36F) * 0.26F * moveSpeed;
		float glideSweep = glideFactor * 0.35F + (glideFactor > 0.01F ? (float) Math.sin(time * 0.50F) * 0.18F : 0.0F);

		float yawSpread = 0.45F - glideFactor * 0.24F + idleFlap * 0.55F + runFlap * 0.45F;
		float rollLift = -0.10F - moveSpeed * 0.10F - glideSweep * 0.35F + idleFlap * 0.30F;
		float pitchTilt = state.isCrouching ? 0.24F : (0.10F + moveSpeed * 0.08F);

		this.leftWingInner.xRot = pitchTilt;
		this.leftWingInner.yRot = -yawSpread;
		this.leftWingInner.zRot = rollLift;

		this.rightWingInner.xRot = pitchTilt;
		this.rightWingInner.yRot = yawSpread;
		this.rightWingInner.zRot = -rollLift;

		float outerFlap = (float) Math.sin(time * 0.09F - 0.60F) * (0.08F + moveSpeed * 0.16F);
		this.leftWingOuter.yRot = -0.18F + outerFlap;
		this.leftWingOuter.zRot = 0.04F + outerFlap * 0.55F;

		this.rightWingOuter.yRot = 0.18F - outerFlap;
		this.rightWingOuter.zRot = -0.04F - outerFlap * 0.55F;
	}
}
