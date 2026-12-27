package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

/**
 * What a reset would take out of an area and what belongs there, with the settings as they were
 * when this was made. It can be saved, so that whoever goes on later keeps to the same rules.
 */
public final class ArenaRules {
    private final ArenaArea area;
    private final ResetMode mode;
    private final List<String> staysNames;
    private final BlockSet stays;
    private final List<ArenaPlace.Test> belongs = new ArrayList<>();
    private final List<ArenaPlace.Test> belongingEntities = new ArrayList<>();

    ArenaRules(ServerLevel level, ArenaArea area, ResetMode mode, List<String> staysNames) {
        this.area = area;
        this.mode = mode;
        this.staysNames = List.copyOf(staysNames);
        stays = BlockSet.parse(staysNames, "always_stays");
        stays.checkTags("always_stays");
        for (ArenaArea.BlockRule rule : area.belongs) {
            rule.blocks().checkTags(area.id() + ".belongs");
            belongs.add(rule.where() == null ? null : rule.where().in(level));
        }
        for (ArenaArea.EntityRule rule : area.belongingEntities) {
            belongingEntities.add(rule.where() == null ? null : rule.where().in(level));
        }
    }

    /**
     * With the settings as they are now. If their file has a mistake nobody knows what the owner
     * allows, so then nothing goes.
     *
     * @throws JsonParseException if there is no such area, or its file has a mistake
     */
    public static ArenaRules now(ServerLevel level, ResourceLocation area) {
        ArenaArea found = ArenaAreas.get(area);
        try {
            ResetSettings settings = ResetSettings.read();
            return new ArenaRules(level, found, settings.mode(), settings.alwaysStays());
        } catch (JsonParseException e) {
            SlopBosses.LOGGER.warn("Nothing that was built is removed: {}", e.getMessage());
            return new ArenaRules(level, found, ResetMode.OFF, List.of());
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("area", area.id().toString());
        tag.putString("rules", area.json());
        tag.putString("mode", mode.getSerializedName());
        ListTag names = new ListTag();
        staysNames.forEach(name -> names.add(StringTag.valueOf(name)));
        tag.put("stays", names);
        return tag;
    }

    /**
     * @throws RuntimeException if they can no longer be read, such as after a block's mod was
     *     removed
     */
    public static ArenaRules load(ServerLevel level, CompoundTag tag) {
        ResetMode mode = null;
        for (ResetMode value : ResetMode.values()) {
            if (value.getSerializedName().equals(tag.getString("mode"))) {
                mode = value;
            }
        }
        if (mode == null) {
            throw new IllegalStateException("unknown mode " + tag.getString("mode"));
        }
        return new ArenaRules(
                level,
                ArenaArea.parse(
                        ResourceLocation.parse(tag.getString("area")),
                        JsonParser.parseString(tag.getString("rules"))),
                mode,
                tag.getList("stays", Tag.TAG_STRING).stream().map(Tag::getAsString).toList());
    }

    public ArenaArea area() {
        return area;
    }

    ResetMode mode() {
        return mode;
    }

    /** Whether nothing of the players' may go. */
    public boolean off() {
        return mode == ResetMode.OFF;
    }

    boolean stays(BlockState state) {
        return stays.matches(state);
    }

    /** Whether a reset would remove the block that stands there. */
    public boolean goes(LevelChunk chunk, BlockPos pos, BlockState state) {
        if (mode == ResetMode.OFF || stays.matches(state)) {
            return false;
        }
        if (PlacedBlocks.isPlaced(chunk, pos)) {
            return true;
        }
        if (mode != ResetMode.EVERYTHING) {
            return false;
        }
        for (int i = 0; i < area.belongs.size(); i++) {
            ArenaPlace.Test where = belongs.get(i);
            if (area.belongs.get(i).blocks().matches(state)
                    && (where == null || where.contains(pos.getX(), pos.getY(), pos.getZ()))) {
                return false;
            }
        }
        return true;
    }

    /** Whether it is of a kind that a reset takes away, wherever it is. */
    public boolean concerns(Entity entity) {
        return area.removesEntities.contains(entity.getType());
    }

    /** Whether a reset would remove it. */
    public boolean goes(Entity entity) {
        if (mode == ResetMode.OFF || !concerns(entity)) {
            return false;
        }
        BlockPos pos = entity.blockPosition();
        for (int i = 0; i < area.belongingEntities.size(); i++) {
            ArenaPlace.Test where = belongingEntities.get(i);
            if (area.belongingEntities.get(i).entity() == entity.getType()
                    && (where == null || where.contains(pos.getX(), pos.getY(), pos.getZ()))) {
                return false;
            }
        }
        return true;
    }
}
