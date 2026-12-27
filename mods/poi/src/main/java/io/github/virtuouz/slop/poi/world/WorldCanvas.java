package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootTable;

/** The chunk that is being generated. */
final class WorldCanvas implements Canvas {
    private final WorldGenLevel level;
    private final BoundingBox area;
    private final BlockPos origin;
    private final long seed;

    /** Whether all of this was drawn before, so that its mobs are there. */
    private final boolean again;

    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

    WorldCanvas(WorldGenLevel level, BoundingBox area, SavedPlace place) {
        this(level, area, place, false);
    }

    WorldCanvas(WorldGenLevel level, BoundingBox area, SavedPlace place, boolean again) {
        this.level = level;
        this.area = area;
        this.origin = place.origin();
        this.seed = place.plan().seed();
        this.again = again;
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
        return area.isInside(pos);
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
        level.setBlock(
                pos, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), 2);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            ResourceKey<LootTable> table =
                    ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(lootTable));
            if (level.getLevel().getServer().reloadableRegistries().getLootTable(table)
                    == LootTable.EMPTY) {
                SlopPoi.LOGGER.warn(
                        "There is no loot table {} for the chest at {}", lootTable, pos);
            }
            // The same in every order of chunks, and different for each chest.
            chest.setLootTable(table, seed ^ pos.asLong() * 0x9E3779B97F4A7C15L);
        }
    }

    @Override
    public void mob(int x, int y, int z, Direction facing, String type) {
        if (again || !at(x, y, z)) {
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
        }
        level.addFreshEntityWithPassengers(entity);
    }
}
