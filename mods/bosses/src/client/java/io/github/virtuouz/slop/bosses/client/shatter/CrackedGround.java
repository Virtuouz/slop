package io.github.virtuouz.slop.bosses.client.shatter;

import io.github.virtuouz.slop.bosses.client.beam.BeamTextures;
import io.github.virtuouz.slop.bosses.client.beam.Mesh;
import io.github.virtuouz.slop.bosses.shatter.Blow;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages;
import io.github.virtuouz.slop.bosses.shatter.BreakShape;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The warning on the ground: a hatch over all that will go, a border of light where the safe ground
 * begins, and cracks that run out from where the blow will fall and widen until it does.
 */
final class CrackedGround {
    private static final float[] HATCH = {1F, 0.16F, 0.62F};
    private static final float[] BORDER = {1F, 0.8F, 0.3F};
    private static final float[] DEEP = {0.45F, 0.12F, 0.9F};
    private static final float[] LIGHT = {0.93F, 0.8F, 1F};

    // Around the player: farther off the hatch is too fine to be seen anyway.
    private static final int REACH = 80;
    private static final int LOOK_AGAIN = 20;
    private static final double STEP = 1.5;
    // This long before the blow the first pieces are made.
    private static final int SOON = 80;

    private record Top(int x, int y, int z, double away, int borders) {}

    /** A bit of a crack, at the ground's height once it is known. */
    private record Crack(double x, double z, double toX, double toZ, double away, double wide) {}

    final ClientLevel level;
    private final BreakShape shape;
    private final Blow blow;
    private final int total;
    private int age;
    private int struck;

    private List<Top> tops = List.of();
    private Vec3 looked = Vec3.ZERO;
    private int lookIn;
    private final List<Crack> cracks = new ArrayList<>();
    private double farthest = 1;
    private double[] heights = new double[0];
    private final FallingGround falling;

    CrackedGround(ClientLevel level, BreakShape shape, BreakMessages.Warning message) {
        this.level = level;
        this.shape = shape;
        blow = shape.line(message.blow());
        total = message.total();
        set(message.age(), message.struck());
        crack();
        falling = new FallingGround(level, shape, message);
    }

    void set(int newAge, int newStruck) {
        age = newAge;
        struck = newStruck;
    }

    void tick(Vec3 player) {
        age++;
        if (struck >= 0) {
            struck++;
        }
        falling.tick(player, gone(0), total - age < SOON);
        if (lookIn-- <= 0 || player.distanceToSqr(looked) > 12 * 12) {
            lookIn = LOOK_AGAIN;
            looked = player;
            look();
        }
    }

    /** How far the wave has run from the blow, or -1 before it. */
    private double gone(float partial) {
        return struck < 0 ? -1 : (struck + partial) * shape.breakSpeed() / 20;
    }

    void over() {
        falling.over();
    }

    void close() {
        falling.close();
    }

    private int height(int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** The tops of the ground around the player that will go. */
    private void look() {
        List<Top> found = new ArrayList<>();
        int cx = (int) Math.floor(looked.x);
        int cz = (int) Math.floor(looked.z);
        for (int x = cx - REACH; x <= cx + REACH; x++) {
            for (int z = cz - REACH; z <= cz + REACH; z++) {
                int y = height(x, z);
                if (y <= level.getMinBuildHeight() || !shape.contains(x, y - 1, z)) {
                    continue;
                }
                int borders = 0;
                borders |= stays(x - 1, z) ? 1 : 0;
                borders |= stays(x + 1, z) ? 2 : 0;
                borders |= stays(x, z - 1) ? 4 : 0;
                borders |= stays(x, z + 1) ? 8 : 0;
                double away = blow.away(x + 0.5, z + 0.5);
                found.add(new Top(x, y, z, away, borders));
            }
        }
        tops = found;
        heights = new double[cracks.size()];
        for (int i = 0; i < heights.length; i++) {
            Crack crack = cracks.get(i);
            heights[i] =
                    height(
                            (int) Math.floor((crack.x + crack.toX) / 2),
                            (int) Math.floor((crack.z + crack.toZ) / 2));
        }
    }

    /** Whether there is ground beside that doesn't go. */
    private boolean stays(int x, int z) {
        int y = height(x, z);
        return y > level.getMinBuildHeight() && !shape.contains(x, y - 1, z);
    }

    // The cracks, the same for everyone.

    private record Tip(double x, double z, double way, double wide, double away) {}

    private void crack() {
        Random random = new Random(shape.id().hashCode());
        Deque<Tip> tips = new ArrayDeque<>();
        double half = blow.half().length();
        double line = Math.atan2(blow.half().z, blow.half().x);
        if (half == 0) {
            int first = 11;
            for (int i = 0; i < first; i++) {
                double way = Math.PI * 2 * (i + 0.6 * random.nextDouble()) / first;
                tips.add(new Tip(blow.at().x, blow.at().z, way, 0.55, 0));
            }
        } else {
            // One long crack where the arm will lie, and from it others to both sides.
            for (int side = -1; side <= 1; side += 2) {
                double way = side < 0 ? line + Math.PI : line;
                tips.add(new Tip(blow.at().x, blow.at().z, way, 1.1, 0));
            }
            for (double at = -half; at <= half; at += 5 + 5 * random.nextDouble()) {
                double side = random.nextBoolean() ? 1 : -1;
                double way = line + side * Math.PI / 2 + (random.nextDouble() - 0.5) * 0.9;
                Vec3 from = blow.at().add(blow.half().scale(at / half));
                tips.add(new Tip(from.x, from.z, way, 0.55, Math.abs(at) * 0.4));
            }
        }
        while (!tips.isEmpty() && cracks.size() < 6000) {
            Tip tip = tips.poll();
            double way = tip.way + (random.nextDouble() - 0.5) * 0.9;
            double x = tip.x + Math.cos(way) * STEP;
            double z = tip.z + Math.sin(way) * STEP;
            if (shape.contains(
                    (int) Math.floor(x), (int) Math.floor(blow.at().y) - 1, (int) Math.floor(z))) {
                double away = tip.away + STEP;
                cracks.add(new Crack(tip.x, tip.z, x, z, away, tip.wide));
                farthest = Math.max(farthest, away);
                // It keeps to its way as a whole, however it wavers.
                tips.add(new Tip(x, z, tip.way + (way - tip.way) * 0.25, tip.wide * 0.992, away));
                if (random.nextInt(9) == 0 && tip.wide > 0.12) {
                    double turn =
                            (random.nextBoolean() ? 1 : -1) * (0.5 + 0.6 * random.nextDouble());
                    tips.add(new Tip(x, z, tip.way + turn, tip.wide * 0.6, away));
                }
            }
        }
    }

    void draw(Mesh mesh, float partial, boolean soft) {
        double now = age + partial;
        double share = Math.clamp(now / total, 0, 1);
        double gone = gone(partial);
        double fade = Math.min(1, now / 15);
        // It breathes slowly, and a little faster toward the end.
        double breath = soft ? 0.85 : 0.8 + 0.2 * Math.sin(now * (0.12 + 0.1 * share));

        mesh.begin(BeamTextures.hatch(), false);
        int hatch = Mesh.color(HATCH, fade * breath * (0.16 + 0.2 * share));
        for (Top top : tops) {
            if (top.away > gone) {
                double y = top.y + 0.02;
                float u = Math.floorMod(top.x, 2) / 2F;
                float v = Math.floorMod(top.z, 2) / 2F;
                mesh.vertex(top.x, y, top.z, u, v, hatch);
                mesh.vertex(top.x, y, top.z + 1, u, v + 0.5F, hatch);
                mesh.vertex(top.x + 1, y, top.z + 1, u + 0.5F, v + 0.5F, hatch);
                mesh.vertex(top.x + 1, y, top.z, u + 0.5F, v, hatch);
            }
        }
        mesh.end();

        double reach = Math.min(1, share * 1.5) * farthest;
        mesh.begin(BeamTextures.plain(), false);
        cracks(mesh, reach, gone, 2.4, Mesh.color(DEEP, 0.8 * fade), share, 0.035);
        mesh.end();
        mesh.begin(BeamTextures.plain(), true);
        cracks(mesh, reach, gone, 1, Mesh.color(LIGHT, breath * (0.5 + 0.5 * share)), share, 0.045);
        for (Top top : tops) {
            if (top.borders != 0 && top.away > gone) {
                border(mesh, top, fade * breath);
            }
        }
        mesh.end();
    }

    private void cracks(
            Mesh mesh,
            double reach,
            double gone,
            double wider,
            int color,
            double share,
            double up) {
        for (int i = 0; i < Math.min(heights.length, cracks.size()); i++) {
            Crack crack = cracks.get(i);
            if (crack.away > reach
                    || heights[i] <= level.getMinBuildHeight()
                    || blow.away(crack.x, crack.z) <= gone) {
                continue;
            }
            double grown = Math.min(1, (reach - crack.away) / 20 + 0.2);
            double half = crack.wide * wider * grown * (0.2 + 0.4 * share) / 2;
            double dx = (crack.toX - crack.x) / STEP;
            double dz = (crack.toZ - crack.z) / STEP;
            double y = heights[i] + up;
            // A little longer than it is, so that no gap shows where it bends.
            double ax = crack.x - dx * half;
            double az = crack.z - dz * half;
            double bx = crack.toX + dx * half;
            double bz = crack.toZ + dz * half;
            mesh.vertex(ax - dz * half, y, az + dx * half, 0, 0, color);
            mesh.vertex(bx - dz * half, y, bz + dx * half, 0, 0, color);
            mesh.vertex(bx + dz * half, y, bz - dx * half, 0, 0, color);
            mesh.vertex(ax + dz * half, y, az - dx * half, 0, 0, color);
        }
    }

    /** A line on the ground and a low curtain of light above it, seen from afar. */
    private void border(Mesh mesh, Top top, double alpha) {
        for (int side = 0; side < 4; side++) {
            if ((top.borders & 1 << side) == 0) {
                continue;
            }
            double x0 = top.x + (side == 1 ? 1 : 0);
            double z0 = top.z + (side == 3 ? 1 : 0);
            double x1 = side < 2 ? x0 : x0 + 1;
            double z1 = side < 2 ? z0 + 1 : z0;
            double inX = side == 0 ? 0.22 : side == 1 ? -0.22 : 0;
            double inZ = side == 2 ? 0.22 : side == 3 ? -0.22 : 0;
            int line = Mesh.color(BORDER, 0.95 * alpha);
            double y = top.y + 0.05;
            mesh.vertex(x0, y, z0, 0, 0, line);
            mesh.vertex(x1, y, z1, 0, 0, line);
            mesh.vertex(x1 + inX, y, z1 + inZ, 0, 0, line);
            mesh.vertex(x0 + inX, y, z0 + inZ, 0, 0, line);
            int low = Mesh.color(BORDER, 0.35 * alpha);
            int none = Mesh.color(BORDER, 0);
            mesh.vertex(x0, y, z0, 0, 0, low);
            mesh.vertex(x1, y, z1, 0, 0, low);
            mesh.vertex(x1, y + 1.4, z1, 0, 0, none);
            mesh.vertex(x0, y + 1.4, z0, 0, 0, none);
        }
    }
}
