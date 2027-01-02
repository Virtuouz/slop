package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.AttackKey;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import java.util.Optional;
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
        return accepts(profile, run, at, heavy, override(run).orElse(Moveset.BUFFER));
    }

    static double buffer(Weapon weapon, Run run) {
        return override(run).orElse(weapon.moveset().buffer());
    }

    static boolean early(Run run, double now, Weapon weapon) {
        double open = Rules.open(run);
        return now < open && now >= open - buffer(weapon, run);
    }

    private static Optional<Double> override(Run run) {
        var window = io.github.virtuouz.slop.combat.impl.weapon.WeaponRule.of(run).window(run);
        if (window != null && !Rules.trial(run)) return Optional.of(window.buffer());
        return run.plan()
                .profile()
                .rules()
                .flatMap(r -> r.nodes().get(run.node()).buffer())
                .or(run.plan().graph()::buffer);
    }

    public static double buffer(Player player, Run run) {
        return override(run)
                .orElseGet(() ->
                        Weapon.of(player).map(w -> w.moveset().buffer()).orElse(Moveset.BUFFER));
    }

    static boolean accepts(Profile profile, Run run, double at, boolean heavy, double buffer) {
        for (Profile.Exit exit : profile.rules().orElseThrow().nodes().get(run.node()).exits()) {
            if ((exit.on() == Profile.Request.LIGHT || heavy && exit.on() == Profile.Request.HEAVY)
                    && at >= run.time(exit.open()) - buffer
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
        before(key, ticks, now, run, profile, heavy, override(run).orElse(Moveset.BUFFER));
    }

    public void before(
            AttackKey key,
            long ticks,
            double now,
            Run run,
            Profile profile,
            boolean heavy,
            double buffer) {
        if (profile.rules().isEmpty()) {
            finished(key);
            double open = ticks + Rules.open(run) - now;
            key.buffer(open - buffer, open);
            return;
        }
        key.firstOnly(true);
        listening = new Visit(run.plan().id(), run.node(), run.action(), run.start());
        boolean early = !accepts(profile, run, now + 1, heavy, 0);
        if ((early || !listening.equals(sent)) && accepts(profile, run, now + 1, heavy, buffer)) {
            key.buffer(ticks + 1, early ? ticks + 2 : ticks + 1);
        } else key.busyUntil(Double.POSITIVE_INFINITY);
    }

    private boolean pressed;
    private boolean charging;

    public void charge() {
        charging = true;
    }

    public boolean release(boolean down) {
        if (!charging || down) return false;
        charging = false;
        return true;
    }

    public boolean charging() {
        return charging;
    }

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
        if (key.replaced()) pressed = false;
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
        charging = false;
        pressed = false;
    }
}
