package io.github.virtuouz.slop.combat.api;

import io.github.virtuouz.slop.combat.impl.dual.Dual;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Fighting with a weapon in each hand. Works on the server and in the player's game.
 *
 * <p>One-handed weapons pair freely. A two-handed one in either hand needs one of: enough of the
 * {@link #grip} attribute, the {@link #oneHanded} component on its stack, or a rule of {@link
 * #ALLOW}.
 */
public final class DualWielding {
    /**
     * A mod's own say on a pair: {@code TRUE} allows it, {@code FALSE} forbids it, {@code DEFAULT}
     * leaves it to the grip. Register on the server and the client alike, or a player's game shows
     * what the server then refuses.
     */
    public static final Event<Allow> ALLOW =
            EventFactory.createArrayBacked(
                    Allow.class,
                    listeners ->
                            (player, main, off) -> {
                                TriState said = TriState.DEFAULT;
                                for (Allow listener : listeners) {
                                    TriState one = listener.allow(player, main, off);
                                    if (one == TriState.FALSE) {
                                        return one;
                                    }
                                    if (one == TriState.TRUE) {
                                        said = one;
                                    }
                                }
                                return said;
                            });

    @FunctionalInterface
    public interface Allow {
        TriState allow(Player player, ItemStack main, ItemStack off);
    }

    /**
     * The pair a player fights with.
     *
     * @param weapon the pair as one moveset, under an ID of the two items
     * @param hands the hand that strikes each light attack of that moveset
     * @param mainSpeed the main hand weapon's attack speed, and {@code offSpeed} the other's
     * @param speed the attack speed of the pair's combo
     * @param wovenOff the offhand moveset for a woven pair. Authored pairs specify their own blows.
     */
    public record Pair(
            Movesets.Found weapon,
            List<Hand> hands,
            double mainSpeed,
            double offSpeed,
            double speed,
            Optional<Moveset> wovenOff) {
        public Pair(
                Movesets.Found weapon,
                List<Hand> hands,
                double mainSpeed,
                double offSpeed,
                double speed) {
            this(weapon, hands, mainSpeed, offSpeed, speed, Optional.empty());
        }

        /** Shared timing, but each weapon lands its own blow. */
        public Attack offAttack(int step, boolean heavy, Steering keys, Attack shared) {
            if (wovenOff.isEmpty() || hand(step, heavy) != Hand.BOTH) return shared;
            Moveset off = wovenOff.get();
            Attack third = off.light().get(2 % off.light().size());
            Attack attack = heavy ? off.heavy().orElse(third) : third;
            return attack.toward(attack.choose(keys));
        }

        /** The hand that strikes this attack. */
        public Hand hand(int step, boolean heavy) {
            return heavy ? Hand.BOTH : hands.get(Math.floorMod(step, hands.size()));
        }

        /** How many attacks of the combo before this one that hand has struck. */
        public int handStep(int step, boolean heavy) {
            if (heavy) {
                return 0;
            }
            int at = Math.floorMod(step, hands.size());
            return (int) hands.subList(0, at).stream().filter(h -> h == hands.get(at)).count();
        }
    }

    private DualWielding() {}

    /** The attribute that lets two-handed weapons be held in one hand. */
    public static Holder<Attribute> grip() {
        return Dual.grip();
    }

    /** A stack with this component set to true is one-handed. */
    public static DataComponentType<Boolean> oneHanded() {
        return Dual.oneHanded();
    }

    /** Empty if the player's two hands aren't a pair that fights. */
    public static Optional<Pair> of(Player player) {
        return Dual.of(player).pair();
    }
}
