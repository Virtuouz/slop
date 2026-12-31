package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.client.pose.Bending;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.Skeleton;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The film stand's empty-handed player. Distances in model pixels, positive Z behind. */
public final class Carry {
    private record Mount(
            String bone,
            float x,
            float y,
            float z,
            float roll,
            float pitch,
            float yaw,
            float length,
            float width,
            String color,
            int take,
            int returnAt) {
        Socket worn() {
            return new Socket(
                    new Vector3f(x, y + (belt() ? 12 : 0), z),
                    new Quaternionf().rotationYXZ(rad(yaw), rad(pitch), rad(roll)));
        }

        boolean belt() {
            return bone.equals("hip");
        }
    }

    private record Socket(Vector3f grip, Quaternionf turn) {
        Vector3f along(float d) {
            return turn.transform(new Vector3f(0, d, 0)).add(grip);
        }
    }

    private static Mount[] loadout = new Mount[0];

    private final List<Runnable> restore = new ArrayList<>();

    public void restore() {
        restore.forEach(Runnable::run);
        restore.clear();
    }

    private void save(ModelPart part) {
        var pose = part.storePose();
        var bend = Bending.of(part);
        restore.add(() -> {
            part.loadPose(pose);
            Bending.set(part, bend);
        });
    }

    static void select(String name) {
        if (name.equals("off")) {
            loadout = new Mount[0];
            return;
        }
        try (var reader =
                new InputStreamReader(
                        Carry.class.getResourceAsStream("/assets/slop_testbed/carry.json"),
                        StandardCharsets.UTF_8)) {
            Gson gson = new Gson();
            loadout =
                    gson.fromJson(gson.fromJson(reader, JsonObject.class).get(name), Mount[].class);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static float rad(float degrees) {
        return (float) Math.toRadians(degrees);
    }

    private static float ease(float t) {
        float u = Math.clamp(t, 0, 1);
        return u * u * (3 - 2 * u);
    }

    public void render(
            LivingEntity entity,
            EntityModel<?> model,
            PoseStack stack,
            MultiBufferSource buffers,
            int light,
            float partial) {
        if (loadout.length == 0
                || !(entity instanceof LocalPlayer player)
                || !(model instanceof PlayerModel<?> body)) return;
        for (var part :
                List.of(
                        body.head,
                        body.hat,
                        body.body,
                        body.jacket,
                        body.leftArm,
                        body.rightArm,
                        body.leftSleeve,
                        body.rightSleeve)) save(part);
        float time = Film.elapsed(partial);
        float load = ease((time - 16) / 9) * ease((72 - time) / 10);
        float open = ease((time - 27) / 11) * ease((60 - time) / 13);
        float yaw =
                body.body.yRot * (1 - load)
                        + load * (loadout[0].belt() ? -.48F : -.12F)
                        + open * .34F;
        float lean = .16F * load - .12F * open;
        Quaternionf chest = new Quaternionf().rotationYXZ(yaw, lean, 0);
        Vector3f neck = chest.transform(new Vector3f(0, -12, 0)).add(0, 12, 0);
        body.body.setPos(neck.x, neck.y, neck.z);
        body.body.setRotation(lean, yaw, 0);
        body.jacket.copyFrom(body.body);
        body.head.setPos(neck.x, neck.y, neck.z);
        body.hat.copyFrom(body.head);
        var ink =
                buffers.getBuffer(
                        RenderType.entityCutoutNoCull(
                                ResourceLocation.fromNamespaceAndPath(
                                        "slop_testbed", "textures/stand.png")));
        var props = new CarryProps(stack, ink, light);
        float aside = player.getSkin().model() == PlayerSkin.Model.SLIM ? .5F : 1;
        for (int i = 0; i < loadout.length; i++) {
            Mount m = loadout[i];
            int side = i == 0 ? -1 : 1;
            float phase = Math.min(time - m.take, m.returnAt - time);
            float reach = ease((phase + 9) / 9);
            Socket rest = m.worn();
            if (!m.belt()) {
                chest.transform(rest.grip).add(neck);
                rest.turn.premul(chest);
            }
            Socket blade;
            if (m.belt()) {
                // Both hands pull on the same line until the point clears the mouth.
                float pull = ease(phase / 7);
                float cut = ease((phase - 7) / 6);
                Vector3f mouth = rest.along(3 + 8 * pull);
                Vector3f grip = rest.along(-8 * pull).lerp(new Vector3f(-10, 6, -5), cut);
                blade =
                        new Socket(
                                grip,
                                new Quaternionf(rest.turn)
                                        .rotateLocalY(rad(170 * cut))
                                        .rotateX(rad(18 * cut)));
                Socket sheath =
                        new Socket(
                                mouth.lerp(new Vector3f(6, 9, 3), cut),
                                new Quaternionf(rest.turn).rotateLocalY(rad(-63 * cut)));
                Vector3f off = arm(body, 1, aside, chest, neck, sheath.grip, reach);
                props.sheath(new Socket(phase >= 0 ? off : sheath.grip, sheath.turn), m.length - 3);
            } else {
                // Lift clear behind the head before fanning out past the ear.
                float lift = ease(phase / 6);
                float sweep = ease((phase - 4) / 9);
                Vector3f grip =
                        new Vector3f(rest.grip)
                                .lerp(new Vector3f(10 * side, -2, 5), lift)
                                .lerp(new Vector3f(10 * side, 6, -5), sweep);
                Quaternionf turn =
                        new Quaternionf(rest.turn)
                                .rotateZ(
                                        rad(
                                                side
                                                        * (134 * lift
                                                                + (loadout.length == 2 ? 54 : 109)
                                                                        * sweep)))
                                .rotateLocalY(rad(side * 35 * sweep));
                blade = new Socket(grip, turn);
            }
            Vector3f fist = arm(body, side, aside, chest, neck, blade.grip, reach);
            props.sword(
                    new Socket(phase >= 0 ? fist : rest.grip, blade.turn),
                    m.length,
                    m.width,
                    Integer.parseInt(m.color, 16));
        }
    }

    private static Vector3f arm(
            PlayerModel<?> model,
            int side,
            float aside,
            Quaternionf chest,
            Vector3f neck,
            Vector3f goal,
            float reach) {
        ModelPart arm = side < 0 ? model.rightArm : model.leftArm;
        Vector3f root = chest.transform(new Vector3f(5 * side, 2, 0)).add(neck);
        Vector3f pole = new Vector3f(1.8F * side, .55F, 1);
        Limb solved = Skeleton.arm(root, goal, pole, side * aside);
        var rest =
                new Limb(
                        new Vector3f(arm.x, arm.y, arm.z),
                        new Quaternionf().rotationZYX(arm.zRot, arm.yRot, arm.xRot),
                        Bending.of(arm));
        Limb limb = rest.mix(solved, reach);
        Vector3f angles = Limb.angles(limb.turn());
        arm.setPos(limb.at().x, limb.at().y, limb.at().z);
        arm.setRotation(angles.x, angles.y, angles.z);
        Bending.set(arm, limb.bend());
        (side < 0 ? model.rightSleeve : model.leftSleeve).copyFrom(arm);
        return Skeleton.fist(limb, side * aside);
    }

    private record CarryProps(PoseStack stack, VertexConsumer ink, int light) {
        void place(Socket socket) {
            stack.pushPose();
            stack.translate(socket.grip.x / 16, socket.grip.y / 16, socket.grip.z / 16);
            stack.mulPose(socket.turn);
        }

        void sword(Socket at, float length, float width, int color) {
            place(at);
            box(0, -4, 1, 7, 1, 0x472e38);
            for (int i = -4; i < 3; i += 2) box(0, i, 1.1F, .55F, 1.1F, 0xeec785);
            box(0, 2.2F, width + 3, .8F, 1.2F, 0xa66536);
            box(0, 3, width, length - 5, .7F, color);
            box(0, length - 2, width * .55F, 2, .55F, 0xf1ffff);
            if (width >= 2) {
                box(0, 3, width * .48F, length - 6, .8F, 0x405a80);
                box(width * .44F, 3, width * .15F, length - 5, .74F, 0xf5ffff);
            }
            stack.popPose();
        }

        void sheath(Socket at, float length) {
            place(at);
            box(0, 0, 1.6F, length + .5F, 1.25F, 0x271831);
            box(0, 0, 2, 1, 1.6F, 0xbd7647);
            for (int i = 1; i < length; i += 2) box(0, i, .7F, .7F, 1.4F, 0xffdfa4);
            stack.popPose();
        }

        void box(float x, float y, float w, float h, float depth, int color) {
            new ModelPart.Cube(
                            0,
                            0,
                            x - w / 2,
                            y,
                            -depth / 2,
                            w,
                            h,
                            depth,
                            0,
                            0,
                            0,
                            false,
                            64,
                            64,
                            EnumSet.allOf(Direction.class))
                    .compile(
                            stack.last(),
                            ink,
                            light,
                            OverlayTexture.NO_OVERLAY,
                            0xff000000 | color);
        }
    }
}
