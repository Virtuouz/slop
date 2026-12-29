package io.github.virtuouz.slop.armor.api.trim;

import io.github.virtuouz.slop.armor.impl.trim.Worn;
import io.github.virtuouz.slop.armor.impl.trim.WornTrims;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * What the trims a player wears do just now. The server knows it of everyone, a player's game only
 * of its own player. Cheap enough to ask every tick.
 */
public final class Trims {
    /**
     * @param step from 1 to {@link TrimRule#STEPS}
     */
    public record Active<T extends TrimRule>(T rule, int step) {}

    private Trims() {}

    /** How far this pattern is, from 1 to {@link TrimRule#STEPS}, or 0 if it does nothing. */
    public static int step(Player player, ResourceLocation pattern) {
        for (Worn worn : WornTrims.of(player)) {
            if (worn.pattern().equals(pattern)) {
                return worn.step();
            }
        }
        return 0;
    }

    /** The rule of this kind that acts for the player; of several the one with most pieces. */
    public static <T extends TrimRule> Optional<Active<T>> rule(Player player, Class<T> kind) {
        return rule((LivingEntity) player, kind);
    }

    /** Also for server rules that make sense on a mob with an occupation. */
    public static <T extends TrimRule> Optional<Active<T>> rule(
            LivingEntity player, Class<T> kind) {
        Active<T> best = null;
        for (Worn worn : WornTrims.of(player)) {
            TrimRule rule = worn.data().rule().orElse(null);
            if (kind.isInstance(rule) && (best == null || worn.step() > best.step())) {
                best = new Active<>(kind.cast(rule), worn.step());
            }
        }
        return Optional.ofNullable(best);
    }
}
