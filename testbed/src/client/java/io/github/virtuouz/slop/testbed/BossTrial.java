package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;

/** Reproducible takes of real moves. No damage or bar changes on the stand. */
final class BossTrial {
    private static Mob actor;

    static void cue(ServerPlayer player, String move) {
        var level = player.serverLevel();
        if (actor != null) actor.discard();
        actor = null;
        if (move.equals("clear")) return;
        boolean orbit = move.equals("orbit");
        if (!orbit) player.teleportTo(level, 0, -60, 0, 0, 0);
        player.setDeltaMovement(0, 0, 0);
        player.setOnGround(true);
        if (orbit || move.equals("first") || move.equals("split")) {
            var boss = Bosses.type("aveline").create(level);
            if (orbit) boss.moveTo(player.getX(), player.getY(), player.getZ() + 1.72, 180, 0);
            else boss.moveTo(0, -60, move.equals("first") ? 4.9 : 4.8, 180, 0);
            boss.finalizeSpawn(
                    level,
                    level.getCurrentDifficultyAt(boss.blockPosition()),
                    MobSpawnType.COMMAND,
                    null);
            level.addFreshEntity(boss);
            boss.finishArrival();
            boss.setNoAi(true);
            boss.attacks().rest(400);
            boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            actor = boss;
        } else {
            var zombie = new Zombie(level);
            zombie.moveTo(0, -60, 3, 180, 0);
            zombie.setNoAi(true);
            zombie.setYHeadRot(180);
            zombie.setYBodyRot(180);
            AffixedMobs.assign(
                    zombie,
                    Tier.NETHERITE,
                    List.of(Keywords.get("gravelord").orElseThrow()),
                    false);
            level.addFreshEntity(zombie);
            Cooldowns.start(zombie, "move.pause", 400);
            actor = zombie;
        }
        actor.setOnGround(true);
        actor.setTarget(player);
    }

    static void strike(ServerPlayer player, String move) {
        actor.setTarget(player);
        if (actor instanceof Boss boss) {
            var reason = boss.attacks().castOver(move);
            if (reason != null) throw new IllegalStateException(reason);
        } else if (!Behaviors.startMove(actor, move)) throw new IllegalStateException(move);
    }
}
