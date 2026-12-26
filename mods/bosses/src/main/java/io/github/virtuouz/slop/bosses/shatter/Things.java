package io.github.virtuouz.slop.bosses.shatter;

import io.github.virtuouz.slop.bosses.SlopBosses;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What holds more than its look: block entities with their blocks, and the entities that belong to
 * a part, such as crystals. All of it is taken in one tick, so that nothing is in here that
 * somebody has also taken out.
 */
record Things(Map<BlockPos, Held> blocks, Map<UUID, CompoundTag> entities) {
    record Held(BlockState state, CompoundTag data) {}

    Things() {
        this(new HashMap<>(), new HashMap<>());
    }

    void add(BlockEntity entity, HolderLookup.Provider registries) {
        CompoundTag data = entity.saveWithFullMetadata(registries);
        if (entity instanceof TheEndGatewayBlockEntity) {
            // It counts every tick. This is old enough not to appear anew.
            data.putLong("Age", 200);
        }
        blocks.put(entity.getBlockPos().immutable(), new Held(entity.getBlockState(), data));
    }

    void add(Entity entity) {
        CompoundTag data = new CompoundTag();
        if (entity.saveAsPassenger(data)) {
            // Whoever sits in it stays in the world.
            data.remove("Passengers");
            entities.put(entity.getUUID(), data);
        }
    }

    /** A block that has room for data and none, such as the second half of one. */
    void add(BlockPos pos, BlockState state) {
        blocks.put(pos.immutable(), new Held(state, new CompoundTag()));
    }

    /** The chunk that an entity was in. */
    static ChunkPos chunk(CompoundTag entity) {
        ListTag place = entity.getList("Pos", Tag.TAG_DOUBLE);
        return new ChunkPos(
                (int) Math.floor(place.getDouble(0)) >> 4,
                (int) Math.floor(place.getDouble(2)) >> 4);
    }

    CompoundTag save(UUID part) {
        CompoundTag tag = new CompoundTag();
        tag.putUUID("part", part);
        ListTag held = new ListTag();
        blocks.forEach((pos, thing) -> {
            CompoundTag saved = new CompoundTag();
            saved.putLong("at", pos.asLong());
            saved.put("state", NbtUtils.writeBlockState(thing.state));
            saved.put("data", thing.data);
            held.add(saved);
        });
        tag.put("blocks", held);
        ListTag others = new ListTag();
        others.addAll(entities.values());
        tag.put("entities", others);
        return tag;
    }

    /**
     * @param strange gets the chunks in which a block has a name that nobody knows
     */
    static Things load(
            CompoundTag tag, HolderGetter<Block> known, int version, Set<ChunkPos> strange) {
        Things things = new Things();
        for (Tag entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            BlockPos pos = BlockPos.of(saved.getLong("at"));
            CompoundTag state = Upgrade.state(saved.getCompound("state"), version);
            if (!Upgrade.known(state)) {
                strange.add(new ChunkPos(pos));
                SlopBosses.LOGGER.error("There is no block {}", state.getString("Name"));
            }
            things.blocks.put(
                    pos,
                    new Held(
                            NbtUtils.readBlockState(known, state),
                            Upgrade.blockEntity(saved.getCompound("data"), version)));
        }
        for (Tag entry : tag.getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag saved = Upgrade.entity((CompoundTag) entry, version);
            things.entities.put(saved.getUUID("UUID"), saved);
        }
        return things;
    }
}
