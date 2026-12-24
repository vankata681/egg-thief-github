package eggthief.client;

import eggthief.EggThiefMod;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.util.Mth;

/** A stack of boxes shaped like an egg, on two legs, waddling. */
public class HatchlingModel extends EntityModel<HatchlingRenderer.State> {
	public static final ModelLayerLocation LAYER = new ModelLayerLocation(EggThiefMod.id("hatchling"), "main");

	private final ModelPart egg;
	private final ModelPart leftLeg;
	private final ModelPart rightLeg;

	public HatchlingModel(ModelPart root) {
		super(root);
		egg = root.getChild("egg");
		leftLeg = root.getChild("left_leg");
		rightLeg = root.getChild("right_leg");
	}

	/** Texture positions here must match tools/make_textures.py. */
	public static LayerDefinition create() {
		MeshDefinition mesh = new MeshDefinition();
		mesh.getRoot().addOrReplaceChild("egg", CubeListBuilder.create()
				.texOffs(0, 0).addBox(-5, -8, -5, 10, 7, 10)
				.texOffs(0, 17).addBox(-4, -11, -4, 8, 3, 8)
				.texOffs(0, 28).addBox(-4, -1, -4, 8, 1, 8)
				.texOffs(0, 37).addBox(-2.5F, -13, -2.5F, 5, 2, 5), PartPose.offset(0, 20, 0));
		CubeListBuilder leg = CubeListBuilder.create().texOffs(40, 0).addBox(-1, 0, -1, 2, 4, 2);
		mesh.getRoot().addOrReplaceChild("left_leg", leg, PartPose.offset(2.5F, 20, 0));
		mesh.getRoot().addOrReplaceChild("right_leg", leg, PartPose.offset(-2.5F, 20, 0));
		return LayerDefinition.create(mesh, 64, 64);
	}

	@Override
	public void setupAnim(HatchlingRenderer.State state) {
		super.setupAnim(state);
		float step = state.walkAnimationPos * 0.9F;
		float speed = Math.min(state.walkAnimationSpeed, 1);
		egg.zRot = Mth.cos(step) * 0.22F * speed;
		egg.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6F;
		egg.xRot = state.xRot * Mth.DEG_TO_RAD * 0.3F;
		if (state.sitting) {
			egg.y += 4; // legs disappear underneath
			leftLeg.visible = rightLeg.visible = false;
		} else {
			leftLeg.visible = rightLeg.visible = true;
			leftLeg.xRot = Mth.cos(step) * 1.2F * speed;
			rightLeg.xRot = -leftLeg.xRot;
		}
	}
}
