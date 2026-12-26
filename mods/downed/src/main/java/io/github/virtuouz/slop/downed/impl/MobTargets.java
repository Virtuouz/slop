package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.downed.SlopDowned;
import java.util.Comparator;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.AbstractPiglin;

/**
 * Mobs turn from somebody who is down to somebody who stands, if they see one. Otherwise they go on
 * with the one on the ground.
 */
final class MobTargets {
    /** For mobs that choose for themselves. */
    private static final TagKey<EntityType<?>> KEEPS =
            TagKey.create(Registries.ENTITY_TYPE, SlopDowned.id("keeps_its_target"));

    private static final double AROUND = 48;

    private MobTargets() {}

    static void turnFrom(ServerPlayer player) {
        var mobs =
                player.serverLevel()
                        .getEntitiesOfClass(
                                Mob.class,
                                player.getBoundingBox().inflate(AROUND),
                                mob -> mob.getTarget() == player && turns(mob));
        for (Mob mob : mobs) {
            double range = mob.getAttributeValue(Attributes.FOLLOW_RANGE);
            player.serverLevel().players().stream()
                    .filter(other ->
                            !Downed.is(other)
                                    && mob.distanceToSqr(other) <= range * range
                                    && mob.canAttack(other)
                                    && mob.hasLineOfSight(other))
                    .min(Comparator.comparingDouble(mob::distanceToSqr))
                    .ifPresent(other -> turn(mob, other));
        }
    }

    /** Not those that are only angry with this one player. */
    private static boolean turns(Mob mob) {
        return mob instanceof Enemy
                && !(mob instanceof NeutralMob)
                && !(mob instanceof AbstractPiglin)
                && !mob.getType().is(KEEPS);
    }

    private static void turn(Mob mob, ServerPlayer to) {
        mob.setTarget(to);
        var brain = mob.getBrain();
        if (brain.checkMemory(MemoryModuleType.ATTACK_TARGET, MemoryStatus.REGISTERED)) {
            brain.setMemory(MemoryModuleType.ATTACK_TARGET, to);
        }
    }
}
