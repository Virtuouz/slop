package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A miniboss without room where it appears tears it open: the blocks in its body go, with a ragged
 * edge around them, without dropping anything. The floor under it stays.
 */
public final class Breakthrough {
    /** What packs want kept, on top of block entities and whatever resists blasts too well. */
    public static final TagKey<Block> PROOF =
            TagKey.create(Registries.BLOCK, SlopMobAffixes.id("boss_spawn_proof"));

    // How far it moves to get out from around what it may not break.
    private static final int ASIDE = 6;
    private static final double MARGIN = 0.5;
    private static final double RAGGED = 1.5;
    private static final long BUDGET_NANOS = 5_000_000;
    // 4 reaches 64 blocks.
    private static final float LOUD = 4;

    /**
     * How one mob family breaks out.
     *
     * @param rim turns some of the blocks around the opening into this, or null
     * @param litter is left standing at the edges, or null
     * @param mist what hangs in the opening
     * @param cry heard over the breaking, or null for one that makes no sound at all
     */
    private record Style(
            @Nullable Block rim,
            @Nullable Block litter,
            ParticleOptions mist,
            @Nullable SoundEvent cry) {}

    private static final Style PLAIN =
            new Style(null, null, ParticleTypes.POOF, SoundEvents.RAVAGER_ROAR);

    private static final Map<EntityType<?>, Style> STYLES =
            Map.of(
                    // Burnt black.
                    EntityType.CREEPER,
                    new Style(
                            Blocks.BLACKSTONE,
                            null,
                            ParticleTypes.LARGE_SMOKE,
                            SoundEvents.BLAZE_SHOOT),
                    // Earth thrown up, and gravestones with it.
                    EntityType.ZOMBIE,
                    new Style(
                            Blocks.COARSE_DIRT,
                            Blocks.MOSSY_COBBLESTONE_WALL,
                            ParticleTypes.SOUL,
                            SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR),
                    // Up through the ground.
                    EntityType.SKELETON,
                    new Style(
                            Blocks.ROOTED_DIRT,
                            Blocks.BONE_BLOCK,
                            ParticleTypes.WHITE_ASH,
                            SoundEvents.SKELETON_HORSE_DEATH),
                    // Torn, with webs left behind.
                    EntityType.SPIDER,
                    new Style(
                            null, Blocks.COBWEB, ParticleTypes.WHITE_ASH, SoundEvents.SPIDER_HURT),
                    // Taken, without a sound.
                    EntityType.ENDERMAN,
                    new Style(null, null, ParticleTypes.REVERSE_PORTAL, null),
                    // Rotted away.
                    EntityType.WITCH,
                    new Style(
                            Blocks.MOSS_BLOCK,
                            null,
                            ParticleTypes.SPORE_BLOSSOM_AIR,
                            SoundEvents.WITCH_CELEBRATE),
                    // Blown outward in a ring.
                    EntityType.EVOKER,
                    new Style(
                            null, null, ParticleTypes.ENCHANT, SoundEvents.EVOKER_PREPARE_WOLOLO));

    private Breakthrough() {}

    /** Whether minibosses may break blocks to appear here. */
    public static boolean allowed(ServerLevel level) {
        return SlopMobAffixes.CONFIG.get().sizes().breakBlocksToSpawn()
                && level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    /** Whether something that may not be broken is in the body. */
    public static boolean shielded(ServerLevel level, AABB body) {
        for (BlockPos pos : cells(body)) {
            BlockState state = level.getBlockState(pos);
            if (inTheWay(level, pos, state, body) && proof(level, pos, state)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Where the mob can appear with this body: where it is, or if something that must stay is in
     * the way, a few blocks aside on solid ground. Null if nowhere.
     */
    @Nullable
    public static Vec3 spot(ServerLevel level, Mob mob, AABB body) {
        if (!shielded(level, body)) {
            return mob.position();
        }
        List<BlockPos> offsets = new ArrayList<>();
        for (BlockPos offset : BlockPos.betweenClosed(-ASIDE, -2, -ASIDE, ASIDE, 2, ASIDE)) {
            offsets.add(offset.immutable());
        }
        offsets.sort(Comparator.comparingDouble(offset -> offset.distSqr(BlockPos.ZERO)));
        for (BlockPos offset : offsets) {
            Vec3 way = Vec3.atLowerCornerOf(offset);
            AABB there = body.move(way);
            Vec3 spot = mob.position().add(way);
            BlockPos floor = BlockPos.containing(spot.x, spot.y - 0.5, spot.z);
            if (loaded(level, there)
                    && level.getBlockState(floor).isFaceSturdy(level, floor, Direction.UP)
                    && !shielded(level, there)) {
                return spot;
            }
        }
        return null;
    }

    /** Tears open whatever is in the body of a mob that already has its size. */
    public static void open(ServerLevel level, Mob mob) {
        AABB body = mob.getBoundingBox();
        List<BlockPos> inside = new ArrayList<>();
        for (BlockPos pos : cells(body)) {
            if (inTheWay(level, pos, level.getBlockState(pos), body)) {
                inside.add(pos.immutable());
            }
        }
        if (inside.isEmpty()) {
            return;
        }
        // From the head down, so that it can breathe at once.
        inside.sort(Comparator.comparingInt((BlockPos pos) -> pos.getY()).reversed());
        Set<BlockPos> doomed = new LinkedHashSet<>(inside);
        // Or it would trample them a moment later, which drops them.
        for (BlockPos pos : cells(body)) {
            if (Giants.gives(level.getBlockState(pos))) {
                doomed.add(pos.immutable());
            }
        }
        RandomSource random = mob.getRandom();
        AABB close = grown(body, MARGIN);
        AABB ragged = grown(body, RAGGED);
        for (BlockPos pos : cells(ragged)) {
            double chance = close.intersects(new AABB(pos)) ? 0.8 : 0.2;
            if (!doomed.contains(pos)
                    && random.nextDouble() < chance
                    && loaded(level, new AABB(pos))
                    && inTheWay(level, pos, level.getBlockState(pos), ragged)) {
                doomed.add(pos.immutable());
            }
        }
        Style style = STYLES.getOrDefault(mob.getType(), PLAIN);
        Vec3 middle = body.getCenter();
        BlockState chief = level.getBlockState(inside.getFirst());
        announce(level, middle, style, chief, body);
        new Opening(level, new ArrayDeque<>(doomed), style, body, random).dig();
    }

    /** As wide again by this much on every side and above. Never lower: the floor stays. */
    private static AABB grown(AABB body, double by) {
        return new AABB(
                body.minX - by,
                body.minY,
                body.minZ - by,
                body.maxX + by,
                body.maxY + by,
                body.maxZ + by);
    }

    /** The blocks that reach into a box from above its floor. */
    private static Iterable<BlockPos> cells(AABB box) {
        return BlockPos.betweenClosed(
                Mth.floor(box.minX + 0.001),
                Mth.ceil(box.minY - 0.01),
                Mth.floor(box.minZ + 0.001),
                Mth.floor(box.maxX - 0.001),
                Mth.floor(box.maxY - 0.001),
                Mth.floor(box.maxZ - 0.001));
    }

    private static boolean inTheWay(ServerLevel level, BlockPos pos, BlockState state, AABB box) {
        if (state.isAir()) {
            return false;
        }
        if (state.is(Blocks.COBWEB)) {
            return true;
        }
        var shape = state.getCollisionShape(level, pos);
        return !shape.isEmpty() && shape.bounds().move(pos).intersects(box);
    }

    private static boolean proof(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.hasBlockEntity()
                || state.getDestroySpeed(level, pos) < 0
                || state.getBlock().getExplosionResistance()
                        >= SlopMobAffixes.CONFIG.get().sizes().blastResistanceLimit()
                || state.is(PROOF)) {
            return true;
        }
        // A sign or a banner would fall off what holds it.
        for (Direction side : Direction.values()) {
            BlockState next = level.getBlockState(pos.relative(side));
            if (next.is(BlockTags.ALL_SIGNS) || next.is(BlockTags.BANNERS)) {
                return true;
            }
        }
        return false;
    }

    private static boolean loaded(ServerLevel level, AABB box) {
        for (int x = chunk(box.minX); x <= chunk(box.maxX); x++) {
            for (int z = chunk(box.minZ); z <= chunk(box.maxZ); z++) {
                if (level.getChunkSource().getChunkNow(x, z) == null) {
                    return false;
                }
            }
        }
        return true;
    }

    private static int chunk(double coordinate) {
        return SectionPos.blockToSectionCoord(coordinate);
    }

    /** The crack, heard far off, the rumble that follows, and the dust that settles. */
    private static void announce(
            ServerLevel level, Vec3 middle, Style style, BlockState chief, AABB body) {
        if (style.cry != null) {
            Fx.sound(level, middle, SoundEvents.GENERIC_EXPLODE.value(), LOUD, 0.5);
            Fx.sound(level, middle, style.cry, LOUD, 0.6);
            for (int i = 1; i <= 4; i++) {
                double pitch = 0.5 + 0.05 * i;
                Delayed.run(
                        level,
                        i * 4,
                        () -> Fx.sound(level, middle, SoundEvents.RAVAGER_STEP, LOUD / 2, pitch));
            }
        }
        double wide = body.getXsize() / 2;
        double high = body.getYsize() / 3;
        ParticleOptions dust = new BlockParticleOption(ParticleTypes.FALLING_DUST, chief);
        for (int i = 0; i < 10; i++) {
            Delayed.run(
                    level,
                    i * 4,
                    () -> {
                        Fx.particles(
                                level,
                                style.mist,
                                middle.x,
                                middle.y,
                                middle.z,
                                20,
                                wide,
                                high,
                                wide,
                                0.02);
                        if (style.cry != null) {
                            Fx.particles(
                                    level, dust, middle.x, middle.y, middle.z, 15, wide, high, wide,
                                    0);
                        }
                    });
        }
    }

    /** One opening being made, over more than one tick if it is large. */
    private static final class Opening {
        private final ServerLevel level;
        private final Deque<BlockPos> doomed;
        private final Style style;
        private final AABB body;
        private final RandomSource random;
        private final List<BlockPos> gone = new ArrayList<>();
        private int loose = SlopMobAffixes.CONFIG.get().sizes().looseBlocksPerSpawn();

        private Opening(
                ServerLevel level,
                Deque<BlockPos> doomed,
                Style style,
                AABB body,
                RandomSource random) {
            this.level = level;
            this.doomed = doomed;
            this.style = style;
            this.body = body;
            this.random = random;
        }

        private void dig() {
            long until = System.nanoTime() + BUDGET_NANOS;
            while (!doomed.isEmpty()) {
                if (System.nanoTime() > until) {
                    Delayed.run(level, 1, this::dig);
                    return;
                }
                remove(doomed.poll());
            }
            finish();
        }

        private void remove(BlockPos pos) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || proof(level, pos, state)) {
                return;
            }
            // Some of the rubble is enough to see what broke.
            if (style.cry != null && gone.size() % 4 == 0) {
                rubble(pos, new BlockParticleOption(ParticleTypes.BLOCK, state));
            } else if (style.cry == null && gone.size() % 3 == 0) {
                rubble(pos, ParticleTypes.PORTAL);
            }
            take(pos, state);
            gone.add(pos);
            settle(pos);
        }

        private void rubble(BlockPos pos, ParticleOptions particle) {
            Vec3 at = Vec3.atCenterOf(pos);
            Fx.particles(level, particle, at.x, at.y, at.z, 8, 0.3, 0.3, 0.3, 0.15);
        }

        /** Without drops, and leaving the water or lava that was in it. */
        private void take(BlockPos pos, BlockState state) {
            level.setBlock(
                    pos,
                    state.getFluidState().createLegacyBlock(),
                    Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }

        /**
         * Lets the neighbors of a taken block react. Those that can't stay without it, such as
         * torches and plants, go the same way, and sand falls and water flows. Past the cap, as
         * with a tall column of vines, what is left updates as the game would have it.
         */
        private void settle(BlockPos from) {
            Deque<BlockPos> changed = new ArrayDeque<>();
            changed.add(from);
            while (!changed.isEmpty()) {
                BlockPos pos = changed.poll();
                for (Direction side : Direction.values()) {
                    BlockPos next = pos.relative(side);
                    BlockState state = level.getBlockState(next);
                    if (state.isAir() || state.hasBlockEntity()) {
                        continue;
                    }
                    BlockState after = Block.updateFromNeighbourShapes(state, level, next);
                    if (after.isAir() || !after.canSurvive(level, next)) {
                        if (loose == 0) {
                            level.getBlockState(pos)
                                    .updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
                            break;
                        }
                        loose--;
                        take(next, state);
                        changed.add(next);
                    } else if (after != state) {
                        level.setBlock(
                                next, after, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    }
                }
                level.updateNeighborsAt(pos, Blocks.AIR);
            }
        }

        private void finish() {
            if (style.rim != null) {
                scar();
            }
            if (style.litter != null) {
                strew();
            }
        }

        /** Some of what is left around the opening changes. */
        private void scar() {
            int left = 40;
            for (BlockPos pos : gone) {
                BlockPos next = pos.relative(Direction.getRandom(random));
                BlockState state = level.getBlockState(next);
                if (left > 0
                        && state.isCollisionShapeFullBlock(level, next)
                        && !proof(level, next, state)) {
                    level.setBlock(
                            next,
                            style.rim.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    left--;
                }
            }
        }

        private void strew() {
            int left = style.litter == Blocks.COBWEB ? 12 : 4;
            List<BlockPos> edges = new ArrayList<>();
            for (BlockPos pos : gone) {
                if (!body.intersects(new AABB(pos))) {
                    edges.add(pos);
                }
            }
            while (left > 0 && !edges.isEmpty()) {
                BlockPos pos = edges.remove(random.nextInt(edges.size()));
                boolean stands =
                        style.litter == Blocks.COBWEB
                                || level.getBlockState(pos.below())
                                        .isFaceSturdy(level, pos.below(), Direction.UP);
                if (level.getBlockState(pos).isAir() && stands) {
                    level.setBlock(
                            pos,
                            style.litter.defaultBlockState(),
                            Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    left--;
                }
            }
        }
    }
}
