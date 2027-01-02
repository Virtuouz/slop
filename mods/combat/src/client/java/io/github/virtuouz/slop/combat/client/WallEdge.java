package io.github.virtuouz.slop.combat.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Blocks;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class WallEdge {
    private WallEdge() {}

    private static final java.util.Map<net.minecraft.world.entity.Entity, Integer> impacts =
            new java.util.WeakHashMap<>();

    public static void impact(net.minecraft.world.entity.Entity actor) {
        impacts.put(actor, actor.tickCount);
    }

    private record Scar(Vec3 from, Vec3 to, int at) {}

    private record Glide(Vec3 boot, int start, java.util.ArrayDeque<Scar> marks) {}

    private static final java.util.Map<net.minecraft.world.entity.Entity, Glide> slides =
            new java.util.WeakHashMap<>();

    public static void ram(net.minecraft.world.entity.Entity actor, Vec3 boot) {
        slides.put(actor, new Glide(boot, actor.tickCount, new java.util.ArrayDeque<>()));
    }

    static void score(net.minecraft.world.entity.Entity actor, Vec3 from, Vec3 to) {
        var glide = slides.get(actor);
        if (glide == null || actor.tickCount - glide.start > 40 || from.distanceToSqr(to) < .001)
            return;
        var offset = glide.boot.yRot((float) -Math.toRadians(actor.getYRot())).multiply(1, 0, 1);
        var end = to.add(offset);
        var floor =
                actor.level()
                        .getBlockState(net.minecraft.core.BlockPos.containing(end.add(0, -.05, 0)));
        if (floor.isAir()) return;
        glide.marks.add(new Scar(from.add(offset), end, actor.tickCount));
        actor.level()
                .addParticle(
                        new net.minecraft.core.particles.BlockParticleOption(
                                net.minecraft.core.particles.ParticleTypes.BLOCK, floor),
                        end.x,
                        end.y + .03,
                        end.z,
                        0,
                        .04,
                        0);
    }

    static void draw(WorldRenderContext context) {
        float t = context.tickCounter().getGameTimeDeltaPartialTick(true);
        for (var player : context.world().players()) {
            var glide = slides.get(player);
            if (glide != null) {
                glide.marks.removeIf(mark -> player.tickCount - mark.at > 14);
                for (var mark : glide.marks) {
                    var along = mark.to.subtract(mark.from);
                    var cross = new Vec3(along.z, 0, -along.x).normalize().scale(.07);
                    fill(
                            context.consumers().getBuffer(RenderType.debugQuads()),
                            context.matrixStack().last().pose(),
                            mark.from.subtract(context.camera().getPosition()).add(0, .012, 0),
                            along,
                            cross,
                            29,
                            24,
                            21,
                            (int) (9 * (15 - player.tickCount + mark.at - t)));
                }
                if (player.tickCount - glide.start > 55) slides.remove(player);
            }
            var speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed == null
                    || speed.getModifier(Blocks.SLOW) == null
                    || speed.getModifier(Blocks.SLOW).amount() != -1
                    || !player.isBlocking()) continue;
            var face = StepWay.FORWARD.in(player.getYRot());
            var side = StepWay.LEFT.in(player.getYRot());
            var center =
                    player.getPosition(t)
                            .add(face.scale(.55))
                            .subtract(context.camera().getPosition());
            var a = center.add(side.scale(1.5));
            var b = center.subtract(side.scale(1.5));
            var across = side.scale(-3);
            var up = new Vec3(0, 2.5, 0);
            var pose = context.matrixStack().last().pose();
            var out = context.consumers().getBuffer(RenderType.debugQuads());
            float age = player.tickCount - impacts.getOrDefault(player, -100) + t;
            float pulse = Math.max(0, 1 - age / 7);
            fill(out, pose, a, across, up, 11, 30, 52, 89);
            fill(out, pose, a, across, up.scale(.11), 6, 19, 35, 157);
            fill(out, pose, a.add(0, .025, 0), across, face.scale(-.16), 137, 212, 243, 230);
            if (pulse > 0) {
                var band = new Vec3(0, .065, 0);
                for (int sign : new int[] {-1, 1})
                    fill(
                            out,
                            pose,
                            a.add(0, 1.2 + sign * (1 - pulse) * 1.15, 0),
                            across,
                            band,
                            151,
                            229,
                            255,
                            (int) (210 * pulse));
            }
            var lip = new Vec3(0, .045, 0);
            quad(out, pose, a, across, lip);
            quad(out, pose, a.add(up).subtract(lip), across, lip);
            quad(out, pose, a, up, side.scale(-.045));
            quad(out, pose, b, up, side.scale(.045));
        }
    }

    private static void quad(VertexConsumer out, Matrix4f pose, Vec3 origin, Vec3 u, Vec3 v) {
        fill(out, pose, origin, u, v, 199, 239, 255, 210);
    }

    private static void fill(
            VertexConsumer out,
            Matrix4f pose,
            Vec3 origin,
            Vec3 u,
            Vec3 v,
            int red,
            int green,
            int blue,
            int alpha) {
        for (var p : java.util.List.of(origin, origin.add(u), origin.add(u).add(v), origin.add(v)))
            out.addVertex(pose, (float) p.x, (float) p.y, (float) p.z)
                    .setColor(red, green, blue, alpha);
    }
}
