package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.armor.impl.Weight;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Rolls;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What each weight is good for: how many rolls it has in a row, and what it takes in a minute of a
 * boss fight. The boss is made up, so that every class meets the same hits at the same ticks, and
 * the player follows fixed rules. The hits, rolls, blocks and stamina are the game's.
 *
 * <p>All three wear as much armor and toughness as netherite, before what the weight changes: the
 * question is what a weight is worth, not what leather is.
 */
public final class WeightFightGameTest implements FabricGameTest {
    private static final Logger LOGGER = LoggerFactory.getLogger("weight-fight");
    private static final Map<Weight, List<Item>> ARMOR =
            Map.of(
                    Weight.LIGHT, Wearer.LIGHT,
                    Weight.MEDIUM, Wearer.MEDIUM,
                    Weight.HEAVY, Wearer.HEAVY);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void rollsInARow(GameTestHelper helper) {
        Map<Weight, Integer> wanted = Map.of(Weight.LIGHT, 5, Weight.MEDIUM, 4, Weight.HEAVY, 3);
        List<Runnable> checks = new ArrayList<>();
        ARMOR.forEach((weight, armor) -> {
            Wearer wearer = Wearer.join(helper, armor);
            boolean[] tired = {false};
            int[] rolls = {0};
            for (int i = 0; i < 8; i++) {
                int number = i + 1;
                // As soon as a player's own game lets them roll again.
                helper.runAfterDelay(
                        2 + 17 * i,
                        () -> {
                            wearer.player().setOnGround(true);
                            if (!tired[0] && Rolls.roll(wearer.player(), number, 0, 1)) {
                                rolls[0]++;
                            } else {
                                tired[0] = true;
                            }
                        });
            }
            checks.add(() -> {
                helper.assertTrue(
                        rolls[0] == wanted.get(weight), weight + " rolls " + rolls[0] + " times");
                wearer.leave();
            });
        });
        helper.runAfterDelay(
                2 + 17 * 8,
                () -> {
                    checks.forEach(Runnable::run);
                    helper.succeed();
                });
    }

    private enum Style {
        ROLLS,
        BLOCKS,
        BOTH
    }

    private enum Act {
        ROLL,
        BLOCK,
        TAKE
    }

    private record Hit(float damage, boolean blockable) {}

    private static final Hit LIGHT_HIT = new Hit(14, true);
    private static final Hit HARD_HIT = new Hit(28, true);
    private static final Hit FROM_THE_GROUND = new Hit(14, false);
    private static final List<Hit> HITS =
            List.of(LIGHT_HIT, LIGHT_HIT, HARD_HIT, FROM_THE_GROUND, LIGHT_HIT, HARD_HIT);

    private static final int MINUTE = 1200;
    private static final int BETWEEN_HITS = 36;
    // Long enough for all stamina to come back.
    private static final int ROUND = MINUTE + 140;

    /** One player with one weight and one way to fight, through all rounds. */
    private static final class Fighter {
        final Weight weight;
        final Style style;
        final boolean strikes;
        final Wearer wearer;
        double taken;
        int rolls;
        int blocks;
        private int number;

        Fighter(GameTestHelper helper, Weight weight, Style style, boolean strikes) {
            this.weight = weight;
            this.style = style;
            this.strikes = strikes;
            wearer = Wearer.join(helper, ARMOR.get(weight));
        }

        void prepare(GameTestHelper helper) {
            ServerPlayer player = wearer.player();
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            var toughness = player.getAttribute(Attributes.ARMOR_TOUGHNESS);
            toughness.setBaseValue(12 - toughness.getValue());
            int points = weight == Weight.LIGHT ? 7 : weight == Weight.HEAVY ? 15 : 20;
            player.getAttribute(Attributes.ARMOR).setBaseValue(20 - points);
            double armor = player.getAttributeValue(Attributes.ARMOR);
            helper.assertTrue(
                    Math.abs(armor - (weight == Weight.LIGHT ? 18 : 20)) < 0.01, "Armor " + armor);
        }

        private Act act(int hit, Hit what) {
            if (hit % 6 == 5) {
                // Nobody is perfect.
                return Act.TAKE;
            }
            boolean block =
                    what.blockable()
                            && (style == Style.BLOCKS || style == Style.BOTH && what != HARD_HIT);
            return block ? Act.BLOCK : Act.ROLL;
        }

        void tick(int clock, int round, Mob boss) {
            // The hit that comes next or came just now.
            int hit = (clock + 18) / BETWEEN_HITS - 1;
            int until = (hit + 1) * BETWEEN_HITS - clock;
            if (hit < 0 || clock + until > MINUTE) {
                return;
            }
            ServerPlayer player = wearer.player();
            Hit what = HITS.get((hit + round) % HITS.size());
            Act act = act(hit, what);
            if (until == 10 && act == Act.BLOCK) {
                // Too early to be perfect.
                Blocks.raise(player, ++number);
            } else if (until == 3 && act == Act.ROLL) {
                player.setOnGround(true);
                rolls += Rolls.roll(player, ++number, 0, 1) ? 1 : 0;
            } else if (until == 0) {
                player.setHealth(player.getMaxHealth());
                player.invulnerableTime = 0;
                double stamina = Stamina.get(player);
                player.hurt(player.damageSources().mobAttack(boss), what.damage());
                taken += player.getMaxHealth() - player.getHealth();
                blocks += Stamina.get(player) < stamina ? 1 : 0;
            } else if (until == -1) {
                Blocks.lower(player);
            } else if (until == -10 && strikes && hit % 2 == 0) {
                Stamina.spend(player, 20);
            }
        }
    }

    private record Fight(List<Fighter> fighters, Mob boss, int began) {}

    // Everything has to happen at exact ticks for 7 minutes of the game, and the test framework
    // keeps no order between what is due in a tick.
    private static Fight running;

    static {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Fight fight = running;
            int clock = fight == null ? -1 : server.getTickCount() - fight.began();
            if (clock < 0 || clock >= ROUND * HITS.size()) {
                return;
            }
            fight.fighters()
                    .forEach(fighter -> {
                        fighter.tick(clock % ROUND, clock / ROUND, fight.boss());
                        fighter.wearer.sent().releaseOutbound();
                    });
        });
    }

    /** Each round starts at another hit, and the numbers are the average of all. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "weight_fight", timeoutTicks = 9000)
    public void noWeightIsSimplyTheBest(GameTestHelper helper) {
        Mob boss = helper.spawnWithNoFreeWill(EntityType.HUSK, Wearer.SPOT.add(0, 0, 2));
        boss.setNoAi(true);
        List<Fighter> fighters = new ArrayList<>();
        for (boolean strikes : new boolean[] {false, true}) {
            for (Style style : Style.values()) {
                for (Weight weight : Weight.values()) {
                    fighters.add(new Fighter(helper, weight, style, strikes));
                }
            }
        }
        helper.runAfterDelay(
                Wearer.SAFE,
                () -> {
                    fighters.forEach(fighter -> fighter.prepare(helper));
                    running =
                            new Fight(
                                    fighters,
                                    boss,
                                    helper.getLevel().getServer().getTickCount() + 1);
                });
        helper.runAfterDelay(
                Wearer.SAFE + ROUND * HITS.size() + 5,
                () -> {
                    running = null;
                    fighters.forEach(fighter -> fighter.wearer.leave());
                    judge(helper, fighters);
                    helper.succeed();
                });
    }

    private static void judge(GameTestHelper helper, List<Fighter> fighters) {
        StringBuilder table =
                new StringBuilder("Damage taken in a minute (rolls, blocks), by weight:");
        for (int i = 0; i < fighters.size(); i++) {
            Fighter fighter = fighters.get(i);
            if (i % 3 == 0) {
                table.append("\n  ")
                        .append(fighter.style)
                        .append(fighter.strikes ? " and strikes hard:" : ":");
            }
            double rounds = HITS.size();
            table.append(
                    String.format(
                            " %s %.1f (%.1f, %.1f)",
                            fighter.weight,
                            fighter.taken / rounds,
                            fighter.rolls / rounds,
                            fighter.blocks / rounds));
        }
        LOGGER.info(table.toString());
        // Each weight is the best at something.
        best(helper, fighters, Style.ROLLS, true, Weight.LIGHT);
        best(helper, fighters, Style.ROLLS, false, Weight.MEDIUM);
        best(helper, fighters, Style.BLOCKS, false, Weight.HEAVY);
        best(helper, fighters, Style.BLOCKS, true, Weight.HEAVY);
    }

    private static void best(
            GameTestHelper helper,
            List<Fighter> fighters,
            Style style,
            boolean strikes,
            Weight wanted) {
        Fighter best =
                fighters.stream()
                        .filter(f -> f.style == style && f.strikes == strikes)
                        .min((a, b) -> Double.compare(a.taken, b.taken))
                        .orElseThrow();
        helper.assertTrue(
                best.weight == wanted, best.weight + " is best at " + style + ", " + strikes);
    }
}
