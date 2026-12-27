package io.github.virtuouz.slop.magic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.impl.cast.GroundAim;
import io.github.virtuouz.slop.magic.impl.data.Spell;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * Where a spell in the hand would act, as a line on the ground that follows the view. Only the
 * caster sees it, and only the server says where it really lands.
 */
final class AimPreview {
    private static final double HALF_WIDTH = 0.04;

    /** Off the ground, or the two would flicker. */
    private static final double ABOVE = 0.03;

    private static final double UNEVEN = 1.5;

    private final Tracer tracer;

    private AimPreview(Tracer tracer) {
        this.tracer = tracer;
    }

    static void register(Tracer tracer) {
        AimPreview preview = new AimPreview(tracer);
        WorldRenderEvents.AFTER_ENTITIES.register(preview::draw);
    }

    private void draw(WorldRenderContext context) {
        LocalPlayer player = Minecraft.getInstance().player;
        Tracer.Sign sign = tracer.sign();
        if (player == null || sign == null || tracer.phase() != Tracer.Phase.WAITING) {
            return;
        }
        Spell spell = sign.spell.spell();
        if (spell.aim().isEmpty()) {
            return;
        }
        float part = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Grown grown = spell.grown(Tracer.config().strength(sign.grade));
        Vec3 look = player.getViewVector(part);
        Vec3 place =
                GroundAim.find(
                        player,
                        player.getEyePosition(part),
                        look,
                        grown.of(Grows.RANGE, spell.aim().get()));
        Vec3 ahead = Cast.ahead(look, player.getViewYRot(part));
        VertexConsumer buffer = context.consumers().getBuffer(RenderType.debugQuads());
        for (SpellAction action : spell.actions()) {
            for (Shape shape : action.outline(place, ahead, grown)) {
                line(context, buffer, player, shape, 0xD0000000 | spell.color());
            }
        }
    }

    /** From each of the shape's points to the next, along the ground. */
    private static void line(
            WorldRenderContext context,
            VertexConsumer buffer,
            LocalPlayer player,
            Shape shape,
            int color) {
        List<Vec3> points = new ArrayList<>();
        shape.particles(
                RandomSource.create(0),
                (x, y, z, vx, vy, vz) ->
                        points.add(GroundAim.near(player, new Vec3(x, y, z), UNEVEN)));
        if (shape instanceof Shape.Arc arc && arc.sweep() >= Math.PI * 2 - 1.0E-6) {
            points.add(points.getFirst());
        }
        PoseStack.Pose pose = context.matrixStack().last();
        Vec3 eye = context.camera().getPosition().subtract(0, ABOVE, 0);
        for (int i = 1; i < points.size(); i++) {
            Vec3 from = points.get(i - 1).subtract(eye);
            Vec3 to = points.get(i).subtract(eye);
            Vec3 way = to.subtract(from).multiply(1, 0, 1);
            if (way.lengthSqr() < 1.0E-6) {
                continue;
            }
            way = way.normalize();
            Vec3 side = new Vec3(-way.z, 0, way.x).scale(HALF_WIDTH);
            corner(buffer, pose, from.subtract(side), color);
            corner(buffer, pose, to.subtract(side), color);
            corner(buffer, pose, to.add(side), color);
            corner(buffer, pose, from.add(side), color);
        }
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, int color) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z).setColor(color);
    }
}
