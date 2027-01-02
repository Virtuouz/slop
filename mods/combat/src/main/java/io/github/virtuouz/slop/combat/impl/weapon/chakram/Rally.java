package io.github.virtuouz.slop.combat.impl.weapon.chakram;

import io.github.virtuouz.slop.combat.impl.weapon.WeaponActions;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** A single owner's rally. Times are authoritative ticks, including fractional contact. */
final class Rally {
    int steps;
    private final Map<UUID, Double> last = new HashMap<>();
    private WeaponActions.Flight leg = new WeaponActions.Flight();
    private int banks;
    private boolean returning;

    void launch(boolean special) {
        banks = special ? 2 : steps;
        leg = new WeaponActions.Flight();
        returning = false;
        touched = false;
        last.clear();
    }

    static boolean crossed(double length, double advance) {
        return length < .6 || advance >= .3;
    }

    boolean catchAt(
            double delay,
            double distance,
            boolean crossed,
            boolean sliding,
            int premature,
            boolean validBranch,
            boolean sameGrip,
            boolean alive) {
        // A boss can move the whole receiving lane. It cannot move the press window.
        if (premature >= 2 || !validBranch || (!crossed && !sliding)) {
            steps = 0;
            return false;
        }
        return receive(delay, sliding ? 0 : distance, sameGrip, alive);
    }

    boolean receive(double delta, double distance, boolean sameGrip, boolean alive) {
        if (!alive || !sameGrip || Math.abs(delta) > 1 || distance > .25) {
            steps = 0;
            return false;
        }
        steps = Math.min(5, steps + 1);
        return true;
    }

    void turn() {
        if (!returning) {
            returning = true;
            touched = false;
            leg = new WeaponActions.Flight();
        }
    }

    // Only a real swept contact can spend an additional target. Each leg
    // still has its first natural contact, including the initial return.
    private boolean touched;

    boolean sweep(UUID id, double time) {
        boolean bank = touched && !last.containsKey(id);
        if (!contact(id, time, bank)) return false;
        touched = true;
        return true;
    }

    boolean contact(UUID id, double time, boolean bank) {
        if (bank && banks <= 0 || time - last.getOrDefault(id, -100.0) < 5 || !leg.hit(id))
            return false;
        if (bank) banks--;
        last.put(id, time);
        return true;
    }

    void spendBank() {
        banks = Math.max(0, banks - 1);
    }

    boolean available(UUID id) {
        return banks > 0 && !last.containsKey(id);
    }

    double payoff(double bonus) {
        return 1 + steps * bonus;
    }
}
