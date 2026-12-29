package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.LargeEntities;
import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.core.api.choice.Choices;
import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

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
        BossFights.from(HoldGround::tell);
    }

    /** Also between two lives of a boss, when there is none to see. */
    private static void tell(ServerLevel level, Consumer<BossFights.Running> fights) {
        for (Entity entity : ((LargeEntities) level).slop_bosses$large()) {
            if (entity instanceof Boss boss && boss.isAlive() && boss.fight().engaged()) {
                double range = boss.settings().calmRange();
                fights.accept(
                        new BossFights.Running(
                                boss.position(), range, boss.fight().present(boss, range)));
            }
        }
        BetweenLives.of(level).tell(fights);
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
