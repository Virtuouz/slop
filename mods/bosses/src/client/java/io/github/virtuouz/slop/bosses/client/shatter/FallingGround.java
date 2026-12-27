package io.github.virtuouz.slop.bosses.client.shatter;

import io.github.virtuouz.slop.bosses.shatter.Blow;
import io.github.virtuouz.slop.bosses.shatter.BreakMessages;
import io.github.virtuouz.slop.bosses.shatter.BreakShape;
import io.github.virtuouz.slop.bosses.shatter.Slabs;
import io.github.virtuouz.slop.bosses.shatter.Tower;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The ground of a part that falls apart: slabs that shear off, tip into the gap, turn, snap in two
 * and sink into the void, as the towers do. Only drawn. Each is made of what this game has there a
 * moment before, and starts when its blocks go here, so it never shows ground that isn't there, nor
 * hides ground that is.
 */
final class FallingGround {
    /** As many as are ever there at once, over all parts, with all particles. */
    static final int MOST = 700;

    private static final double NEAR = 48;
    private static final double MIDDLE = 100;
    // How far ahead of the wave they are made, and how long that may take in one tick.
    private static final double AHEAD = 24;
    private static final long NANOS = 3_000_000;
    // The blow throws up what is as near to it as this.
    private static final double THROWN = 14;
    private static final int LIFE = 120;
    private static final int SHRINKS = 20;
    private static final int SOME = 12;

    /**
     * One half of a slab, or all of it.
     *
     * @param center from the slab's own
     * @param turn how fast it turns by itself once it has snapped off, or 0
     */
    private record Shard(BlockMesh.Model model, Vector3f center, float turn) {}

    private static final class Slab {
        final ClientLevel level;
        final Vec3 center;
        final double reach;
        final double away;
        final List<Shard> shards = new ArrayList<>();
        // A few of its blocks, that tell when it goes and where dust comes from.
        final List<BlockPos> some = new ArrayList<>();
        final BlockState state;
        final boolean near;
        final Vec3 speed;
        final double gravity;
        final Vector3f axis;
        final Vector3f along;
        final float tips;
        final float rolls;
        final int snaps;
        // Not before its blocks are gone.
        int age = -1;

        Slab(
                ClientLevel level,
                Map<BlockPos, BlockState> blocks,
                Blow blow,
                double away,
                int layer,
                boolean near,
                Random random) {
            this.level = level;
            this.away = away;
            this.near = near;
            double x = 0;
            double y = 0;
            double z = 0;
            for (BlockPos pos : blocks.keySet()) {
                x += pos.getX() + 0.5;
                y += pos.getY() + 0.5;
                z += pos.getZ() + 0.5;
            }
            center = new Vec3(x, y, z).scale(1.0 / blocks.size());
            double far = 0;
            for (BlockPos pos : blocks.keySet()) {
                far = Math.max(far, pos.distToCenterSqr(center));
            }
            reach = Math.sqrt(far) + 1;
            List<BlockPos> all = new ArrayList<>(blocks.keySet());
            all.sort(Comparator.naturalOrder());
            for (int i = 0; i < SOME; i++) {
                some.add(all.get(random.nextInt(all.size())));
            }
            state = blocks.get(some.getFirst());
            Vec3 struck = blow.nearest(center.x, center.z);
            Vec3 out = new Vec3(center.x - struck.x, 0, center.z - struck.z);
            out = out.lengthSqr() < 0.25 ? new Vec3(1, 0, 0) : out.normalize();
            double thrown = Math.max(0, 1 - away / THROWN) / (1 + layer);
            // Into the gap that the wave leaves behind it, except where the blow throws them.
            Vec3 way = thrown > 0 ? out : out.scale(-1);
            // No two tip quite the same way.
            Vec3 tip = way.yRot((float) (random.nextDouble() - 0.5) * 1.6F);
            axis = new Vector3f((float) tip.z, 0, (float) -tip.x);
            along = new Vector3f((float) tip.x, 0, (float) tip.z);
            double heavy = Math.sqrt(Math.max(1, reach / 5));
            speed =
                    way.scale(0.03 + 0.07 * random.nextDouble() + 0.12 * thrown)
                            .add(
                                    -way.z * 0.05 * (random.nextDouble() - 0.5),
                                    thrown * (0.55 + 0.5 * random.nextDouble()) / heavy,
                                    way.x * 0.05 * (random.nextDouble() - 0.5));
            // What lies deeper goes ahead, or the upper ones would fall through it.
            gravity = 0.01 + 0.01 * random.nextDouble() + 0.004 * Math.min(layer, 4);
            tips = (float) ((0.03 + 0.06 * random.nextDouble()) / heavy);
            rolls = (float) ((random.nextDouble() - 0.5) * 0.07 / heavy);
            snaps = 8 + random.nextInt(22);

            if (near && blocks.size() >= 90 && random.nextInt(3) > 0) {
                Map<BlockPos, BlockState> one = new HashMap<>();
                Map<BlockPos, BlockState> other = new HashMap<>();
                double middle = (random.nextDouble() - 0.5) * 3;
                blocks.forEach((pos, block) -> {
                    // A jagged break, as in the towers.
                    int jag = Math.floorMod(pos.getX() * 7 + pos.getY() * 5 + pos.getZ() * 13, 3);
                    double side =
                            (pos.getX() + 0.5 - center.x) * -way.z
                                    + (pos.getZ() + 0.5 - center.z) * way.x;
                    (side + jag < middle + 1 ? one : other).put(pos, block);
                });
                float turn = (float) (0.02 + 0.04 * random.nextDouble());
                add(one, turn);
                add(other, -turn);
            } else {
                add(blocks, 0);
            }
        }

        private void add(Map<BlockPos, BlockState> blocks, float turn) {
            Vector3f own = new Vector3f();
            for (BlockPos pos : blocks.keySet()) {
                own.add(Vec3.atCenterOf(pos).subtract(center).toVector3f());
            }
            shards.add(
                    new Shard(
                            new BlockMesh.Model(new BlockMesh(level, blocks), center, false),
                            own.div(blocks.size()),
                            turn));
        }

        /** Whether its blocks have begun to go. */
        boolean isGone() {
            for (BlockPos pos : some) {
                if (level.getBlockState(pos).isAir()) {
                    return true;
                }
            }
            return false;
        }

        /** Slow at first, as heavy things begin to turn, and then evenly. */
        private static float turned(double t, double rate) {
            return (float) (rate * (t - 12 * (1 - Math.exp(-t / 12))));
        }

        Vec3 at(double t) {
            return center.add(speed.scale(t)).subtract(0, gravity / 2 * t * t, 0);
        }

        /** From where its center was. */
        Matrix4f place(double t, Shard shard) {
            Matrix4f place = new Matrix4f();
            place.translate(at(t).subtract(center).toVector3f());
            place.rotate(turned(t, tips), axis);
            place.rotate(turned(t, rolls), along);
            place.scale((float) Math.clamp((LIFE - t) / SHRINKS, 0, 1));
            if (shard.turn != 0 && t > snaps) {
                double since = t - snaps;
                Vector3f own = shard.center;
                place.translate(own);
                place.translate(new Vector3f(own).mul((float) Math.min(1.5, 0.012 * since)));
                place.rotate(turned(since, shard.turn), along);
                place.rotate(turned(since, shard.turn * 0.6F), axis);
                place.translate(-own.x, -own.y, -own.z);
            }
            return place;
        }

        void tick(int each) {
            if (age++ < 0) {
                loosen(near ? SOME : 4, each);
            } else if (age == snaps && shards.size() > 1) {
                loosen(SOME / 2, each);
            } else if (near && age < 40 && age % 4 == 0) {
                dust(some.get(age / 4 % some.size()), 1);
            }
        }

        private void loosen(int most, int each) {
            for (int i = 0; i < most; i += each) {
                BlockPos from = some.get((i + age + 1) % some.size());
                dust(from, near ? 4 : 2);
                if (i % 3 == 0) {
                    Vec3 now = Vec3.atCenterOf(from).add(at(age).subtract(center));
                    FlyingBlocks.loose(level, now, state, speed);
                }
            }
        }

        private void dust(BlockPos from, int count) {
            Vec3 now = Vec3.atLowerCornerOf(from).add(at(age).subtract(center));
            for (int i = 0; i < count; i++) {
                level.addParticle(
                        i == 1
                                ? ParticleTypes.POOF
                                : new BlockParticleOption(ParticleTypes.BLOCK, state),
                        true,
                        now.x + level.random.nextDouble(),
                        now.y + 1,
                        now.z + level.random.nextDouble(),
                        0,
                        0.1,
                        0);
            }
        }

        void close() {
            shards.forEach(shard -> shard.model.close());
        }
    }

    // They go on falling when the part is over.
    private static final List<Slab> FALLING = new ArrayList<>();
    // Those that still wait for their blocks to go when nothing more is heard of the part.
    private static final List<Slab> LAST = new ArrayList<>();
    private static final int LINGERS = 10;

    private final ClientLevel level;
    private final BreakShape shape;
    private final Blow blow;
    private final List<Tower> towers;
    private final List<Slabs.Slab> plan;
    private final Slabs slabs;
    private final BitSet done = new BitSet();
    private final List<Slab> waiting = new ArrayList<>();
    private int next;

    FallingGround(ClientLevel level, BreakShape shape, BreakMessages.Warning message) {
        this.level = level;
        this.shape = shape;
        blow = shape.line(message.blow());
        towers = message.towers();
        slabs = new Slabs(shape, blow);
        plan = slabs.all();
    }

    static void clear() {
        LAST.forEach(Slab::close);
        LAST.clear();
        FALLING.forEach(Slab::close);
        FALLING.clear();
    }

    /** Nothing more is known of it. The last blocks may still be on their way. */
    void over() {
        waiting.forEach(slab -> slab.age = -LINGERS);
        LAST.addAll(waiting);
        waiting.clear();
    }

    void close() {
        waiting.forEach(Slab::close);
        waiting.clear();
    }

    /**
     * @param gone how far the wave has run, or less than 0 before the blow
     * @param soon whether it is time to make the first
     */
    void tick(Vec3 player, double gone, boolean soon) {
        waiting.removeIf(slab -> {
            boolean falls = slab.away <= gone + 1 && slab.isGone();
            if (falls) {
                FALLING.add(slab);
            }
            return falls;
        });
        if (!soon && gone < 0) {
            return;
        }
        long until = System.nanoTime() + NANOS;
        List<Slabs.Slab> now = new ArrayList<>();
        for (int i = next;
                i < plan.size() && plan.get(i).away() <= Math.max(0, gone) + AHEAD;
                i++) {
            // The wave doesn't wait: what isn't made in time goes without a slab.
            if (plan.get(i).away() <= gone) {
                done.set(i);
            } else if (!done.get(i)) {
                now.add(plan.get(i));
            }
        }
        // If there are too many, those that are seen least are left out.
        now.sort(Comparator.comparingDouble(slab -> distance(slab, player)));
        for (Slabs.Slab slab : now) {
            int room = MOST / FlyingBlocks.each() - count(waiting) - count(FALLING);
            if (room <= 0 || System.nanoTime() > until) {
                break;
            }
            make(slab, distance(slab, player), room);
            done.set(slab.number());
        }
        next = done.nextClearBit(next);
    }

    private static int count(List<Slab> slabs) {
        int count = 0;
        for (Slab slab : slabs) {
            count += slab.shards.size();
        }
        return count;
    }

    private static double distance(Slabs.Slab slab, Vec3 player) {
        Slabs.Square square = slab.squares().getFirst();
        return Math.hypot(square.x() + 2 - player.x, square.z() + 2 - player.z);
    }

    /** Several, one below the other: thin ones near the player, and thick ones far away. */
    private void make(Slabs.Slab slab, double distance, int room) {
        Random random = new Random(slab.number() * 7919L + 13);
        boolean near = distance < NEAR;
        int thick =
                near
                        ? 8 + random.nextInt(7)
                        : distance < MIDDLE ? 16 + random.nextInt(10) : 28 + random.nextInt(12);
        List<Map<BlockPos, BlockState>> layers = layers(slab, thick);
        for (int i = 0; i < layers.size() && room > 0; i++) {
            Map<BlockPos, BlockState> blocks = layers.get(i);
            if (blocks.isEmpty()) {
                continue;
            }
            Slab made = new Slab(level, blocks, blow, slab.away(), i, near, random);
            waiting.add(made);
            room -= made.shards.size();
        }
    }

    private List<Map<BlockPos, BlockState>> layers(Slabs.Slab slab, int thick) {
        int minX = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Slabs.Square square : slab.squares()) {
            // Its rough sides reach a little into the squares beside it.
            minX = Math.min(minX, square.x() - 2);
            minZ = Math.min(minZ, square.z() - 2);
            maxX = Math.max(maxX, square.x() + 5);
            maxZ = Math.max(maxZ, square.z() + 5);
        }
        int top = level.getMinBuildHeight();
        for (Slabs.Square square : slab.squares()) {
            top = Math.max(top, height(square.x() + 2, square.z() + 2) + 1);
        }
        List<Map<BlockPos, BlockState>> layers = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int rough = Slabs.hash(x >> 1, slab.number(), z >> 1) % 4;
                for (int y = height(x, z) + 1; y >= level.getMinBuildHeight(); y--) {
                    BlockState state = level.getBlockState(pos.set(x, y, z));
                    if (state.isAir() || slabs.of(x, y, z) != slab || !goes(x, y, z)) {
                        continue;
                    }
                    int layer = Math.max(0, top - y + rough) / thick;
                    while (layers.size() <= layer) {
                        layers.add(new HashMap<>());
                    }
                    layers.get(layer).put(pos.immutable(), state);
                }
            }
        }
        // Nothing thin at the bottom.
        if (layers.size() > 1 && layers.getLast().size() < 40) {
            Map<BlockPos, BlockState> last = layers.removeLast();
            layers.getLast().putAll(last);
        }
        return layers;
    }

    private int height(int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
    }

    /** The towers stay for a while. */
    private boolean goes(int x, int y, int z) {
        for (Tower tower : towers) {
            if (tower.has(x, y, z)) {
                return false;
            }
        }
        return shape.contains(x, y, z);
    }

    static void tick(Minecraft game) {
        LAST.removeIf(slab -> {
            boolean falls = slab.level == game.level && slab.isGone();
            if (falls) {
                slab.age = -1;
                FALLING.add(slab);
            } else if (++slab.age == 0) {
                slab.close();
            }
            return falls || slab.age == 0;
        });
        int each = FlyingBlocks.each();
        FALLING.removeIf(slab -> {
            slab.tick(each);
            boolean over = slab.age >= LIFE || slab.level != game.level;
            if (over) {
                slab.close();
            }
            return over;
        });
    }

    static void render(WorldRenderContext context) {
        if (FALLING.isEmpty()) {
            return;
        }
        float partial = context.tickCounter().getGameTimeDeltaPartialTick(true);
        Vec3 camera = context.camera().getPosition();
        BlockMesh.Drawing drawing = new BlockMesh.Drawing(context);
        for (Slab slab : FALLING) {
            double t = Math.max(0, slab.age + partial);
            if (slab.level == context.world() && seen(context, slab, t)) {
                Vec3 at = slab.center.subtract(camera);
                for (Shard shard : slab.shards) {
                    drawing.draw(shard.model, at, slab.place(t, shard));
                }
            }
        }
        drawing.end();
    }

    private static boolean seen(WorldRenderContext context, Slab slab, double t) {
        Vec3 at = slab.at(t);
        // Halves drift apart.
        double reach = slab.reach * 2.5;
        return context.frustum() == null
                || context.frustum().isVisible(new AABB(at, at).inflate(reach));
    }
}
