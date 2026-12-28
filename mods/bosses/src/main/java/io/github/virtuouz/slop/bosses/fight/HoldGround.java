package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Whoever is in a boss's fight isn't leapt or taken through walls by anything. Asked anew every
 * time from the running fight, so nobody stays held: not after dying elsewhere, leaving its range,
 * its world or the game, and not once the boss is dead or has given up.
 */
public final class HoldGround {
    private static final Optional<Component> REFUSAL =
            Optional.of(Component.translatable("slop_bosses.hold_ground"));

    private HoldGround() {}

    public static void register() {
        Choices.fightingWhen(HoldGround::isFighting);
        MayMove.rule(
                SlopBosses.id("fight"),
                request -> isFighting(request.player()) ? REFUSAL : Optional.empty());
    }

    /** Goes by the boss and not by an arena, as some bosses wander. */
    public static boolean isFighting(ServerPlayer player) {
        return ((LargeEntities) player.level())
                .slop_bosses$large().stream()
                        .anyMatch(entity ->
                                entity instanceof Boss boss
                                        && boss.isAlive()
                                        && boss.fight()
                                                .present(boss, boss.settings().calmRange())
                                                .contains(player));
    }
}
