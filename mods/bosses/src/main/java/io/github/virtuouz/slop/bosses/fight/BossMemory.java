package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;

/**
 * Tells the core that a boss died, and who was in its fight. Only at the end of its last life: the
 * end of another isn't a death to anyone but the players who see it.
 */
public final class BossMemory {
    private BossMemory() {}

    public static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Boss boss)) {
                return;
            }
            Set<UUID> players = new LinkedHashSet<>(boss.fight().fighters());
            if (source.getEntity() instanceof ServerPlayer killer) {
                players.add(killer.getUUID());
            }
            // With nobody in the fight, such as after /kill, nobody has got anywhere.
            if (!players.isEmpty()) {
                Signals.send(
                        boss.getServer(),
                        new Signal(
                                Signals.BOSS_DIED,
                                Map.of(
                                        "source",
                                        "slop_bosses",
                                        "boss",
                                        EntityType.getKey(boss.began()).toString()),
                                players));
            }
        });
    }
}
