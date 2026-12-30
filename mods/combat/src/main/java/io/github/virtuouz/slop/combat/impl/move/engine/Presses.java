package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** What a player's game says about the attack key of a weapon that fights with moves. */
public final class Presses {
    // The profile loader supplies the pinned revision on each side.
    private static BiFunction<Player, Run, Profile> profiles = (player, run) -> Profile.LEGACY;

    public static void provide(BiFunction<Player, Run, Profile> lookup) {
        profiles = lookup;
    }

    public static Profile profile(Player player, Run run) {
        return profiles.apply(player, run);
    }

    /** Down may still settle either way. Conditions belong to the exit, not to the key. */
    static boolean accepts(Profile profile, Run run, double at, boolean heavy) {
        for (Profile.Exit exit : profile.rules().orElseThrow().nodes().get(run.node()).exits()) {
            if ((exit.on() == Profile.Request.LIGHT || heavy && exit.on() == Profile.Request.HEAVY)
                    && at >= run.time(exit.open())
                    && at <= run.time(exit.yieldAt()) + exit.late()) {
                return true;
            }
        }
        return false;
    }

    // Hurt and steering updates replace the Run without starting another node.
    private record Visit(ResourceLocation graph, String node, int action, double start) {}

    @Nullable private Visit listening;
    @Nullable private Visit sent;

    public void finished(AttackKey key) {
        key.firstOnly(false);
        listening = null;
        sent = null;
    }

    /** The callback sees the last completed tick. The key samples the next one. */
    public void before(
            AttackKey key, long ticks, double now, Run run, Profile profile, boolean heavy) {
        if (profile.rules().isEmpty()) {
            finished(key);
            key.busyUntil(ticks + Rules.open(run) - now);
            return;
        }
        key.firstOnly(true);
        listening = new Visit(run.plan().id(), run.node(), run.action(), run.start());
        key.busyUntil(
                !listening.equals(sent) && accepts(profile, run, now + 1, heavy)
                        ? ticks + 1
                        : Double.POSITIVE_INFINITY);
    }

    private boolean pressed;
    private Steering held = Steering.NONE;

    /**
     * After the key was read in a tick.
     *
     * @param now the movement keys
     * @param heavy whether there is a heavy move, so that it matters when the key is let go
     * @param paid whether there is enough stamina for it
     * @param sender is told, with the movement keys at the press
     * @return false if a heavy move was wanted that can't be paid
     */
    public boolean tick(
            AttackKey key,
            Steering now,
            boolean heavy,
            boolean paid,
            BiConsumer<InputMessage.Kind, Steering> sender) {
        if (!key.coming()) {
            pressed = false;
            return true;
        }
        if (!pressed) {
            pressed = true;
            sent = listening;
            held = now;
            sender.accept(InputMessage.Kind.PRESS, held);
        }
        AttackKey.Kind wanted = key.wanted();
        if (wanted == null) {
            return true;
        }
        // Said, so the key is done with it. That also keeps today's swing from beginning.
        key.forget();
        pressed = false;
        if (wanted == AttackKey.Kind.HEAVY && !paid) {
            return false;
        }
        if (heavy) {
            sender.accept(
                    wanted == AttackKey.Kind.HEAVY
                            ? InputMessage.Kind.HOLD
                            : InputMessage.Kind.RELEASE,
                    held);
        }
        return true;
    }

    /** Another weapon, or none: the press that was to come is off. */
    public void leave() {
        pressed = false;
    }
}
