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
    private static final int FIGHT = 180;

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
        return Math.max(1, 0.46 * length - 0.78) + RELEASE + channel(spell);
    }

    private static double channel(Spell spell) {
        return spell.actions().stream()
                .mapToDouble(action -> action.channelSeconds(spell.grown(1)))
                .max()
                .orElse(0);
    }

    private static double blows(Spell spell, double strength) {
        return SpellAction.blows(spell.actions(), spell.grown(strength), shots());
    }

    /**
     * Ready spells first. A split helps only the bolts actually fired during its lifetime. The
     * first available volley after six seconds goes into the candle.
     */
    private static double fight(List<Spell> book, double strength, int seconds) {
        List<Spell> best = new ArrayList<>(book);
        best.sort(Comparator.comparingDouble(spell -> -blows(spell, strength) / seconds(spell)));
        int[] ready = new int[best.size()];
        int end = seconds * 20;
        int nextBolt = 0;
        int splitUntil = 0;
        int candle = -1;
        double done = 0;
        MagicConfig.Bolt bolt = MagicConfig.DEFAULT.bolt();
        for (int now = 0; now < end; ) {
            int next = -1;
            for (int i = 0; i < best.size() && next < 0; i++) {
                Spell spell = best.get(i);
                if (ready[i] <= now
                        && now + MagicConfig.ticks(seconds(spell)) <= end
                        && blows(spell, strength) / seconds(spell) > shots()) next = i;
            }
            if (next < 0) {
                if (now >= nextBolt) {
                    if (candle >= 0 && now >= candle + 120 && now < candle + 240) {
                        done += blows(spells.get("corpse_candle"), strength);
                        candle = -1;
                    } else {
                        done +=
                                bolt.damage()
                                        / MagicConfig.DEFAULT.blow()
                                        * (now < splitUntil ? 1.5 : 1);
                    }
                    nextBolt = now + bolt.ticks();
                }
                now++;
                continue;
            }
            Spell spell = best.get(next);
            now += MagicConfig.ticks(seconds(spell));
            int release = now - MagicConfig.ticks(channel(spell));
            ready[next] = release + MagicConfig.ticks(spell.cooldown());
            nextBolt = release + bolt.ticks();
            switch (spell.sigil().getPath()) {
                case "forked_tongue" -> splitUntil = release + spell.grown(strength).ticks(8);
                case "corpse_candle" -> candle = release;
                case "rain_of_teeth" ->
                        done += blows(spell, strength) * Math.min(12, (end - release) / 10) / 12;
                default -> done += blows(spell, strength);
            }
        }
        return done / seconds / SWORD;
    }

    @Test
    void oneMinuteAgainstTheCraftedSword() {
        minute();
        minute("long_nail");
        minute("long_nail", "forked_tongue");
        minute("long_nail", "corpse_candle", "long_look");
        minute("long_nail", "corpse_candle", "long_look", "second_mouth");
        minute("long_nail", "corpse_candle", "long_look", "second_mouth", "rain_of_teeth");
    }

    private static void minute(String... names) {
        List<Spell> book = java.util.Arrays.stream(names).map(spells::get).toList();
        double last = 0;
        for (double strength : new double[] {0.7, 1, 1.25}) {
            double share = fight(book, strength, 60);
            assertTrue(share >= last);
            System.out.printf(
                    "%s %.2f: %.2f blows, %.2f damage, %.2f%%%n",
                    String.join("+", names),
                    strength,
                    share * SWORD * 60,
                    share * SWORD * 60 * MagicConfig.DEFAULT.blow(),
                    100 * share);
            last = share;
        }
    }

    @Test
    void theFourFoundSpellsUseTheApprovedBlowsAndLengths() {
        check("second_mouth", 3.5, 1.5);
        check("corpse_candle", 5.5, 2.3);
        check("rain_of_teeth", 7, 3.3);
        check("long_look", 11, 7.3);
    }

    private static void check(String name, double damage, double time) {
        Spell spell = spells.get(name);
        assertEquals(time, seconds(spell), 0.01, name);
        for (double strength : new double[] {0.7, 0.75, 1, 1.25}) {
            assertEquals(damage * strength, blows(spell, strength), 0.0001, name);
        }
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
        double rough = fight(best, MagicConfig.DEFAULT.roughStrength(), FIGHT);
        double clean = fight(best, MagicConfig.DEFAULT.cleanStrength(), FIGHT);
        double flawless = fight(best, MagicConfig.DEFAULT.flawlessStrength(), FIGHT);
        System.out.printf(
                "Balance: wand %.0f%%, book rough %.0f%%, clean %.0f%%, flawless %.0f%%%n",
                shots() / SWORD * 100, rough * 100, clean * 100, flawless * 100);
        assertTrue(rough <= clean && clean <= flawless, "A better trace does less");
        assertTrue(clean <= 1.05, "Clean " + clean);
        assertTrue(flawless <= 1.25, "Flawless " + flawless);
    }
}
