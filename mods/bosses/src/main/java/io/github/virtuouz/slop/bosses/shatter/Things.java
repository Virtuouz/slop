package io.github.virtuouz.slop.bosses.shatter;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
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

    static Things load(CompoundTag tag, HolderGetter<Block> known) {
        Things things = new Things();
        for (Tag entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            things.blocks.put(
                    BlockPos.of(saved.getLong("at")),
                    new Held(
                            NbtUtils.readBlockState(known, saved.getCompound("state")),
                            saved.getCompound("data")));
        }
        for (Tag entry : tag.getList("entities", Tag.TAG_COMPOUND)) {
            CompoundTag saved = (CompoundTag) entry;
            things.entities.put(saved.getUUID("UUID"), saved);
        }
        return things;
    }
}
