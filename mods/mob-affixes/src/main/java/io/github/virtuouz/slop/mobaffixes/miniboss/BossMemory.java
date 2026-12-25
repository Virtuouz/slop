package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.memory.Signal;
import io.github.virtuouz.slop.core.api.memory.Signals;
import io.github.virtuouz.slop.mobaffixes.behavior.Fight;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** Tells the core that a miniboss died, and who was in its fight. */
final class BossMemory {
    private BossMemory() {}

    static void register() {
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (!(entity instanceof Mob mob)
                    || !AffixedMobs.get(mob).tier().isMiniboss()
                    || AffixedMobs.get(mob).summoned()) {
                return;
            }
            Set<UUID> players = new LinkedHashSet<>(Fight.fighters(mob));
            if (mob.getKillCredit() instanceof ServerPlayer killer) {
                players.add(killer.getUUID());
            }
            // One that dies without a player in its fight gets nobody anywhere.
            if (!players.isEmpty()) {
                Signals.send(
                        mob.getServer(),
                        new Signal(
                                Signals.BOSS_DIED,
                                Map.of(
                                        "source",
                                        "slop_mob_affixes",
                                        "boss",
                                        AffixedMobs.typeOf(mob).toString(),
                                        "rank",
                                        AffixedMobs.get(mob).tier().getSerializedName()),
                                players));
            }
        });
    }
}
