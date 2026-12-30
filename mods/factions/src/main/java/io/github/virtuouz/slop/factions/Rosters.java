package io.github.virtuouz.slop.factions;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

/** One record per squad, even while its chunks are unloaded. */
final class Rosters extends SavedData {
    private static final Factory<Rosters> FACTORY =
            new Factory<>(Rosters::new, Rosters::load, null);
    private final Map<UUID, Squad> squads = new HashMap<>();

    record Squad(
            ResourceLocation side,
            List<UUID> members,
            BlockPos region,
            @Nullable BlockPos home,
            boolean patrol) {
        UUID leader() {
            return members.getFirst();
        }
    }

    static Rosters of(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, "slop_factions_squads");
    }

    private static BlockPos region(BlockPos p) {
        return new BlockPos(p.getX() >> 9, 0, p.getZ() >> 9);
    }

    Map<ResourceLocation, Integer> strength(BlockPos at) {
        var totals = new TreeMap<ResourceLocation, Integer>();
        var here = region(at);
        for (var squad : squads.values())
            if (squad.region.equals(here))
                totals.merge(squad.side, squad.members.size(), Integer::sum);
        return totals;
    }

    void form(ResourceLocation side, List<Mob> mobs, @Nullable BlockPos home, boolean patrol) {
        var squad =
                new Squad(
                        side,
                        new ArrayList<>(mobs.stream().map(Mob::getUUID).toList()),
                        region(mobs.getFirst().blockPosition()),
                        home,
                        patrol);
        squads.put(squad.leader(), squad);
        for (Mob mob : mobs) mob.setAttached(SlopFactions.LEADER, squad.leader());
        setDirty();
    }

    @Nullable
    Squad squad(Mob mob) {
        UUID id = mob.getAttached(SlopFactions.LEADER);
        if (id == null) return null;
        Squad squad = squads.get(id);
        if (squad != null && squad.members.contains(mob.getUUID())) return squad;
        mob.removeAttached(SlopFactions.LEADER);
        return null;
    }

    void moved(Squad squad, BlockPos position) {
        var now = region(position);
        if (!squad.region.equals(now)) {
            squads.put(
                    squad.leader(),
                    new Squad(squad.side, squad.members, now, squad.home, squad.patrol));
            setDirty();
        }
    }

    void leave(ServerLevel level, Mob mob) {
        Squad squad = squad(mob);
        if (squad == null) return;
        mob.removeAttached(SlopFactions.LEADER);
        if (mob.getUUID().equals(squad.leader())) {
            squads.remove(squad.leader());
            for (UUID member : squad.members) {
                if (level.getEntity(member) instanceof Mob other) {
                    other.removeAttached(SlopFactions.LEADER);
                    if (other.getTarget() == null) other.getNavigation().stop();
                }
            }
        } else squad.members.remove(mob.getUUID());
        setDirty();
    }

    static Rosters load(CompoundTag tag, HolderLookup.Provider registries) {
        var result = new Rosters();
        for (Tag entry : tag.getList("squads", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) entry;
            var side = ResourceLocation.tryParse(row.getString("side"));
            List<UUID> members = new ArrayList<>();
            for (Tag id : row.getList("members", Tag.TAG_INT_ARRAY)) {
                if (((IntArrayTag) id).size() == 4) members.add(NbtUtils.loadUUID(id));
            }
            if (side == null || members.isEmpty() || members.size() > 9) continue;
            var squad =
                    new Squad(
                            side,
                            members,
                            BlockPos.of(row.getLong("region")),
                            row.contains("home") ? BlockPos.of(row.getLong("home")) : null,
                            row.getBoolean("patrol"));
            result.squads.put(squad.leader(), squad);
        }
        return result;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag rows = new ListTag();
        for (Squad squad : squads.values()) {
            CompoundTag row = new CompoundTag();
            row.putString("side", squad.side.toString());
            ListTag ids = new ListTag();
            squad.members.forEach(id -> ids.add(NbtUtils.createUUID(id)));
            row.put("members", ids);
            row.putLong("region", squad.region.asLong());
            if (squad.home != null) row.putLong("home", squad.home.asLong());
            row.putBoolean("patrol", squad.patrol);
            rows.add(row);
        }
        tag.put("squads", rows);
        return tag;
    }
}
