package io.github.virtuouz.slop.graves.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.graves.SlopGraves;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Draws the flames of graves, each as two flat pictures: the flame and the soot under it. */
final class FlameRenderer {
    // The game's own way to draw flat, bright, see-through pictures in the world, in fog and behind
    // walls too. It
    // covers what is behind it, so that water there isn't drawn over it.
    private static final RenderType FLAME =
            RenderType.text(SlopGraves.id("textures/grave/flame.png"));
    private static final RenderType SOOT =
            RenderType.text(SlopGraves.id("textures/grave/soot.png"));

    /** A little darker than its picture, as in the films it was chosen from. */
    private static final int FLAME_COLOR = 0xFFBCBCBC;

    private static final int SOOT_COLOR = -1;
    private static final double FAR = 128;
    private static final float WIDTH = 2;
    private static final float HEIGHT = 4;

    /** Looks at the ground again after so many ticks. */
    private static final int GROUND_EVERY = 10;

    private record Flame(UUID grave, Vec3 pos, Picture picture, double ticks) {}

    private record Ground(Vec3 pos, long at, List<SootGround.Patch> patches) {}

    private static final Map<UUID, Ground> GROUNDS = new HashMap<>();

    private FlameRenderer() {}

    static void draw(WorldRenderContext context) {
        if (SeenGraves.standing().isEmpty() && SeenGraves.endings().isEmpty()) {
            GROUNDS.clear();
            return;
        }
        Set<UUID> drawn = new HashSet<>();
        float part = context.tickCounter().getGameTimeDeltaPartialTick(true);
        double now = SeenGraves.ticks() + part;
        for (SeenGraves.Ending one : SeenGraves.endings()) {
            var told = one.told();
            Picture picture = told.saved() ? Picture.SAVED : Picture.POP;
            Vec3 pos = new Vec3(told.x(), told.y(), told.z());
            draw(context, new Flame(told.grave(), pos, picture, now - one.at()));
            drawn.add(told.grave());
        }
        long time = context.world().getGameTime();
        for (SeenGraves.Seen one : SeenGraves.standing()) {
            UUID grave = one.told().grave();
            Entity entity = context.world().getEntity(one.told().entity());
            if (entity != null && drawn.add(grave)) {
                // Each at its own time, or many of them move as one.
                double own = now + (grave.hashCode() & 1023);
                Picture picture = Picture.standing(one.left(time));
                draw(context, new Flame(grave, entity.position(), picture, own));
            }
        }
        GROUNDS.keySet().retainAll(drawn);
    }

    private static void draw(WorldRenderContext context, Flame flame) {
        Vec3 camera = context.camera().getPosition();
        AABB box = AABB.ofSize(flame.pos.add(0, HEIGHT / 2, 0), 2.5, HEIGHT + 1.5, 2.5);
        if (!camera.closerThan(flame.pos, FAR)
                || context.frustum() != null && !context.frustum().isVisible(box)) {
            return;
        }
        soot(context, flame, camera);
        int frame = flame.picture.frame(flame.ticks);
        if (frame < 0) {
            return;
        }
        // Turned to the viewer, but always upright.
        double yaw = Math.toRadians(context.camera().getYRot());
        float x = (float) (-Math.cos(yaw) * WIDTH / 2);
        float z = (float) (-Math.sin(yaw) * WIDTH / 2);
        Vec3 at = flame.pos.subtract(camera);
        float u = frame % Picture.COLUMNS / (float) Picture.COLUMNS;
        float v = (flame.picture.row + frame / Picture.COLUMNS) / (float) Picture.ROWS;
        float right = u + 1F / Picture.COLUMNS;
        float low = v + 1F / Picture.ROWS;
        PoseStack.Pose pose = context.matrixStack().last();
        VertexConsumer buffer = context.consumers().getBuffer(FLAME);
        corner(buffer, pose, at.add(-x, 0, -z), u, low, FLAME_COLOR);
        corner(buffer, pose, at.add(x, 0, z), right, low, FLAME_COLOR);
        corner(buffer, pose, at.add(x, HEIGHT, z), right, v, FLAME_COLOR);
        corner(buffer, pose, at.add(-x, HEIGHT, -z), u, v, FLAME_COLOR);
    }

    private static void soot(WorldRenderContext context, Flame flame, Vec3 camera) {
        int frame = flame.picture.sootFrame(flame.ticks);
        if (frame < 0) {
            return;
        }
        long now = SeenGraves.ticks();
        Ground ground = GROUNDS.get(flame.grave);
        if (ground == null || !ground.pos.equals(flame.pos) || now - ground.at >= GROUND_EVERY) {
            ground = new Ground(flame.pos, now, SootGround.under(context.world(), flame.pos));
            GROUNDS.put(flame.grave, ground);
        }
        PoseStack.Pose pose = context.matrixStack().last();
        VertexConsumer buffer = context.consumers().getBuffer(SOOT);
        Vec3 corner = flame.pos.subtract(SootGround.SIZE / 2, 0, SootGround.SIZE / 2);
        int row = flame.picture.soot.row;
        for (SootGround.Patch one : ground.patches) {
            Vec3 from = new Vec3(one.x(), one.y(), one.z()).subtract(camera);
            Vec3 to = from.add(one.wide(), 0, one.deep());
            float u = across((one.x() - corner.x) / SootGround.SIZE, frame, Picture.COLUMNS);
            float right =
                    across(
                            (one.x() + one.wide() - corner.x) / SootGround.SIZE,
                            frame,
                            Picture.COLUMNS);
            float v = across((one.z() - corner.z) / SootGround.SIZE, row, 3);
            float low = across((one.z() + one.deep() - corner.z) / SootGround.SIZE, row, 3);
            corner(buffer, pose, from, u, v, SOOT_COLOR);
            corner(buffer, pose, new Vec3(from.x, from.y, to.z), u, low, SOOT_COLOR);
            corner(buffer, pose, to, right, low, SOOT_COLOR);
            corner(buffer, pose, new Vec3(to.x, from.y, from.z), right, v, SOOT_COLOR);
        }
    }

    private static float across(double part, int cell, int cells) {
        return (float) ((cell + part) / cells);
    }

    private static void corner(
            VertexConsumer buffer, PoseStack.Pose pose, Vec3 at, float u, float v, int color) {
        buffer.addVertex(pose, (float) at.x, (float) at.y, (float) at.z)
                .setColor(color)
                .setUv(u, v)
                .setLight(LightTexture.FULL_BRIGHT);
    }
}
