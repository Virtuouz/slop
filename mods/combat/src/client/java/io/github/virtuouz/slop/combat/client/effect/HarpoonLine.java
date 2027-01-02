package io.github.virtuouz.slop.combat.client.effect;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.pose.ItemGrip;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Resolve both ends after entity interpolation, foot planting and the held-item transform. */
public final class HarpoonLine {
    private static final Map<Integer, Vec3> barrels = new HashMap<>();
    private static final Map<Integer, Vec3> handles = new HashMap<>();
    private static final Map<Integer, Vec3> supports = new HashMap<>();
    private static final Map<Integer, Vec3> chests = new HashMap<>();

    public record Drawn(Vec3 from, Vec3 to, int source, int target, double length, boolean taut) {}

    private static final Map<Integer, Drawn> drawn = new HashMap<>();

    private HarpoonLine() {}

    public static Drawn sample(Player owner) {
        return drawn.get(owner.getId());
    }

    private static Vec3 world(Vector3f p) {
        return Minecraft.getInstance()
                .gameRenderer
                .getMainCamera()
                .getPosition()
                .add(p.x, p.y, p.z);
    }

    public static void item(
            LivingEntity owner,
            ItemStack stack,
            ItemDisplayContext display,
            boolean left,
            PoseStack at) {
        if (!BuiltInRegistries.ITEM
                .getKey(stack.getItem())
                .toString()
                .equals("slop_weapons:harpoon")) return;
        var grip = ItemGrip.of(owner, stack, display, left);
        // WeaponBoxes turns model Y onto the item diagonal and model X onto
        // (-1,1). The metal stock grip is (-6,-2) and the barrel ends at (0,27.5).
        var across = grip.display().transformDirection(new Vector3f(-1, 1, 0)).normalize();
        var muzzle =
                new Vector3f(grip.grip())
                        .fma(grip.length(), grip.blade())
                        .fma(grip.length() * (6f / 29.5f), across);
        handles.put(
                owner.getId(),
                world(at.last().pose().transformPosition(new Vector3f(grip.grip()))));
        barrels.put(owner.getId(), world(at.last().pose().transformPosition(muzzle)));
    }

    public static void chest(LivingEntity body, HumanoidModel<?> model, PoseStack pose) {
        if (body instanceof Player p
                && io.github.virtuouz.slop.combat.client.pose.SwingPose.braced(p)) {
            boolean right = p.getMainArm() == net.minecraft.world.entity.HumanoidArm.RIGHT;
            var arm = right ? model.leftArm : model.rightArm;
            pose.pushPose();
            arm.translateAndRotate(pose);
            var palm =
                    io.github.virtuouz.slop.combat.client.pose.Bending.of(arm)
                            .move(new Vector3f(right ? 1 : -1, 9, 0))
                            .div(16);
            supports.put(p.getId(), world(pose.last().pose().transformPosition(palm)));
            pose.popPose();
        }
        if (!(body instanceof net.minecraft.world.entity.Mob)) return;
        // A close shot hits an already grounded, head-first body. Its shared death
        // frame normally turns the feet toward the shooter. Preserve the near end.
        if (body.hasAttached(io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks.FINISH)) {
            var shift = io.github.virtuouz.slop.combat.impl.weapon.BodyPose.sample(body, 0);
            if (shift.y < -75) {
                // The sync of the flat pose can lead deathTime by one client tick.
                if (body.deathTime == 0) pose.translate(0, 0, -.64 - shift.x);
                else pose.rotateAround(com.mojang.math.Axis.ZP.rotationDegrees(180), 0, .665f, 0);
            }
        }
        pose.pushPose();
        model.body.translateAndRotate(pose);
        chests.put(
                body.getId(),
                world(
                        pose.last()
                                .pose()
                                .transformPosition(
                                        io.github.virtuouz.slop.combat.client.pose.Bending.of(
                                                        model.body)
                                                .move(new Vector3f(0, 6, 0))
                                                .div(16))));
        pose.popPose();
    }

    // The winch has a sliding cross grip. It stays in the support palm between casts.
    static void start() {
        drawn.clear();
    }

    private static void brace(WorldRenderContext ctx, Player owner) {
        var eye = ctx.camera().getPosition();
        Vec3 grip = handles.get(owner.getId()), palm = supports.get(owner.getId());
        if (grip == null || palm == null || grip.distanceTo(palm) > .75) return;
        Vec3 a = grip.subtract(eye), b = palm.subtract(eye);
        Vec3 axis = b.subtract(a).normalize();
        Vec3 side =
                axis.cross(Math.abs(axis.y) < .95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                        .normalize();
        Vec3 up = side.cross(axis);
        var out = ctx.consumers().getBuffer(RenderType.lines());
        for (int i = 0; i < 12; i++) {
            double angle = i * Math.PI / 6;
            Vec3 d = side.scale(.032 * Math.cos(angle)).add(up.scale(.032 * Math.sin(angle)));
            Chains.line(
                    out,
                    ctx.matrixStack().last(),
                    a.add(d),
                    b.add(d),
                    i < 6 ? 0xff61432c : 0xffa48455);
        }
    }

    static void finish() {
        barrels.clear();
        chests.clear();
        handles.clear();
        supports.clear();
    }

    private static Vec3 anchor(Player player, int id, float partial, Vec3 fallback) {
        if (id == 0) return fallback;
        var body = player.level().getEntity(id);
        if (body == null) return fallback;
        return chests.getOrDefault(
                id, body.getPosition(partial).add(0, body.getBbHeight() * .58, 0));
    }

    static boolean render(
            WorldRenderContext ctx, Player owner, Cables.End end, float partial, Vec3 a, Vec3 b) {
        if (end.slot() == 0) brace(ctx, owner);
        var s = end.start();
        if (!s.taut() && !s.socket().equals("muzzle")) return false;
        boolean gun = s.socket().equals("muzzle");
        a = gun ? barrels.getOrDefault(owner.getId(), a) : anchor(owner, s.source(), partial, a);
        b = anchor(owner, s.target(), partial, b);
        double distance = a.distanceTo(b);
        double length = s.taut() ? distance : Math.hypot(distance, Math.min(.22, distance * .14));
        drawn.put(owner.getId(), new Drawn(a, b, s.source(), s.target(), length, s.taut()));
        var camera = ctx.camera().getPosition();
        a = a.subtract(camera);
        b = b.subtract(camera);
        Chains.span(ctx, a, b, length, 0, Vec3.ZERO);
        if (distance > .08) {
            bolt(ctx, b, a);
            if (!gun) bolt(ctx, a, b);
        }
        return true;
    }

    // A short steel shank with two swept flukes. Project far enough out of the torso to read.
    private static void bolt(WorldRenderContext ctx, Vec3 bite, Vec3 toward) {
        var axis = toward.subtract(bite).normalize();
        var u =
                axis.cross(Math.abs(axis.y) < .95 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0))
                        .normalize();
        var v = axis.cross(u);
        var out = ctx.consumers().getBuffer(RenderType.lines());
        var pose = ctx.matrixStack().last();
        double size = Math.min(1, bite.distanceTo(toward) * 1.25);
        for (Vec3 side : new Vec3[] {u, v, u.scale(-1), v.scale(-1)}) {
            var heel = bite.add(axis.scale(.42 * size)).add(side.scale(.033 * size));
            var barb = bite.add(axis.scale(.32 * size)).add(side.scale(.12 * size));
            Chains.line(out, pose, bite, heel, 0xfff6e1b0);
            Chains.line(out, pose, bite.add(axis.scale(.12 * size)), barb, 0xffdee8ea);
            Chains.line(out, pose, barb, heel, 0xff604636);
        }
    }
}
