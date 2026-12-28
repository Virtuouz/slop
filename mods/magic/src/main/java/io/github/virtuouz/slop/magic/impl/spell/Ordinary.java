package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.core.api.combat.Immovable;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

/** Mobs that spells can stop and fool: all enemies but bosses and what belongs to a boss. */
final class Ordinary {
    private Ordinary() {}

    static boolean enemy(ServerPlayer caster, Entity entity) {
        return entity instanceof Mob mob
                && mob.isAlive()
                && (mob instanceof Enemy || mob.getTarget() instanceof Player)
                && !Immovable.is(mob)
                && Effects.mayHarm(caster, mob);
    }
}
