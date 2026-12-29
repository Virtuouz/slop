package io.github.virtuouz.slop.testbed;

import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.testbed.AvelineFightGameTest.Aimed;
import io.github.virtuouz.slop.testbed.BossMovesGameTest.Place;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import org.slf4j.LoggerFactory;

/**
 * Wraithsteel's second roll against every move of Aveline's first two stages. Each move is made
 * once at somebody who stands still, to learn when it arrives, and then with a roll begun well in
 * time, and with ones begun too early that the second follows at once.
 */
public final class SecondRollGameTest implements FabricGameTest {
    /** Ticks before the blow. The first is a good roll, the others are too early. */
    private static final int[] BEFORE = {0, 5, 12, 14, 16};

    /** A roll takes this long, and the second follows it at once. */
    private static final int ROLL = 8;

    /** Blocks added to where a move is meant to meet somebody. */
    private static final double[] CLOSER = {0, 0.7, -0.7, 1.4, -1.4};

    /**
     * From a stand it goes past whoever stands still, wherever that is. It only meets them right
     * after another move, so there is no blow to learn here.
     */
    private static final String PASSES = "anchor";

    /** Until stamina is back and a new roll may begin, and what the last blow left is over. */
    private static final int REST = 70;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 12000)
    public void herFirstStageStillPunishesAnEarlyRoll(GameTestHelper helper) {
        fight(new Place(helper, 21), AvelineFightGameTest.MOVES, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 12000)
    public void herSecondStageStillPunishesAnEarlyRoll(GameTestHelper helper) {
        fight(new Place(helper, 23), AvelineFightGameTest.SECOND, true);
    }

    private static void fight(Place place, List<Aimed> moves, boolean second) {
        GameTestHelper helper = place.helper;
        ServerPlayer player = place.player(0, 5);
        player.setItemInHand(
                InteractionHand.MAIN_HAND,
                new ItemStack(
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse("slop_metals:wraithsteel_sword"))));
        place.spawn("aveline");
        place.boss.attacks().setChance(most -> 0);
        List<String> wrong = new ArrayList<>();
        // The move, the run of it, when it began, when its first blow comes, the last roll,
        // which place is tried, and whether
        // she was stopped since.
        int[] at = {0, 0, -1, 0, 0, 0, 0};
        String[] last = {""};
        long[] wait = {helper.getTick() + REST};
        helper.onEachTick(() -> {
            Boss boss = place.boss;
            if (second) {
                AvelineFightGameTest.inHerSecond(boss);
            }
            player.setHealth(player.getMaxHealth());
            player.invulnerableTime = 0;
            if (boss.isArriving() || boss.isChanging() || second && boss.stage() < 2) {
                wait[0] = helper.getTick() + REST;
                return;
            }
            Aimed now = moves.get(at[0]);
            // A move that is cut off leaves her turned for the next.
            if (at[2] == -2) {
                if (AvelineFightGameTest.running(boss).equals(last[0])) {
                    return;
                }
                at[2] = -1;
                wait[0] = helper.getTick() + REST;
            }
            if (at[2] < 0) {
                if (at[6] == 0 || helper.getTick() >= wait[0]) {
                    at[6] = 1;
                    MoveDriver.stop(boss);
                }
                boss.moveTo(place.spot(0, 0).x, place.spot(0, 0).y, place.spot(0, 0).z, 0, 0);
                var spot = place.spot(0, now.blocks() + CLOSER[at[5]]);
                player.setDeltaMovement(0, 0, 0);
                player.teleportTo(place.level, spot.x, spot.y, spot.z, 0, 0);
                player.setOnGround(true);
                if (helper.getTick() < wait[0]) {
                    return;
                }
                place.hits.clear();
                String refused = boss.attacks().castOver(now.move());
                place.check(refused == null, now.move() + ": " + refused);
                at[2] = (int) helper.getTick();
                return;
            }
            int age = (int) helper.getTick() - at[2];
            int before = BEFORE[at[1]];
            boolean over = false;
            if (before == 0) {
                if (!AvelineFightGameTest.running(boss).equals(now.move())) {
                    // She went past them, as some moves do from a stand. What comes next by itself
                    // isn't the blow to learn, so she tries from elsewhere.
                    if (++at[5] == CLOSER.length) {
                        place.check(now.move().equals(PASSES), now.move() + " never meets them");
                        at[5] = 0;
                        at[0]++;
                    }
                    at[2] = -1;
                    at[6] = 0;
                    wait[0] = helper.getTick() + REST;
                    return;
                }
                over = place.hits(player) > 0;
                // The blow fell after this method had run a tick ago.
                at[3] = age - 1;
            } else {
                int since = age - (at[3] - before);
                if (since == 0 || since == ROLL && before > ROLL) {
                    place.check(Rolls.roll(player, ++at[4], 1, 0), "Roll refused, " + now.move());
                }
                // The blow itself, and nothing that comes after it.
                if (age == at[3] + 1) {
                    over = true;
                    boolean hit = place.hits(player) > 0;
                    if (hit != before > ROLL) {
                        wrong.add(now.move() + " " + before + (hit ? " hit" : " missed"));
                    }
                }
            }
            if (!over) {
                return;
            }
            at[2] = -2;
            at[6] = 0;
            last[0] = now.move();
            // Nobody can have rolled before it began.
            do {
                at[1]++;
            } while (at[1] < BEFORE.length && BEFORE[at[1]] >= at[3]);
            if (at[1] == BEFORE.length) {
                LoggerFactory.getLogger("second_roll")
                        .info(
                                "{} arrives after {} ticks, {} blocks away",
                                now.move(),
                                at[3],
                                now.blocks() + CLOSER[at[5]]);
                at[1] = 0;
                at[5] = 0;
                if (++at[0] == moves.size()) {
                    place.check(wrong.isEmpty(), "Otherwise than meant: " + wrong);
                    place.end();
                }
            }
        });
    }
}
