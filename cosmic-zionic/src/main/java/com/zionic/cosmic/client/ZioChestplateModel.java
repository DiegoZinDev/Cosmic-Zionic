package com.zionic.cosmic.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** One sculpted chest shape; each tier supplies its own colored equipment texture. */
public final class ZioChestplateModel extends HumanoidModel<HumanoidRenderState> {
    public ZioChestplateModel(ModelPart root) {
        super(root);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = HumanoidModel.createMesh(new CubeDeformation(0.12f), 0.0f);
        PartDefinition root = mesh.getRoot();
        // The armor slot may keep all HumanoidModel parts visible; empty geometry makes the chest slot self-contained.
        for (String part : new String[]{"head", "hat", "left_leg", "right_leg"}) {
            root.addOrReplaceChild(part, CubeListBuilder.create(), PartPose.ZERO);
        }
        PartDefinition body = root.getChild("body");
        PartDefinition leftArm = root.getChild("left_arm");
        PartDefinition rightArm = root.getChild("right_arm");

        root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("left_arm", CubeListBuilder.create(), PartPose.offset(5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create(), PartPose.offset(-5.0f, 2.0f, 0.0f));
        body = root.getChild("body");
        leftArm = root.getChild("left_arm");
        rightArm = root.getChild("right_arm");

        body.addOrReplaceChild("breastplate", CubeListBuilder.create()
            .texOffs(0, 32).addBox(-3.8f, 1.0f, -2.65f, 7.6f, 9.0f, 0.7f)
            .texOffs(0, 51).addBox(-2.8f, 9.4f, -2.65f, 5.6f, 1.2f, 0.5f), PartPose.ZERO);
        body.addOrReplaceChild("core_socket", CubeListBuilder.create()
            .texOffs(24, 32).addBox(-1.55f, 2.7f, -3.05f, 3.1f, 3.1f, 0.55f)
            .texOffs(38, 32).addBox(-0.82f, 3.35f, -3.30f, 1.64f, 1.75f, 0.35f), PartPose.ZERO);
        body.addOrReplaceChild("collar", CubeListBuilder.create()
            .texOffs(22, 43).addBox(-4.1f, -0.8f, -2.50f, 8.2f, 1.0f, 5.0f), PartPose.ZERO);
        for (int side : new int[]{-1, 1}) {
            body.addOrReplaceChild("white_chevron_" + side, CubeListBuilder.create()
                .texOffs(22, 43).addBox(-0.65f, 0.0f, -0.25f, 1.3f, 4.0f, 0.5f),
                PartPose.offsetAndRotation(side * 2.1f, 4.5f, -2.93f, 0.0f, 0.0f, side * 0.35f));
        }
        for (int side : new int[]{-1, 1}) {
            PartDefinition arm = side < 0 ? rightArm : leftArm;
            arm.addOrReplaceChild("pauldron", CubeListBuilder.create()
                .texOffs(0, 54).addBox(-2.55f, -1.45f, -2.45f, 5.1f, 2.8f, 4.9f), PartPose.ZERO);
            arm.addOrReplaceChild("white_cap", CubeListBuilder.create()
                .texOffs(22, 43).addBox(-2.30f, -1.65f, -2.60f, 4.6f, 1.1f, 4.9f), PartPose.ZERO);
            arm.addOrReplaceChild("cosmic_horn", CubeListBuilder.create()
                .texOffs(38, 32).addBox(-0.48f, -3.8f, -0.55f, 0.96f, 3.2f, 1.1f),
                PartPose.offsetAndRotation(side * 1.4f, -1.0f, 0.0f, 0.0f, 0.0f, side * 0.30f));
            arm.addOrReplaceChild("horn_tip", CubeListBuilder.create()
                .texOffs(22, 43).addBox(-0.28f, -2.5f, -0.36f, 0.56f, 2.6f, 0.72f),
                PartPose.offsetAndRotation(side * 1.7f, -4.2f, 0.0f, 0.0f, 0.0f, side * 0.30f));
        }
        return LayerDefinition.create(mesh, 64, 64);
    }
}
