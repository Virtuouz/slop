package io.github.virtuouz.slop.vigils.client.journey;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** The robe and hood of stone that make a traveler look like the keeper, over any armor. */
final class Robe {
    private static final Robe ONE = new Robe();

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart skirt;
    private final ModelPart rightArm;
    private final ModelPart leftArm;

    private Robe() {
        MeshDefinition mesh = new MeshDefinition();
        var root = mesh.getRoot();
        var hood =
                root.addOrReplaceChild(
                        "head",
                        CubeListBuilder.create()
                                .texOffs(0, 0)
                                .addBox(-4, -8, -4, 8, 8, 8, new CubeDeformation(1.3F)),
                        PartPose.ZERO);
        hood.addOrReplaceChild(
                "tip",
                CubeListBuilder.create().texOffs(32, 32).addBox(-3, -3, 0, 6, 3, 5),
                PartPose.offsetAndRotation(0, -7.4F, 1, 0.42F, 0, 0));
        root.addOrReplaceChild(
                "body",
                CubeListBuilder.create()
                        .texOffs(32, 0)
                        .addBox(-4, 0, -2, 8, 12, 4, new CubeDeformation(1.05F)),
                PartPose.ZERO);
        root.addOrReplaceChild(
                "skirt",
                CubeListBuilder.create().texOffs(0, 16).addBox(-5, 0, -3, 10, 13, 6),
                PartPose.offset(0, 11, 0));
        root.addOrReplaceChild(
                "right_arm",
                CubeListBuilder.create()
                        .texOffs(32, 16)
                        .addBox(-3, -2, -2, 4, 11, 4, new CubeDeformation(0.8F)),
                PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild(
                "left_arm",
                CubeListBuilder.create()
                        .texOffs(48, 16)
                        .addBox(-1, -2, -2, 4, 11, 4, new CubeDeformation(0.8F)),
                PartPose.offset(5, 2, 0));
        ModelPart all = LayerDefinition.create(mesh, StoneSkin.SIZE, StoneSkin.SIZE).bakeRoot();
        head = all.getChild("head");
        body = all.getChild("body");
        skirt = all.getChild("skirt");
        rightArm = all.getChild("right_arm");
        leftArm = all.getChild("left_arm");
    }

    static void draw(
            PlayerModel<?> on, PoseStack stack, VertexConsumer out, int light, boolean onlyArms) {
        ONE.rightArm.copyFrom(on.rightArm);
        ONE.leftArm.copyFrom(on.leftArm);
        ONE.rightArm.render(stack, out, light, OverlayTexture.NO_OVERLAY);
        ONE.leftArm.render(stack, out, light, OverlayTexture.NO_OVERLAY);
        if (!onlyArms) {
            ONE.head.copyFrom(on.head);
            ONE.body.copyFrom(on.body);
            ONE.head.render(stack, out, light, OverlayTexture.NO_OVERLAY);
            ONE.body.render(stack, out, light, OverlayTexture.NO_OVERLAY);
            ONE.skirt.render(stack, out, light, OverlayTexture.NO_OVERLAY);
        }
    }
}
