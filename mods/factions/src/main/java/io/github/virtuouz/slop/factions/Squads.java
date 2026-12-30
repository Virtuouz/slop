package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.raid.Raider;
import org.jetbrains.annotations.Nullable;

final class Squads {
    private static final Perf.Part PERF = Perf.part(SlopFactions.MOD_ID, "squads");
    private static final List<Mob> patrol = new ArrayList<>();

    private Squads() {}

    static void register() {
        // Read the spawn reason before Core clears it.
        var first = SlopFactions.id("arrivals");
        ServerEntityEvents.ENTITY_LOAD.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        ServerEntityEvents.ENTITY_LOAD.register(
                first,
                (entity, level) -> {
                    if (!(entity instanceof Raider raider) || !SlopFactions.CONFIG.get().enabled())
                        return;
                    var reason = Mobs.spawnReason(raider).orElse(null);
                    if (reason == MobSpawnType.PATROL) {
                        if (raider.isPatrolLeader()) finishPatrol();
                        if ((raider.isPatrolLeader()
                                        || !patrol.isEmpty()
                                                && patrol.getFirst().level() == level
                                                && raider.distanceToSqr(patrol.getFirst()) < 1024)
                                && patrol.size() < 9
                                && SlopFactions.id("illagers").equals(Sides.of(raider)))
                            patrol.add(raider);
                    } else if (reason == MobSpawnType.EVENT && raider.getCurrentRaid() != null)
                        trade(raider, raider.getId());
                });
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (!patrol.isEmpty() && patrol.getFirst().level() == level) finishPatrol();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> leave(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            var reason = entity.getRemovalReason();
            if (reason != null
                    && (reason.shouldDestroy() || reason == Entity.RemovalReason.CHANGED_DIMENSION))
                leave(entity);
        });
    }

    private static void leave(Entity entity) {
        if (entity instanceof Mob mob
                && mob.hasAttached(SlopFactions.LEADER)
                && entity.level() instanceof ServerLevel level) Rosters.of(level).leave(level, mob);
    }

    private static void trade(Mob mob, int index) {
        if (Mobs.hasTier(mob)
                || Occupations.of(mob).isPresent()
                || !SlopFactions.id("illagers").equals(Sides.of(mob))) return;
        if (mob.getType() == EntityType.PILLAGER || mob.getType() == EntityType.VINDICATOR)
            Occupations.give(
                    mob,
                    ResourceLocation.fromNamespaceAndPath(
                            "slop_occupations",
                            mob.getType() == EntityType.PILLAGER && index % 2 != 0
                                    ? "marksman"
                                    : "guard"));
    }

    private static void finishPatrol() {
        if (patrol.size() >= 4 && patrol.stream().allMatch(Mob::isAlive)) {
            for (int i = 0; i < patrol.size(); i++) trade(patrol.get(i), i);
            // A pack can assign an occupation to another side.
            if (patrol.stream().allMatch(mob -> SlopFactions.id("illagers").equals(Sides.of(mob))))
                Rosters.of((ServerLevel) patrol.getFirst().level())
                        .form(SlopFactions.id("illagers"), patrol, null, false);
        }
        patrol.clear();
    }

    static void walk(ServerLevel level, Mob mob, Rules rules) {
        if (!mob.hasAttached(SlopFactions.LEADER)) return;
        PERF.enter();
        try {
            Rosters rosters = Rosters.of(level);
            var squad = rosters.squad(mob);
            if (squad == null) return;
            if (!squad.side().equals(Sides.of(mob))) {
                rosters.leave(level, mob);
                return;
            }
            if (!Clash.open(level, mob, rules)) return;
            boolean leader = mob.getUUID().equals(squad.leader());
            if (leader) rosters.moved(squad, mob.blockPosition());
            if (mob.getTarget() != null
                    || mob.isPassenger()
                    || mob.isLeashed()
                    || mob.getHealth() * 100 <= rules.fleePercent() * mob.getMaxHealth()) return;
            BlockPos goal = squad.home();
            if (!leader) {
                if (!(level.getEntity(squad.leader()) instanceof Mob captain)
                        || !captain.isAlive()
                        || !Clash.open(level, captain, rules)) return;
                goal = captain.blockPosition();
            } else if (goal != null && squad.patrol()) {
                if ((mob.tickCount / 180) % 2 == 0) goal = goal.east(18);
            }
            if (goal == null
                    || goal.closerToCenterThan(mob.position(), leader ? 2 : 3)
                    || !level.isPositionEntityTicking(goal)
                    || !mob.isWithinRestriction(goal)) return;
            mob.getNavigation()
                    .moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, leader ? 0.8 : 1.0);
        } finally {
            PERF.exit();
        }
    }

    static @Nullable Mob help(
            ServerLevel level,
            Mob mob,
            ResourceLocation side,
            Rules rules,
            TargetingConditions sight) {
        if (!mob.hasAttached(SlopFactions.LEADER)) return null;
        var squad = Rosters.of(level).squad(mob);
        if (squad == null || !side.equals(squad.side())) return null;
        for (UUID id : squad.members()) {
            if (level.getEntity(id) instanceof Mob friend
                    && friend != mob
                    && friend.isAlive()
                    && mob.distanceToSqr(friend) <= 256
                    && friend.tickCount - friend.getLastHurtByMobTimestamp() <= 100
                    && friend.getLastHurtByMob() instanceof Mob attacker
                    && side.equals(Sides.of(friend))
                    && Sides.enemies(side, Sides.of(attacker))
                    && Clash.open(level, attacker, rules)
                    && mob.isWithinRestriction(attacker.blockPosition())
                    && sight.test(mob, attacker)) return attacker;
        }
        return null;
    }
}
