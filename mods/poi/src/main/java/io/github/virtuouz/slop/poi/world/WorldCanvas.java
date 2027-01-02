package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;

/** The chunk that is being generated. */
final class WorldCanvas implements Canvas {
    private final WorldGenLevel level;
    private final BoundingBox area;
    private final BlockPos origin;
    private final long seed;
    private final String poi;

    /** The chunk itself, without the margins. */
    private final BoundingBox chunk;

    /** Which of the nine chunks may be drawn on, row by row; the fifth is the chunk itself. */
    private final boolean[] open;

    /** The land of a running world, with and without water, column by column. */
    private final int[][] now;

    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    WorldCanvas(WorldGenLevel level, BoundingBox area, SavedPlace place) {
        this(level, area, place, area, new boolean[0]);
    }

    private WorldCanvas(
            WorldGenLevel level,
            BoundingBox area,
            SavedPlace place,
            BoundingBox chunk,
            boolean[] open) {
        this.level = level;
        this.area = area;
        this.origin = place.origin();
        this.seed = place.plan().seed();
        this.poi = place.plan().poi();
        this.chunk = chunk;
        this.open = open;
        this.now =
                level instanceof ServerLevel && place.setting().isPresent() ? now() : new int[0][];
    }

    /**
     * Trees, basalt columns and pools of lava reach into the chunks beside the one they belong to.
     * Where such a chunk was built before this one was decorated, its margin is drawn again. No
     * player has been there: the game finishes a chunk only after those around it are decorated.
     */
    static WorldCanvas withMargin(
            WorldGenLevel level, BoundingBox chunk, SavedPlace place, int margin) {
        boolean[] open = new boolean[9];
        for (int i = 0; i < 9; i++) {
            open[i] =
                    i == 4
                            || level.getChunk(
                                            (chunk.minX() >> 4) + i % 3 - 1,
                                            (chunk.minZ() >> 4) + i / 3 - 1)
                                    .getPersistedStatus()
                                    .isOrAfter(ChunkStatus.FEATURES);
        }
        BoundingBox area =
                new BoundingBox(
                        chunk.minX() - margin,
                        chunk.minY(),
                        chunk.minZ() - margin,
                        chunk.maxX() + margin,
                        chunk.maxY(),
                        chunk.maxZ() + margin);
        return new WorldCanvas(level, area, place, chunk, open);
    }

    @Override
    public int minX() {
        return area.minX() - origin.getX();
    }

    @Override
    public int maxX() {
        return area.maxX() - origin.getX();
    }

    @Override
    public int minZ() {
        return area.minZ() - origin.getZ();
    }

    @Override
    public int maxZ() {
        return area.maxZ() - origin.getZ();
    }

    /** Moves to a spot of the plan and says whether it is in the chunk. */
    private boolean at(int x, int y, int z) {
        pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
        return area.isInside(pos) && (open.length == 0 || open[beside(pos)]);
    }

    private int beside(BlockPos at) {
        int x = (at.getX() >> 4) - (chunk.minX() >> 4) + 1;
        int z = (at.getZ() >> 4) - (chunk.minZ() >> 4) + 1;
        return 3 * z + x;
    }

    @Override
    public int surface(int x, int z) {
        return land(x, z, true) - origin.getY();
    }

    @Override
    public boolean wet(int x, int z) {
        return land(x, z, true) != land(x, z, false);
    }

    /**
     * While the world is made this is the land before anything grew or was built on it, whatever
     * was drawn since. In a running world it is asked for once, before the first block is set.
     */
    private int land(int x, int z, boolean water) {
        int atX = origin.getX() + x;
        int atZ = origin.getZ() + z;
        if (!(level instanceof ServerLevel)) {
            return level.getHeight(
                    water ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.OCEAN_FLOOR_WG,
                    atX,
                    atZ);
        }
        return now[water ? 0 : 1][(atX - area.minX()) * area.getZSpan() + atZ - area.minZ()];
    }

    private int[][] now() {
        int[][] heights = new int[2][area.getXSpan() * area.getZSpan()];
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < heights[0].length; i++) {
            int x = area.minX() + i / area.getZSpan();
            int z = area.minZ() + i % area.getZSpan();
            int y = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            BlockState below = level.getBlockState(at.set(x, y - 1, z));
            while (y > level.getMinBuildHeight()
                    && below.getFluidState().isEmpty()
                    && (below.is(BlockTags.LOGS)
                            || below.is(BlockTags.LEAVES)
                            || below.canBeReplaced())) {
                y--;
                below = level.getBlockState(at.set(x, y - 1, z));
            }
            heights[0][i] = y;
            heights[1][i] =
                    below.getFluidState().isEmpty()
                            ? y
                            : level.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z);
        }
        return heights;
    }

    @Override
    public void set(int x, int y, int z, BlockState state) {
        if (!at(x, y, z)) {
            return;
        }
        // /place structure builds into the running world, which can't connect later but can now.
        if (level instanceof ServerLevel) {
            BlockState shaped = Block.updateFromNeighbourShapes(state, level, pos);
            // A ladder whose wall is in a chunk still to come would break off; keep it for now.
            level.setBlock(pos, shaped.isAir() ? state : shaped, 2);
            return;
        }
        level.setBlock(pos, state, 2);
        FluidState fluid = state.getFluidState();
        // Once the chunks around it exist, the game connects these and lets fluids flow.
        if (!fluid.isEmpty() || !state.isAir() && !state.isCollisionShapeFullBlock(level, pos)) {
            level.getChunk(pos).markPosForPostprocessing(pos);
        }
    }

    @Override
    public void clear(int x, int y, int z) {
        if (!at(x, y, z) || !level.getFluidState(pos).isEmpty()) {
            return;
        }
        for (Direction side : Direction.values()) {
            if (!level.getFluidState(pos.relative(side)).isEmpty()) {
                return;
            }
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
    }

    @Override
    public void carve(int x, int y, int z) {
        if (at(x, y, z) && !level.getBlockState(pos).isAir()) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        }
    }

    @Override
    public void fill(int x, int y, int z, BlockState state) {
        if (at(x, y, z) && level.getBlockState(pos).canBeReplaced()) {
            level.setBlock(pos, state, 2);
        }
    }

    @Override
    public void seal(int x, int y, int z, BlockState state) {
        if (at(x, y, z)) {
            BlockState there = level.getBlockState(pos);
            if (!there.getFluidState().isEmpty() || there.getBlock() instanceof FallingBlock) {
                level.setBlock(pos, state, 2);
            }
        }
    }

    @Override
    public void chest(int x, int y, int z, Direction facing, String lootTable) {
        if (!at(x, y, z)) {
            return;
        }
        fill(Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), lootTable);
    }

    @Override
    public void container(int x, int y, int z, BlockState state, String lootTable, boolean key) {
        if (!at(x, y, z)) {
            return;
        }
        if (state.is(Blocks.VAULT)) {
            level.setBlock(pos, state, 2);
            if (level.getBlockEntity(pos) instanceof VaultBlockEntity vault) {
                KeyItem.of(poi).ifPresent(of -> KeyItem.fit(vault, of, lootTable));
            }
            return;
        }
        if (state.is(Blocks.TRIAL_SPAWNER)) {
            level.setBlock(pos, state, 2);
            TrialSpawners.fit(level, pos, lootTable);
            return;
        }
        fill(state, lootTable);
        if (key && level.getBlockEntity(pos) instanceof RandomizableContainer container) {
            // Setting an item would roll the loot now.
            ResourceKey<LootTable> table = container.getLootTable();
            long rolled = container.getLootTableSeed();
            container.setLootTable(null);
            int slot = container.getContainerSize() / 2;
            KeyItem.of(poi).ifPresent(of -> container.setItem(slot, of));
            container.setLootTable(table, rolled);
        }
    }

    @Override
    public void frame(int x, int y, int z, Direction facing) {
        if (at(x, y, z) && chunk.isInside(pos)) {
            KeyItem.of(poi)
                    .ifPresent(key -> {
                        ItemFrame frame = new ItemFrame(level.getLevel(), pos.immutable(), facing);
                        frame.setItem(key, false);
                        level.addFreshEntity(frame);
                    });
        }
    }

    @Override
    public void painting(int x, int y, int z, Direction facing, String variant) {
        if (at(x, y, z) && chunk.isInside(pos)) {
            level.registryAccess()
                    .registryOrThrow(Registries.PAINTING_VARIANT)
                    .getHolder(ResourceLocation.parse(variant))
                    .ifPresentOrElse(
                            of ->
                                    level.addFreshEntity(
                                            new Painting(
                                                    level.getLevel(), pos.immutable(), facing, of)),
                            () -> SlopPoi.LOGGER.warn("There is no painting {}", variant));
        }
    }

    @Override
    public void lock(int x, int y, int z) {
        if (at(x, y, z)) {
            Locks.add(level.getLevel(), pos.immutable(), poi);
        }
    }

    private void fill(BlockState state, String lootTable) {
        level.setBlock(pos, state, 2);
        if (!(level.getBlockEntity(pos) instanceof RandomizableContainer container)) {
            SlopPoi.LOGGER.warn("Nothing can be put into {} at {}", state.getBlock(), pos);
            return;
        }
        ResourceKey<LootTable> table =
                ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(lootTable));
        if (level.getLevel().getServer().reloadableRegistries().getLootTable(table)
                == LootTable.EMPTY) {
            SlopPoi.LOGGER.warn(
                    "There is no loot table {} for the {} at {}", lootTable, state.getBlock(), pos);
        }
        // The same in every order of chunks, and different for each chest.
        container.setLootTable(table, seed ^ pos.asLong() * 0x9E3779B97F4A7C15L);
    }

    @Override
    public void mob(int x, int y, int z, Direction facing, String type) {
        person(x, y, z, facing, type, Duty.ROOM, false);
    }

    @Override
    public void person(int x, int y, int z, Direction facing, String type, Duty duty, boolean key) {
        if (!at(x, y, z) || !chunk.isInside(pos)) {
            return;
        }
        Entity entity =
                BuiltInRegistries.ENTITY_TYPE
                        .getOptional(ResourceLocation.parse(type))
                        .map((EntityType<?> found) -> (Entity) found.create(level.getLevel()))
                        .orElse(null);
        if (entity == null) {
            SlopPoi.LOGGER.warn("Can't place the mob {} at {}", type, pos);
            return;
        }
        entity.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, facing.toYRot(), 0);
        if (entity instanceof Mob mob) {
            mob.setPersistenceRequired();
            mob.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
            mob.setYHeadRot(facing.toYRot());
            Watch.set(mob, new Watch(pos.immutable(), facing, duty));
            if (key) {
                KeyItem.of(poi).ifPresent(of -> KeyItem.give(mob, of));
            }
        }
        level.addFreshEntityWithPassengers(entity);
    }
}
