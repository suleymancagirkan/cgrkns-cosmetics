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
 * Articulated 3-segment 3D cosmetic wing model (inner bone + outer wing + tip)
 * attached to the player's back with smooth idle, walk, crouch, and Elytra-glide animation.
 */
public final class WingModel extends Model<AvatarRenderState> {
	private final ModelPart leftWingInner;
	private final ModelPart leftWingOuter;
	private final ModelPart leftWingTip;
	private final ModelPart rightWingInner;
	private final ModelPart rightWingOuter;
	private final ModelPart rightWingTip;

	public WingModel(ModelPart root) {
		super(root, RenderTypes::entityTranslucent);
		this.leftWingInner = root.getChild("left_wing_inner");
		this.leftWingOuter = this.leftWingInner.getChild("left_wing_outer");
		this.leftWingTip = this.leftWingOuter.getChild("left_wing_tip");
		this.rightWingInner = root.getChild("right_wing_inner");
		this.rightWingOuter = this.rightWingInner.getChild("right_wing_outer");
		this.rightWingTip = this.rightWingOuter.getChild("right_wing_tip");
	}

	public static LayerDefinition createWingLayer() {
		MeshDefinition mesh = new MeshDefinition();
		PartDefinition root = mesh.getRoot();

		// Left wing (extends toward +X, angled backward toward +Z)
		PartDefinition leftInner = root.addOrReplaceChild(
				"left_wing_inner",
				CubeListBuilder.create()
						.texOffs(0, 0)
						.addBox(0.0F, -1.5F, -0.75F, 9.0F, 2.0F, 1.5F)
						.texOffs(0, 10)
						.addBox(0.5F, 0.5F, -0.4F, 9.0F, 11.0F, 0.8F),
				PartPose.offsetAndRotation(1.4F, 2.2F, 2.2F, 0.14F, -0.42F, -0.18F)
		);

		PartDefinition leftOuter = leftInner.addOrReplaceChild(
				"left_wing_outer",
				CubeListBuilder.create()
						.texOffs(10, 0)
						.addBox(0.0F, -1.2F, -0.6F, 10.0F, 1.8F, 1.2F)
						.texOffs(16, 12)
						.addBox(0.0F, 0.6F, -0.35F, 10.0F, 13.0F, 0.7F),
				PartPose.offsetAndRotation(8.8F, -0.2F, 0.0F, 0.02F, -0.16F, 0.12F)
		);

		leftOuter.addOrReplaceChild(
				"left_wing_tip",
				CubeListBuilder.create()
						.texOffs(22, 0)
						.addBox(0.0F, -0.9F, -0.45F, 6.0F, 1.4F, 0.9F)
						.texOffs(34, 16)
						.addBox(0.0F, 0.5F, -0.25F, 6.0F, 9.0F, 0.5F),
				PartPose.offsetAndRotation(9.8F, -0.1F, 0.0F, 0.0F, -0.12F, 0.20F)
		);

		// Right wing (mirrored along -X)
		PartDefinition rightInner = root.addOrReplaceChild(
				"right_wing_inner",
				CubeListBuilder.create()
						.mirror()
						.texOffs(0, 0)
						.addBox(-9.0F, -1.5F, -0.75F, 9.0F, 2.0F, 1.5F)
						.texOffs(0, 10)
						.addBox(-9.5F, 0.5F, -0.4F, 9.0F, 11.0F, 0.8F),
				PartPose.offsetAndRotation(-1.4F, 2.2F, 2.2F, 0.14F, 0.42F, 0.18F)
		);

		PartDefinition rightOuter = rightInner.addOrReplaceChild(
				"right_wing_outer",
				CubeListBuilder.create()
						.mirror()
						.texOffs(10, 0)
						.addBox(-10.0F, -1.2F, -0.6F, 10.0F, 1.8F, 1.2F)
						.texOffs(16, 12)
						.addBox(-10.0F, 0.6F, -0.35F, 10.0F, 13.0F, 0.7F),
				PartPose.offsetAndRotation(-8.8F, -0.2F, 0.0F, 0.02F, 0.16F, -0.12F)
		);

		rightOuter.addOrReplaceChild(
				"right_wing_tip",
				CubeListBuilder.create()
						.mirror()
						.texOffs(22, 0)
						.addBox(-6.0F, -0.9F, -0.45F, 6.0F, 1.4F, 0.9F)
						.texOffs(34, 16)
						.addBox(-6.0F, 0.5F, -0.25F, 6.0F, 9.0F, 0.5F),
				PartPose.offsetAndRotation(-9.8F, -0.1F, 0.0F, 0.0F, 0.12F, -0.20F)
		);

		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(AvatarRenderState state) {
		super.setupAnim(state);

		float time = state.ageInTicks;
		float moveSpeed = Math.min(1.0F, state.walkAnimationSpeed);
		float glideFactor = Math.min(1.0F, state.fallFlyingTimeInTicks / 10.0F);

		// Smooth idle breathing + faster rhythmic beat when running/gliding
		float idleFlap = (float) Math.sin(time * 0.09F) * 0.09F;
		float runFlap = (float) Math.sin(time * 0.34F) * 0.24F * moveSpeed;
		float glideSweep = glideFactor * 0.38F + (glideFactor > 0.01F ? (float) Math.sin(time * 0.48F) * 0.18F : 0.0F);

		float yawSpread = 0.42F - glideFactor * 0.22F + idleFlap * 0.55F + runFlap * 0.45F;
		float rollLift = -0.18F - moveSpeed * 0.10F - glideSweep * 0.40F + idleFlap * 0.35F;
		float pitchTilt = state.isCrouching ? 0.28F : (0.14F + moveSpeed * 0.10F);

		this.leftWingInner.xRot = pitchTilt;
		this.leftWingInner.yRot = -yawSpread;
		this.leftWingInner.zRot = rollLift;

		this.rightWingInner.xRot = pitchTilt;
		this.rightWingInner.yRot = yawSpread;
		this.rightWingInner.zRot = -rollLift;

		float outerFlap = (float) Math.sin(time * 0.09F - 0.55F) * (0.07F + moveSpeed * 0.15F);
		this.leftWingOuter.yRot = -0.16F + outerFlap;
		this.leftWingOuter.zRot = 0.12F + outerFlap * 0.65F;

		this.rightWingOuter.yRot = 0.16F - outerFlap;
		this.rightWingOuter.zRot = -0.12F - outerFlap * 0.65F;

		float tipFlap = (float) Math.sin(time * 0.09F - 1.1F) * (0.08F + moveSpeed * 0.18F);
		this.leftWingTip.yRot = -0.12F + tipFlap;
		this.leftWingTip.zRot = 0.20F + tipFlap * 0.75F;

		this.rightWingTip.yRot = 0.12F - tipFlap;
		this.rightWingTip.zRot = -0.20F - tipFlap * 0.75F;
	}
}
