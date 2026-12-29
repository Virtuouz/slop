package io.github.virtuouz.slop.occupations.impl;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.PatrollingMonster;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/** Who represents a kind of mob when a tier is drawn. */
public final class Ranks extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<EntityType<?>, EntityType<?>> ranks = Map.of();
    private static final Set<ResourceLocation> COMMON =
            Set.of(SlopOccupations.id("guard"), SlopOccupations.id("marksman"));
    private static final List<Group> GROUPS = new ArrayList<>();

    public Ranks() {
        super(new Gson(), "slop_rank");
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopOccupations.id("ranks");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<EntityType<?>, EntityType<?>> read = new HashMap<>();
        files.forEach((id, file) -> {
            if (!file.isJsonObject()) return;
            var value = file.getAsJsonObject().get("tiered");
            if (value == null || !value.isJsonPrimitive()) return;
            var target = ResourceLocation.tryParse(value.getAsString());
            if (target != null)
                BuiltInRegistries.ENTITY_TYPE
                        .getOptional(id)
                        .ifPresent(from ->
                                BuiltInRegistries.ENTITY_TYPE
                                        .getOptional(target)
                                        .ifPresent(to -> read.put(from, to)));
        });
        ranks = Map.copyOf(read);
        GROUPS.clear();
    }

    static Optional<Occupations.Lineup> lineup(Mob mob) {
        var config = SlopOccupations.CONFIG.get();
        var reason = Mobs.spawnReason(mob).orElse(null);
        if (!config.enabled()
                || !config.matchTiers()
                || !(mob.level() instanceof ServerLevel level)
                || (reason != MobSpawnType.NATURAL
                        && reason != MobSpawnType.STRUCTURE
                        && reason != MobSpawnType.PATROL)
                || mob instanceof Raider raider && raider.getCurrentRaid() != null
                || mob.hasCustomName()
                || mob.isPassenger()
                || mob.isVehicle()
                || !Occupied.mayHaveOne(mob)) return Optional.empty();
        if (!Chances.hasJobs(mob)) return Optional.empty();
        Group group = group(mob, reason);
        var jobs = group.jobs(mob);
        if (jobs.isEmpty()) return Optional.empty();
        mob.setAttached(Chances.DECIDED, true);
        boolean patrol = reason == MobSpawnType.PATROL;
        boolean captain = captain(mob, reason);
        return Optional.of(
                new Occupations.Lineup(
                        captain,
                        reason == MobSpawnType.STRUCTURE
                                        || reason == MobSpawnType.NATURAL
                                                && Chances.inPlace(level, mob)
                                ? config.placePercent() / 100
                                : 0,
                        roll -> patrol ? group.spread(roll) : roll,
                        () -> replacement(level, mob, reason),
                        () -> Occupied.give(mob, group.pick(jobs, mob))));
    }

    private static Mob replacement(ServerLevel level, Mob from, MobSpawnType reason) {
        var type = ranks.get(from.getType());
        if (type == null || type == from.getType() || !(type.create(level) instanceof Mob to))
            return from;
        to.copyPosition(from);
        to.setUUID(from.getUUID());
        to.setDeltaMovement(from.getDeltaMovement());
        to.setYHeadRot(from.getYHeadRot());
        if (from.isPersistenceRequired()) to.setPersistenceRequired();
        if (from.hasRestriction())
            to.restrictTo(from.getRestrictCenter(), (int) from.getRestrictRadius());
        from.getTags().forEach(to::addTag);
        if (from instanceof Raider a && to instanceof Raider b) b.setCanJoinRaid(a.canJoinRaid());
        if (from instanceof PatrollingMonster a && to instanceof PatrollingMonster b) {
            if (reason == MobSpawnType.PATROL) b.setPatrolLeader(false);
            if (a.hasPatrolTarget()) b.setPatrolTarget(a.getPatrolTarget());
        }
        Mobs.spawnedBy(to, reason);
        return to;
    }

    private static boolean captain(Mob mob, MobSpawnType reason) {
        return reason == MobSpawnType.PATROL
                && mob instanceof PatrollingMonster leader
                && leader.isPatrolLeader();
    }

    static Group group(Mob mob, MobSpawnType reason) {
        GROUPS.removeIf(group -> group.tick != mob.level().getGameTime());
        if (captain(mob, reason)) {
            GROUPS.removeIf(group -> group.includes(mob, reason));
        } else {
            for (Group group : GROUPS) {
                if (group.includes(mob, reason)) return group;
            }
        }
        var group = new Group(mob, reason);
        GROUPS.addFirst(group);
        return group;
    }

    /** Vanilla adds a patrol in one tick, captain first. Never retain a world or its mobs. */
    static final class Group {
        private final long tick;
        private final ResourceKey<Level> dimension;
        private final BlockPos pos;
        private final MobSpawnType reason;
        private final EntityType<?> type;
        private final Set<ResourceLocation> taken = new HashSet<>();
        private double next = -1;
        private int followers;
        private @Nullable ResourceLocation other;

        Group(Mob mob, MobSpawnType reason) {
            tick = mob.level().getGameTime();
            dimension = mob.level().dimension();
            pos = mob.blockPosition();
            this.reason = reason;
            type = mob.getType();
        }

        boolean includes(Mob mob, MobSpawnType how) {
            return reason == how
                    && type == mob.getType()
                    && dimension == mob.level().dimension()
                    && tick == mob.level().getGameTime()
                    && pos.closerThan(mob.blockPosition(), 32);
        }

        // One random start, then a third of a turn between followers.
        double spread(double roll) {
            double result = next < 0 ? roll : next;
            next = (result + 1.0 / 3) % 1;
            if (++followers % 3 == 0) next = -1;
            return result;
        }

        SimpleWeightedRandomList<ResourceLocation> jobs(Mob mob) {
            return Chances.suitable(mob, taken);
        }

        ResourceLocation pick(SimpleWeightedRandomList<ResourceLocation> jobs, Mob mob) {
            var id = jobs.getRandomValue(mob.getRandom()).orElseThrow();
            var list = jobs.unwrap();
            // Pair the two common jobs even when specialists are also in the draw.
            var pair =
                    list.size() == 2
                            ? list
                            : list.stream().filter(entry -> COMMON.contains(entry.data())).toList();
            if (pair.size() == 2 && pair.get(0).getWeight().equals(pair.get(1).getWeight())) {
                var first = pair.get(0).data();
                var second = pair.get(1).data();
                if (id.equals(first) || id.equals(second)) {
                    if (other != null && (other.equals(first) || other.equals(second))) {
                        id = other;
                        other = null;
                    } else {
                        other = first.equals(id) ? second : first;
                    }
                }
            }
            if (id.equals(Spawns.MINER) || id.equals(Spawns.FLIER)) taken.add(id);
            return id;
        }
    }
}
