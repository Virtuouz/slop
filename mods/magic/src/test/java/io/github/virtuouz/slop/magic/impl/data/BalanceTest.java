package io.github.virtuouz.slop.magic.impl.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.trace.Sigil;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The balance of the shipped spells against one enemy, tracing included, in shares of what a sword
 * of the same material does. All that can hit does, so these are ceilings.
 */
class BalanceTest {
    /** Light hits of a crafted sword in a second. */
    private static final double SWORD = 1.6;

    /** To aim and release. */
    private static final double RELEASE = 0.5;

    private static final int PAGES = 5;
    private static final double FIGHT = 180;

    /** With the numbers of issue #369, no spell alone is worth more of the time it takes. */
    private static final double MOST_FOR_ITS_TIME = 1.75;

    private static Map<String, Spell> spells;
    private static Map<String, Sigil> sigils;

    @BeforeAll
    static void read() throws IOException {
        Shipped.prepare();
        spells = Shipped.all("spell", Spell.CODEC);
        sigils = Shipped.all("sigil", Sigil.CODEC);
    }

    /** Blows a second of the wand's own shots. */
    private static double shots() {
        MagicConfig.Bolt bolt = MagicConfig.DEFAULT.bolt();
        return bolt.damage() / MagicConfig.DEFAULT.blow() / bolt.seconds();
    }

    /**
     * How long a practiced hand draws: a second for the shortest sigils and 2.8 for the longest, as
     * issue #369 counts.
     */
    private static double seconds(Spell spell) {
        double length = sigils.get(spell.sigil().getPath()).course().length();
        return Math.max(1, 0.46 * length - 0.78) + RELEASE;
    }

    private static double blows(Spell spell, double strength) {
        return SpellAction.blows(spell.actions(), spell.grown(strength), shots());
    }

    /** A long fight: whatever is ready and worth more than shooting is cast, the best first. */
    private static double fight(List<Spell> book, double strength) {
        List<Spell> best = new ArrayList<>(book);
        best.sort(Comparator.comparingDouble(spell -> -blows(spell, strength) / seconds(spell)));
        double[] ready = new double[best.size()];
        double done = 0;
        double now = 0;
        while (now < FIGHT) {
            int next = -1;
            for (int i = 0; i < best.size() && next < 0; i++) {
                Spell spell = best.get(i);
                if (ready[i] <= now && blows(spell, strength) / seconds(spell) > shots()) {
                    next = i;
                }
            }
            if (next < 0) {
                done += shots() * 0.05;
                now += 0.05;
                continue;
            }
            Spell spell = best.get(next);
            now += seconds(spell);
            done += blows(spell, strength);
            ready[next] = now + spell.cooldown();
        }
        return done / now / SWORD;
    }

    @Test
    void theWandAloneIsWeakerThanASword() {
        double share = shots() / SWORD;
        assertTrue(share < 0.75, "The wand does " + share);
    }

    @Test
    void damageSpellsAreWorthTheirTimeButNotMore() {
        spells.forEach((name, spell) -> {
            if (spell.kind() != Spell.Kind.DAMAGE) {
                return;
            }
            double share = blows(spell, 1) / seconds(spell) / SWORD;
            assertTrue(share > shots() / SWORD, name + " is worse than shooting: " + share);
            assertTrue(share <= MOST_FOR_ITS_TIME, name + " does " + share);
        });
    }

    @Test
    void onlyDamageAndBuffsDoDamage() {
        spells.forEach((name, spell) -> {
            if (spell.kind() == Spell.Kind.CONTROL || spell.kind() == Spell.Kind.UTILITY) {
                assertEquals(0, blows(spell, 1), name);
            }
        });
    }

    /** More spells are more choice, not a multiple of the damage. */
    @Test
    void theBestBookStaysNearASword() {
        List<Spell> best =
                spells.values().stream()
                        .sorted(
                                Comparator.comparingDouble(
                                        spell -> -blows(spell, 1) / seconds(spell)))
                        .limit(PAGES)
                        .toList();
        double rough = fight(best, MagicConfig.DEFAULT.roughStrength());
        double clean = fight(best, MagicConfig.DEFAULT.cleanStrength());
        double flawless = fight(best, MagicConfig.DEFAULT.flawlessStrength());
        System.out.printf(
                "Balance: wand %.0f%%, book rough %.0f%%, clean %.0f%%, flawless %.0f%%%n",
                shots() / SWORD * 100, rough * 100, clean * 100, flawless * 100);
        assertTrue(rough <= clean && clean <= flawless, "A better trace does less");
        assertTrue(clean <= 1.05, "Clean " + clean);
        assertTrue(flawless <= 1.25, "Flawless " + flawless);
    }
}
