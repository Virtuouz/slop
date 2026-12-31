package io.github.virtuouz.slop.testbed;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Film wardrobe. Only a command-marked stack opts its bearer in. */
public final class Props {
    private static final PlayerSkin KNIGHT = skin("knight", false);
    private static final PlayerSkin RUNNER = skin("runner", true);
    private static final PlayerSkin HUNTER = skin("hunter", false);

    private static PlayerSkin skin(String name, boolean cape) {
        return new PlayerSkin(
                PropMesh.texture(name),
                null,
                cape ? PropMesh.texture("mantle") : null,
                null,
                PlayerSkin.Model.WIDE,
                false);
    }

    @Nullable
    private static CompoundTag tag(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains("film_prop") ? data.copyTag() : null;
    }

    @Nullable
    public static PlayerSkin costume(LivingEntity actor) {
        var data = tag(actor.getMainHandItem());
        if (data == null) return null;
        return switch (data.getString("costume")) {
            case "knight" -> KNIGHT;
            case "runner" -> RUNNER;
            case "hunter" -> HUNTER;
            default -> null;
        };
    }

    @Nullable
    private static PropMesh blade(CompoundTag data) {
        return switch (data.getString("film_prop")) {
            case "scythe" -> PropModels.SCYTHE;
            case "arc" -> PropModels.ARC;
            case "great" -> PropModels.GREAT;
            case "gold" -> PropModels.GOLD;
            case "sea" -> PropModels.SEA;
            case "case" -> PropModels.CASE;
            case "reed" -> PropModels.REED;
            default -> null;
        };
    }

    public static boolean held(
            LivingEntity actor,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        var data = tag(stack);
        if (data == null) return false;
        var mesh = blade(data);
        if (mesh == null) return data.getString("film_prop").equals("empty");
        if (data.getBoolean("stowed")) return true;
        // Combat has already placed the carrier. Use its actual model basis, also in the left hand.
        var item = ItemGrip.of(actor, stack, context, left);
        var along = item.blade();
        var wide = new Vector3f(along).cross(item.face()).normalize();
        var basis = new Matrix3f(wide, along, new Vector3f(wide).cross(along));
        pose.pushPose();
        pose.translate(item.grip().x, item.grip().y, item.grip().z);
        pose.mulPose(basis.getNormalizedRotation(new Quaternionf()));
        if (mesh == PropModels.CASE) pose.translate(0, -11f / 16, 0);
        if (Stage.audit() != null) StageAudit.tip(actor, pose, data.getString("film_prop"), left);
        mesh.draw(pose, buffers, light);
        pose.popPose();
        return true;
    }

    public static void wear(
            LivingEntity actor,
            PlayerModel<?> model,
            float partial,
            PoseStack pose,
            MultiBufferSource buffers,
            int light) {
        var main = tag(actor.getMainHandItem());
        var off = tag(actor.getOffhandItem());
        if ((main == null && off == null) || actor.isInvisible()) return;
        var skin = costume(actor);
        if (skin == KNIGHT) {
            pose.pushPose();
            model.head.translateAndRotate(pose);
            PropModels.MASK.draw(pose, buffers, light);
            pose.popPose();
            for (int side : new int[] {-1, 1}) {
                float t = (actor.tickCount + partial) * .09f + side;
                pose.pushPose();
                pose.translate(
                        side * (1.13 + .08 * Math.cos(t)),
                        .22 + .15 * Math.sin(t),
                        .12 * Math.sin(t));
                pose.mulPose(Axis.YP.rotationDegrees(side * 18));
                pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin(t) * 8));
                pose.scale(1.18f, 1.18f, 1.18f);
                PropModels.JAWS.draw(pose, buffers, light);
                pose.popPose();
            }
        }
        pose.pushPose();
        model.body.translateAndRotate(pose);
        StageAudit.socket(actor, pose, "panelMount", 0, 12, 3);
        var rack = new Rack(pose, buffers, light);
        if (skin == KNIGHT) PropModels.MAIL.draw(pose, buffers, light);
        if (skin == RUNNER) rack.mount(PropModels.WAND, -4, 10, 3, 12, 77);
        if (skin == HUNTER) {
            boolean spare =
                    main != null
                            && (blade(main) == PropModels.GREAT || blade(main) == PropModels.REED);
            boolean loaded =
                    spare
                            || (main != null && main.getBoolean("stowed"))
                            || (off != null && off.getBoolean("stowed"));
            rack.mount(PropModels.QUIVER, 0, 5, loaded ? 7.8f : 4.5f, -41, 0);
            if (spare) {
                rack.pair(PropModels.SEA, 1);
                rack.pair(PropModels.GOLD, -1);
            }
        }
        rack.store(
                main, 1, off == null || blade(off) != PropModels.CASE || off.getBoolean("stowed"));
        rack.store(off, -1, true);
        pose.popPose();
    }

    private record Rack(PoseStack pose, MultiBufferSource buffers, int light) {
        void store(@Nullable CompoundTag data, int side, boolean showCase) {
            if (data == null) return;
            var mesh = blade(data);
            if (mesh == null) return;
            if (mesh == PropModels.REED && (showCase || data.getBoolean("stowed")))
                mount(PropModels.CASE, 4, 11, -5, 0, 78);
            if (!data.getBoolean("stowed") || mesh == PropModels.CASE) return;
            if (mesh == PropModels.REED) mount(mesh, 4, 11, -5, 0, 78);
            else if (mesh == PropModels.GREAT) mount(mesh, -8, -5, 11, -36, 0);
            else if (mesh == PropModels.SCYTHE) mount(mesh, 0, 7, 6, -55, 0);
            else pair(mesh, side);
        }

        void pair(PropMesh mesh, int side) {
            mount(mesh, -6 * side, -1, side > 0 ? 4 : 5.5f, -40 * side, 0);
        }

        void mount(PropMesh mesh, float x, float y, float z, float roll, float pitch) {
            pose.pushPose();
            pose.translate(x / 16, y / 16, z / 16);
            pose.mulPose(Axis.ZP.rotationDegrees(roll));
            pose.mulPose(Axis.XP.rotationDegrees(pitch));
            mesh.draw(pose, buffers, light);
            pose.popPose();
        }
    }

    private Props() {}
}
