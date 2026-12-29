package io.github.virtuouz.slop.bosses.client.move;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.bosses.client.move.MoveScene.Loose;
import io.github.virtuouz.slop.bosses.entity.Boss;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** The light of a boss's blade, from where it really was, and what it does to the floor. */
public final class MoveLight {
    /** The painter looks at so many moments of a tick. */
    private static final int FINE = 12;

    /** The light may be so many ticks old. */
    private static final int OLD = 7;

    /** The strands run from here to a weapon that no hand is on. */
    private static final String CLAW = "hand_left";

    /** So long what is on the floor takes to go away. */
    private static final float CLOSES = 30;

    private MoveLight() {}

    /**
     * @param pose at the boss's place
     */
    public static void draw(
            Boss boss, PoseStack pose, MultiBufferSource buffers, float partialTick) {
        BossMoves moves = BossMoves.of(boss);
        if (moves == null || moves.played().isEmpty()) {
            return;
        }
        double clock = BossMoves.clock(boss, partialTick);
        Vec3 origin = boss.getPosition(partialTick);
        for (Played one : moves.played()) {
            floor(boss, moves, one, pose, buffers, origin, clock);
        }
        blade(boss, moves, pose, buffers, origin, clock);
        for (Played one : moves.played()) {
            limbs(boss, moves, one, pose, buffers, origin, clock);
        }
    }

    // The claw and the like

    private static void limbs(
            Boss boss,
            BossMoves moves,
            Played one,
            PoseStack pose,
            MultiBufferSource buffers,
            Vec3 origin,
            double clock) {
        double tick = clock - one.start;
        float fading = fading(one, clock);
        for (MoveScene.Limb limb : one.scene.limbs()) {
            float tail = MoveScene.at(limb.rows(), 1, tick);
            float heat = MoveScene.at(limb.rows(), 2, tick) * fading;
            if (tick <= 0 || tail < 0.001F || heat < 0.01F) {
                continue;
            }
            List<ScytheLight.Moment> past = new ArrayList<>();
            float turned = MoveScene.at(limb.rows(), 3, tick);
            for (int i = 0; i <= OLD * FINE && tick - i / (double) FINE > 0; i++) {
                double then = clock - i / (double) FINE;
                float gone = MoveScene.at(limb.rows(), 3, then - one.start);
                past.add(moment(moves, pose, origin, moves.limb(one, limb, then), gone, then));
                if (turned - gone > 1.2F * tail) {
                    break;
                }
            }
            new ScytheLight(
                            buffers,
                            past.toArray(ScytheLight.Moment[]::new),
                            tail,
                            heat,
                            1,
                            day(boss),
                            limb.since(tick),
                            0.02F,
                            0,
                            0,
                            limb.edge())
                    .draw();
        }
    }

    private static Matrix4f stage(
            BossMoves moves, Played.Stand stand, PoseStack pose, Vec3 origin) {
        return new Matrix4f(pose.last().pose()).mul(stand.from(origin, moves.shape().units()));
    }

    // The floor

    private static void floor(
            Boss boss,
            BossMoves moves,
            Played one,
            PoseStack pose,
            MultiBufferSource buffers,
            Vec3 origin,
            double clock) {
        MoveScene scene = one.scene;
        if (scene.furrows().length + scene.stones().length + scene.breaks().length == 0) {
            return;
        }
        float now = (float) (clock - one.start);
        // What had not happened yet when it was broken off never does.
        float until = one.isOver() ? (float) (one.end - one.start) : Float.MAX_VALUE;
        Matrix4f stage = stage(moves, one.stand, pose, origin);
        for (float[][] line : scene.furrows()) {
            float left = left(now - line[0][2]);
            if (line[0][2] < now && line[0][2] < until && left > 0) {
                Ground ground = Ground.at(boss, moves, one, line[0][0], line[0][1]);
                if (ground != null) {
                    ScytheLight.furrow(
                            buffers, ground.picture, stage, line, now, 1, left, ground.light);
                }
            }
        }
        for (int i = 0; i < scene.stones().length; i++) {
            float[] stone = scene.stones()[i];
            float left = left(now - stone[2]);
            if (stone[2] < now && stone[2] < until && left > 0) {
                Ground ground = Ground.at(boss, moves, one, stone[0], stone[1]);
                if (ground != null) {
                    ScytheLight.stone(
                            buffers, ground.picture, stage, stone, i, now, left, ground.light);
                }
            }
        }
    }

    private static float left(float age) {
        return Mth.clamp(((float) BossMoves.LEFT - 50 - age) / CLOSES, 0, 1);
    }

    /** What the floor is made of somewhere, and how light it is there. */
    private record Ground(ResourceLocation picture, int light) {
        @Nullable
        static Ground at(Boss boss, BossMoves moves, Played one, float x, float z) {
            Vector3f way =
                    one.stand
                            .from(one.stand.at(), moves.shape().units())
                            .transformPosition(new Vector3f(x, 0, z));
            Vec3 at = one.stand.at().add(way.x, way.y, way.z);
            BlockPos under = BlockPos.containing(at.x, at.y - 0.1, at.z);
            BlockState state = boss.level().getBlockState(under);
            // Nothing breaks in the air.
            if (state.isAir() || state.getCollisionShape(boss.level(), under).isEmpty()) {
                return null;
            }
            ResourceLocation sprite =
                    Minecraft.getInstance()
                            .getBlockRenderer()
                            .getBlockModelShaper()
                            .getParticleIcon(state)
                            .contents()
                            .name();
            return new Ground(
                    sprite.withPath(path -> "textures/" + path + ".png"),
                    LevelRenderer.getLightColor(boss.level(), under.above()));
        }
    }

    // The blade

    private static void blade(
            Boss boss,
            BossMoves moves,
            PoseStack pose,
            MultiBufferSource buffers,
            Vec3 origin,
            double clock) {
        List<Played> played = moves.played();
        Played one = played.getLast();
        double tick = clock - one.start;
        Played before = played.size() < 2 ? null : played.get(played.size() - 2);
        float fading = fading(one, clock);
        float tail = one.scene.tail(tick) * fading;
        float heat = one.scene.heat(tick) * fading;
        float life = one.scene.loose(Loose.LIFE, tick);
        float since = life > 0 ? life : one.scene.since(tick);
        // What is still fading from the move before.
        if (before != null && tick < 8) {
            float left = 1 - BossMoves.smooth((tick - 2.4) / 5.6);
            double old = clock - before.start;
            tail = Math.max(tail, before.scene.tail(old) * left);
            heat = Math.max(heat, before.scene.heat(old) * left);
            if (since == 0) {
                since = before.scene.since(old);
            }
        }
        if (heat < 0.01F) {
            return;
        }
        Matrix4f stage = stage(moves, one.stand, pose, origin);
        float open = one.scene.loose(Loose.OPEN, tick);
        List<ScytheLight.Moment> past = past(moves, pose, origin, clock, Math.max(1.2F, open));
        if (past.size() < 2) {
            return;
        }
        ScytheLight.unwind(past, one.scene.loose(Loose.UNWINDS, tick));
        ScytheLight light =
                new ScytheLight(
                        buffers,
                        past.toArray(ScytheLight.Moment[]::new),
                        tail,
                        heat,
                        1,
                        day(boss),
                        since,
                        one.scene.gathered(tick),
                        open,
                        one.scene.loose(Loose.FRAYS, tick) * fading,
                        null);
        ScytheLight.Bite now = bite(moves, one, tick);
        float low = Mth.clamp(1.5F - height(moves, one, clock) / 64, 0, 1);
        light.floor(
                stage,
                MoveScene.at(one.scene.rows(), 5, tick),
                MoveScene.at(one.scene.rows(), 6, tick),
                now.way(),
                heat * low * (0.42F + 0.12F * Mth.sin((float) clock * 10.8F) * now.strength()));
        // Where it will come down.
        light.floor(
                stage,
                MoveScene.at(one.scene.rows(), 5, tick),
                MoveScene.at(one.scene.rows(), 6, tick),
                new Vector3f(0, 0, 1),
                0.8F * one.scene.loose(Loose.MARK, tick) * fading);
        for (MoveScene.Break broken : one.scene.breaks()) {
            float struck = (float) tick - broken.at();
            if (struck > 0 && struck < 24) {
                float x = broken.foot()[0];
                float z = broken.foot()[1];
                light.floor(
                        stage,
                        x,
                        z,
                        new Vector3f(0, 0, 1),
                        1.7F * broken.force() * (float) Math.exp(-struck * 0.8F));
                light.cracks(stage, x, z, struck, broken.force());
            }
        }
        light.grit(stage, i -> bite(moves, one, i / (double) FINE), (float) tick);
        light.draw();
        Vec3 claw = moves.joint(one, CLAW, clock).at().subtract(origin);
        light.strands(
                pose.last().pose(),
                claw.toVector3f(),
                (float) clock / 20,
                one.scene.loose(Loose.PULL, tick) * fading);
    }

    private static float fading(Played one, double clock) {
        return one.isOver() ? 1 - BossMoves.smooth((clock - one.end) / 5) : 1;
    }

    private static float height(BossMoves moves, Played one, double clock) {
        BossMoves.Held held = moves.weapon(clock);
        return held == null ? 0 : (float) (held.at().y - one.stand.at().y) * moves.shape().units();
    }

    /** By day added light soon goes white. */
    private static float day(Boss boss) {
        BlockPos at = BlockPos.containing(boss.getEyePosition());
        int sky = boss.level().getBrightness(LightLayer.SKY, at) - boss.level().getSkyDarken();
        int light = Math.max(sky, boss.level().getBrightness(LightLayer.BLOCK, at));
        return Mth.clamp((light - 8) / 7F, 0, 1);
    }

    private static ScytheLight.Bite bite(BossMoves moves, Played one, double tick) {
        MoveScene scene = one.scene;
        float strength = tick < 0 ? 0 : scene.bite(tick);
        boolean burst = false;
        for (MoveScene.Break broken : scene.breaks()) {
            burst |= tick > broken.at() - 0.4F && tick < broken.until();
        }
        return new ScytheLight.Bite(
                strength,
                MoveScene.at(scene.rows(), 5, tick),
                MoveScene.at(scene.rows(), 6, tick),
                strength > 0.05F ? way(moves, one, tick) : new Vector3f(0, 0, 1),
                burst);
    }

    private static Vector3f way(BossMoves moves, Played one, double tick) {
        Vector3f dragged =
                new Vector3f(
                        one.scene.loose(Loose.WAY_X, tick), 0, one.scene.loose(Loose.WAY_Z, tick));
        return dragged.lengthSquared() > 0.2F ? dragged.normalize() : moves.sweeps(one, tick);
    }

    /** From this moment backwards, for so many turns. */
    private static List<ScytheLight.Moment> past(
            BossMoves moves, PoseStack pose, Vec3 origin, double clock, float turns) {
        List<ScytheLight.Moment> past = new ArrayList<>();
        BossMoves.Held last = moves.weapon(clock);
        if (last == null) {
            return past;
        }
        float turned = moves.turned(clock);
        past.add(moment(moves, pose, origin, last, turned, clock));
        float gone = 0;
        double from = clock;
        while (from > clock - OLD - 1 && gone <= turns) {
            double time = (Math.ceil(from * FINE) - 1) / FINE;
            BossMoves.Held held = moves.weapon(time);
            if (held == null) {
                break;
            }
            // Drawn back or on the way into a move it turns too, which no file counts. Without that
            // the light would stay on its way as a sheet.
            float step = Math.max(moves.turned(from) - moves.turned(time), turn(last, held));
            // The faster it turns, the more places between two moments, so that it stays round.
            int parts = 1 + (int) (step * 110);
            for (int k = 1; k < parts; k++) {
                double between = from + (time - from) * k / parts;
                BossMoves.Held there = moves.weapon(between);
                if (there != null) {
                    float then = turned - gone - step * k / parts;
                    past.add(moment(moves, pose, origin, there, then, between));
                }
            }
            gone += step;
            past.add(moment(moves, pose, origin, held, turned - gone, time));
            last = held;
            from = time;
        }
        return past;
    }

    /** From one place to the other, as a share of a whole turn. */
    private static float turn(BossMoves.Held from, BossMoves.Held to) {
        float same = Math.min(1, Math.abs(from.turn().dot(to.turn())));
        return (float) (Math.acos(same) / Math.PI);
    }

    private static ScytheLight.Moment moment(
            BossMoves moves,
            PoseStack pose,
            Vec3 origin,
            BossMoves.Held held,
            float turned,
            double time) {
        Vec3 far = held.at().subtract(origin);
        Matrix4f place =
                new Matrix4f(pose.last().pose())
                        .translate((float) far.x, (float) far.y, (float) far.z)
                        .rotate(new Quaternionf(held.turn()))
                        .scale(1 / moves.shape().units());
        return new ScytheLight.Moment(place, turned, (float) time);
    }
}
