package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import io.github.virtuouz.slop.combat.impl.weapon.Cables;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;

/** Film cues only. The demo deliberately leaves weapon rules out of the reaction shots. */
final class ReactionShots {
    static void register() {
        var starts = new WeakHashMap<Zombie, Integer>();
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (var player : server.getPlayerList().getPlayers()) {
                if (!player.getTags().contains("body_demo")) continue;
                for (var mob :
                        player.level()
                                .getEntitiesOfClass(
                                        Zombie.class, player.getBoundingBox().inflate(8))) {
                    var tags = mob.getTags();
                    if (!tags.contains("reach_foe")) continue;
                    int t = mob.tickCount - starts.computeIfAbsent(mob, z -> z.tickCount);
                    if (tags.contains("spar")
                            && mob.isAlive()
                            && !io.github.virtuouz.slop.combat.impl.Knockdown.active(mob)) {
                        Sparring.step(player, mob, t);
                    }
                    if (tags.contains("kneel") && t == 0) BodyPose.kneel(mob);
                    if (tags.contains("drive")) {
                        if (t == 0) BodyPose.sink(mob, .95, 20);
                        if (t == 18) {
                            mob.hurt(player.damageSources().playerAttack(player), 2000);
                            BodyPose.eject(mob, new Vec3(0, .40, .18));
                        }
                    }
                    if (tags.contains("reel")) {
                        if (t == 0) BodyPose.reel(mob, 14);
                        if (t < 12) mob.setDeltaMovement(0, 0, -.19);
                        if (t == 12) BodyPose.prone(mob, 10);
                    }
                    if (tags.contains("span")) {
                        var start = player.position().add(0, 1 + .35 * Math.sin(t * .2), .4);
                        var end = mob.position().add(0, 1.25 + .3 * Math.cos(t * .22), -.2);
                        Cables.span(player, 0, start, end, 2.25F);
                        Cables.span(player, 1, start.add(0, .6, 0), end.add(0, .4, 0), 2.1F);
                    }
                }
            }
        });
    }
}
