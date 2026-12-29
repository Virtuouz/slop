package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.impl.trait.TraitMessage;
import io.github.virtuouz.slop.core.impl.trait.Traits;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/**
 * The metals of the plan with the combat engine. Whoever has one fights beside somebody with the
 * same plain sword who does the same, and what counts is how much more or less each hit does.
 */
public final class TraitGameTest implements FabricGameTest {
    // New players can't be hurt for this long, so nothing begins before.
    private static final int READY = 62;
    // Longer than a sword's swings and short of the combo's end.
    private static final int NEXT = 17;
    private static final int HIT = 2;

    private static final Map<UUID, List<Boolean>> COMBOS = new HashMap<>();
    // What each blow did, before armor, by who took it.
    private static final Map<LivingEntity, List<Float>> TOOK = new HashMap<>();

    private static final Map<LivingEntity, Integer> HITS = new HashMap<>();

    static {
        CombatSignals.HIT.register(
                (attacker, target, damage, heavy, swing) -> HITS.merge(target, 1, Integer::sum));
        CombatSignals.COMBO.register((player, last, full) ->
                COMBOS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(full));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> {
            if (TOOK.containsKey(entity)) {
                TOOK.get(entity).add(amount);
            }
            return true;
        });
    }

    /** One player with an enemy of their own. */
    private static final class Lane {
        final GameTestHelper helper;
        final ServerPlayer player;
        final Mob enemy;
        int number;
        int rolls;

        Lane(GameTestHelper helper, double x, ItemStack weapon) {
            this(helper, x, weapon, new GameProfile(UUID.randomUUID(), "trait-test"));
        }

        Lane(GameTestHelper helper, double x, ItemStack weapon, GameProfile profile) {
            this.helper = helper;
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 spot = helper.absoluteVec(new Vec3(x, 2, 1.5));
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            player.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            player.setOnGround(true);
            enemy = helper.spawnWithNoFreeWill(EntityType.CREEPER, new Vec3(x, 2, 3.5));
            enemy.setNoAi(true);
            enemy.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            enemy.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            enemy.setHealth(1000);
            TOOK.put(enemy, new ArrayList<>());
        }

        void swing(Mob... targets) {
            helper.assertTrue(Swings.attack(player, ++number, 0), "Swing refused");
            int swing = number;
            List<Integer> ids = Arrays.stream(targets).map(Mob::getId).toList();
            helper.runAfterDelay(HIT, () -> Swings.hits(player, swing, ids));
        }

        void swing() {
            swing(enemy);
        }

        boolean roll() {
            return Rolls.roll(player, ++rolls, 1, 0);
        }

        /** Hurt by somebody. */
        void hurt() {
            player.invulnerableTime = 0;
            helper.assertTrue(player.hurt(player.damageSources().mobAttack(enemy), 1), "Not hurt");
        }

        List<Float> took() {
            return TOOK.get(enemy);
        }

        List<Boolean> combos() {
            return COMBOS.getOrDefault(player.getUUID(), List.of());
        }

        void leave() {
            TOOK.remove(enemy);
            HITS.remove(enemy);
            if (!player.hasDisconnected()) {
                player.server.getPlayerList().remove(player);
            }
        }
    }

    /** A lane with the metal and one with the plain sword, which do the same. */
    private static final class Pair {
        final GameTestHelper helper;
        final Lane metal;
        final Lane plain;

        Pair(GameTestHelper helper, ItemStack weapon) {
            this(helper, weapon, SwingingSword.stack());
        }

        Pair(GameTestHelper helper, ItemStack weapon, ItemStack plain) {
            this.helper = helper;
            metal = new Lane(helper, 1.5, weapon);
            this.plain = new Lane(helper, 5.5, plain);
        }

        void at(int tick, java.util.function.Consumer<Lane> does) {
            helper.runAfterDelay(
                    READY + tick,
                    () -> {
                        does.accept(metal);
                        does.accept(plain);
                    });
        }

        /** Swings one after another from this tick. */
        void swings(int from, int count) {
            for (int i = 0; i < count; i++) {
                at(from + i * NEXT, Lane::swing);
            }
        }

        void then(int tick, Runnable check) {
            helper.runAfterDelay(READY + tick, check);
        }

        void end(int tick, double... factors) {
            then(
                    tick,
                    () -> {
                        expect(factors);
                        metal.leave();
                        plain.leave();
                        helper.succeed();
                    });
        }

        void expect(double... factors) {
            List<Float> one = metal.took();
            List<Float> other = plain.took();
            helper.assertTrue(
                    one.size() == factors.length && other.size() == factors.length,
                    "Hits: " + one + " and " + other);
            for (int i = 0; i < factors.length; i++) {
                double factor = one.get(i) / other.get(i);
                helper.assertTrue(
                        Math.abs(factor - factors[i]) < 0.001,
                        "Hit " + (i + 1) + " does " + factor + ", not " + factors[i]);
            }
        }
    }

    private static ItemStack sword(String metal) {
        return TestMetals.of(SwingingSword.stack().getItem(), metal);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void cobaltHitsHarderOnceAfterARoll(GameTestHelper helper) {
        Pair pair = new Pair(helper, sword("cobalt"));
        pair.swings(0, 1);
        pair.at(20, lane -> helper.assertTrue(lane.roll(), "Roll refused"));
        pair.swings(30, 2);
        pair.end(30 + 2 * NEXT, 0.9, 1.4, 0.9);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void bloodironGrowsWithEachHitAndLosesItAllToOne(GameTestHelper helper) {
        Pair pair = new Pair(helper, sword("bloodiron"));
        double step = 0.35 / 8;
        pair.swings(0, 4);
        pair.then(
                3 * NEXT + 8,
                () -> {
                    List<TraitMessage.Shown> shown = Traits.shown(pair.metal.player);
                    helper.assertTrue(
                            shown.size() == 1 && shown.getFirst().level() == 4,
                            "Others see " + shown);
                    helper.assertTrue(
                            Traits.shown(pair.plain.player).isEmpty(), "A plain sword shows some");
                });
        pair.at(3 * NEXT + 9, Lane::hurt);
        pair.then(
                3 * NEXT + 15,
                () -> helper.assertTrue(Traits.shown(pair.metal.player).isEmpty(), "Still shown"));
        pair.swings(4 * NEXT, 1);
        pair.end(5 * NEXT, 0.9, 0.9 + step, 0.9 + 2 * step, 0.9 + 3 * step, 0.9);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void wrathsteelTakesMoreTheLongerItsStreak(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("wrathsteel"));
        float[] lost = new float[2];
        for (int i = 0; i < 7; i++) {
            helper.runAfterDelay(READY + i * NEXT, lane::swing);
        }
        helper.runAfterDelay(
                READY + 6 * NEXT + 8,
                () -> {
                    for (int i = 0; i < 2; i++) {
                        lane.player.setHealth(20);
                        lane.player.invulnerableTime = 0;
                        lane.player.hurt(lane.player.damageSources().mobAttack(lane.enemy), 5);
                        lost[i] = 20 - lane.player.getHealth();
                    }
                    // Half of its streak, and nothing once that blow took it.
                    helper.assertTrue(
                            Math.abs(lost[0] / lost[1] - 1.1) < 0.005,
                            "Lost " + lost[0] + " and then " + lost[1]);
                    lane.leave();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void enderiteGivesBackWhatAFullComboStored(GameTestHelper helper) {
        Pair pair = new Pair(helper, sword("enderite"));
        pair.swings(0, 3);
        pair.then(
                3 * NEXT,
                () -> {
                    List<Float> one = pair.metal.took();
                    List<Float> other = pair.plain.took();
                    helper.assertTrue(
                            one.size() == 4 && other.size() == 3, "Hits: " + one + ", " + other);
                    float all = 0;
                    for (int i = 0; i < 3; i++) {
                        all += other.get(i);
                        helper.assertTrue(
                                Math.abs(one.get(i) / other.get(i) - 0.7) < 0.005,
                                "Hit " + i + " does " + one);
                    }
                    helper.assertTrue(
                            Math.abs(one.get(3) / (all * 0.3 * 1.15) - 1) < 0.005,
                            "Released " + one.get(3) + " of " + all);
                    // It sets off nothing, so no other trait and no effect gains from it.
                    helper.assertTrue(
                            HITS.get(pair.metal.enemy) == 3, "Hits " + HITS.get(pair.metal.enemy));
                    helper.assertTrue(
                            pair.metal.combos().equals(List.of(true)),
                            "Combos: " + pair.metal.combos());
                    pair.metal.leave();
                    pair.plain.leave();
                    helper.succeed();
                });
    }

    /** What is released meets armor as any other blow does. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void armorHoldsBackWhatIsReleased(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("enderite"));
        lane.enemy.getAttribute(Attributes.ARMOR).setBaseValue(20);
        lane.enemy.getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(8);
        for (int i = 0; i < 3; i++) {
            helper.runAfterDelay(READY + i * NEXT, lane::swing);
        }
        helper.runAfterDelay(
                READY + 3 * NEXT,
                () -> {
                    double all = lane.took().stream().mapToDouble(taken -> taken).sum();
                    double lost = 1000 - lane.enemy.getHealth();
                    helper.assertTrue(
                            lane.took().size() == 4 && lost > 0 && lost < all * 0.5,
                            "Lost " + lost + " of " + lane.took());
                    lane.leave();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aBrokenComboLosesWhatWasStored(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("enderite"));
        // Two hits and a miss. Then a whole combo, which releases only its own.
        helper.runAfterDelay(READY, lane::swing);
        helper.runAfterDelay(READY + NEXT, lane::swing);
        helper.runAfterDelay(READY + 2 * NEXT, () -> lane.swing(new Mob[0]));
        for (int i = 3; i < 6; i++) {
            helper.runAfterDelay(READY + i * NEXT, lane::swing);
        }
        helper.runAfterDelay(
                READY + 6 * NEXT,
                () -> {
                    List<Float> took = lane.took();
                    helper.assertTrue(took.size() == 6, "Hits: " + took);
                    double stored = (took.get(2) + took.get(3) + took.get(4)) / 0.7 * 0.3;
                    helper.assertTrue(
                            Math.abs(took.get(5) / (stored * 1.15) - 1) < 0.005,
                            "Released " + took.get(5) + " of " + stored);
                    helper.assertTrue(
                            lane.combos().equals(List.of(false, true)), "Combos: " + lane.combos());
                    lane.leave();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void starmetalsShadowRepeatsTheLastBlowOnce(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("starmetal"));
        helper.runAfterDelay(READY, lane::swing);
        helper.runAfterDelay(READY + 15, () -> helper.assertTrue(lane.roll(), "Roll refused"));
        helper.runAfterDelay(
                READY + 30,
                () -> {
                    List<Float> took = lane.took();
                    helper.assertTrue(
                            took.size() == 2 && Math.abs(took.get(1) / took.get(0) - 0.5) < 0.005,
                            "Hits: " + took);
                });
        // Nothing new to repeat.
        helper.runAfterDelay(READY + 50, () -> helper.assertTrue(lane.roll(), "Roll refused"));
        helper.runAfterDelay(
                READY + 75,
                () -> {
                    helper.assertTrue(lane.took().size() == 2, "Repeated twice " + lane.took());
                    lane.leave();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void eclipseOreGrowsWithWhatIsLostAndHealsHalf(GameTestHelper helper) {
        Pair pair = new Pair(helper, sword("eclipse_ore"));
        pair.at(0, lane -> lane.player.setHealth(10));
        pair.swings(0, 1);
        pair.at(10, lane -> lane.player.heal(4));
        pair.then(
                11,
                () -> {
                    float one = pair.metal.player.getHealth();
                    float other = pair.plain.player.getHealth();
                    helper.assertTrue(one == 12 && other == 14, "Healed to " + one + ", " + other);
                });
        pair.end(12, 0.9 + 0.6 * 0.5);
    }

    /** When each of these requests is answered with a roll. */
    private static List<Integer> rolls(Lane lane, int ticks, List<Integer> done) {
        for (int tick = 0; tick < ticks; tick++) {
            int now = tick;
            lane.helper.runAfterDelay(
                    READY + tick,
                    () -> {
                        if (lane.roll()) {
                            done.add(now);
                        }
                    });
        }
        return done;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wraithsteelRollsTwiceAndThenRestsForBoth(GameTestHelper helper) {
        Lane wraith = new Lane(helper, 1.5, sword("wraithsteel"));
        Lane plain = new Lane(helper, 5.5, SwingingSword.stack());
        List<Integer> twice = rolls(wraith, 45, new ArrayList<>());
        List<Integer> once = rolls(plain, 45, new ArrayList<>());
        helper.runAfterDelay(
                READY + 46,
                () -> {
                    helper.assertTrue(twice.equals(List.of(0, 8, 32, 40)), "Rolled at " + twice);
                    helper.assertTrue(once.equals(List.of(0, 16, 32)), "Rolled at " + once);
                    wraith.leave();
                    plain.leave();
                    helper.succeed();
                });
    }

    /** The first protects for six ticks, then there is a gap, and the second for three. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theSecondRollProtectsForHalfAsLong(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("wraithsteel"));
        List<Integer> safe = new ArrayList<>();
        for (int tick = 0; tick < 16; tick++) {
            int now = tick;
            helper.runAfterDelay(
                    READY + tick,
                    () -> {
                        if (now == 0 || now == 8) {
                            helper.assertTrue(lane.roll(), "Roll refused at " + now);
                        }
                        lane.player.invulnerableTime = 0;
                        lane.player.setHealth(20);
                        if (!lane.player.hurt(
                                lane.player.damageSources().mobAttack(lane.enemy), 1)) {
                            safe.add(now);
                        }
                    });
        }
        helper.runAfterDelay(
                READY + 17,
                () -> {
                    helper.assertTrue(
                            safe.equals(List.of(0, 1, 2, 3, 4, 5, 6, 8, 9, 10, 11)),
                            "Safe at " + safe);
                    lane.leave();
                    helper.succeed();
                });
    }

    /** Blade and handle count by their share, and different metals add up. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void metalsMixByTheirShares(GameTestHelper helper) {
        ItemStack mixed =
                TestMetals.of(
                        SwingingSword.stack().getItem(),
                        Map.of("cobalt", 2.0 / 3, "eclipse_ore", 1.0 / 3));
        Pair pair = new Pair(helper, mixed);
        pair.at(0, lane -> lane.player.setHealth(10));
        pair.at(0, lane -> helper.assertTrue(lane.roll(), "Roll refused"));
        pair.swings(12, 1);
        pair.end(20, 1 + 0.4 * 2 / 3 + 0.2 / 3);
    }

    /** A quarter of it for each piece, beside a plain sword. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void armorCountsAQuarterForEachPiece(GameTestHelper helper) {
        Pair pair = new Pair(helper, SwingingSword.stack());
        pair.metal.player.setItemSlot(
                EquipmentSlot.CHEST, TestMetals.of(Items.IRON_CHESTPLATE, "bloodiron"));
        pair.metal.player.setItemSlot(
                EquipmentSlot.LEGS, TestMetals.of(Items.IRON_LEGGINGS, "bloodiron"));
        pair.swings(0, 2);
        pair.end(2 * NEXT, 1, 1 + 0.08 / 8 / 2);
    }

    /** Each hand strikes with its own metals, and a swing of both is one hit for a streak. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void aPairStrikesWithEachWeaponsOwnMetal(GameTestHelper helper) {
        // Two swords in two hands still swing.
        Pair pair =
                new Pair(
                        helper,
                        TestMetals.of(Items.DIAMOND_SWORD, "bloodiron"),
                        new ItemStack(Items.DIAMOND_SWORD));
        pair.metal.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_SWORD));
        pair.plain.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_SWORD));
        pair.swings(0, 2);
        pair.then(
                2 * NEXT,
                () -> {
                    List<TraitMessage.Shown> shown = Traits.shown(pair.metal.player);
                    helper.assertTrue(
                            shown.size() == 1 && shown.getFirst().level() == 2,
                            "Two swings count as " + shown);
                });
        // The hands take turns.
        pair.end(2 * NEXT + 1, 0.9, 1);
    }

    /** What was built up is gone, the new weapon waits, and the old one's price goes on. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void jumpingBetweenWeaponsGainsNothing(GameTestHelper helper) {
        Pair pair = new Pair(helper, sword("bloodiron"));
        for (Lane lane : List.of(pair.metal, pair.plain)) {
            lane.player.getInventory().setItem(1, SwingingSword.stack());
        }
        double step = 0.35 / 8;
        pair.swings(0, 2);
        pair.at(2 * NEXT - 3, lane -> lane.player.getInventory().selected = 1);
        // With the plain one, still at the price of the other.
        pair.swings(2 * NEXT, 1);
        pair.at(3 * NEXT - 3, lane -> lane.player.getInventory().selected = 0);
        // Back, for less than three seconds.
        pair.swings(3 * NEXT, 3);
        // And after them.
        pair.swings(3 * NEXT + 65, 2);
        pair.end(3 * NEXT + 65 + 2 * NEXT, 0.9, 0.9 + step, 0.9, 0.9, 0.9, 0.9, 0.9, 0.9 + step);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void nothingIsLeftAfterDeathOrRejoining(GameTestHelper helper) {
        Lane lane = new Lane(helper, 1.5, sword("bloodiron"));
        Lane other = new Lane(helper, 5.5, sword("bloodiron"));
        for (Lane each : List.of(lane, other)) {
            helper.runAfterDelay(READY, each::swing);
            helper.runAfterDelay(READY + NEXT, each::swing);
        }
        helper.runAfterDelay(
                READY + 2 * NEXT,
                () -> {
                    helper.assertTrue(!Traits.shown(lane.player).isEmpty(), "No streak");
                    lane.player.setHealth(0);
                    helper.assertTrue(!Traits.shown(other.player).isEmpty(), "No streak");
                    other.leave();
                    Lane back =
                            new Lane(
                                    helper, 5.5, sword("bloodiron"), other.player.getGameProfile());
                    // Without a real connection nobody tells the engine that they left, so it goes
                    // on
                    // counting.
                    back.number = other.number;
                    helper.runAfterDelay(
                            5,
                            () -> {
                                helper.assertTrue(
                                        Traits.shown(lane.player).isEmpty(), "Kept in death");
                                helper.assertTrue(
                                        Traits.shown(back.player).isEmpty(), "Kept while away");
                                back.swing();
                            });
                    helper.runAfterDelay(
                            15,
                            () -> {
                                List<TraitMessage.Shown> shown = Traits.shown(back.player);
                                helper.assertTrue(
                                        shown.size() == 1 && shown.getFirst().level() == 1,
                                        "After one hit " + shown);
                                lane.leave();
                                back.leave();
                                helper.succeed();
                            });
                });
    }

    /** Two in one crowd: each has a streak of their own, and a blow through three is one hit. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void eachOfAGroupCountsForThemselves(GameTestHelper helper) {
        Lane one = new Lane(helper, 2.5, sword("bloodiron"));
        Lane two = new Lane(helper, 3.5, sword("bloodiron"));
        helper.runAfterDelay(READY, () -> one.swing(one.enemy, two.enemy));
        helper.runAfterDelay(READY, () -> two.swing(one.enemy, two.enemy));
        helper.runAfterDelay(READY + NEXT, () -> one.swing(one.enemy, two.enemy));
        helper.runAfterDelay(READY + NEXT + 5, two::hurt);
        helper.runAfterDelay(
                READY + NEXT + 12,
                () -> {
                    helper.assertTrue(
                            Traits.shown(one.player).getFirst().level() == 2,
                            "The first: " + Traits.shown(one.player));
                    helper.assertTrue(
                            Traits.shown(two.player).isEmpty(),
                            "The second: " + Traits.shown(two.player));
                    one.leave();
                    two.leave();
                    helper.succeed();
                });
    }

    /** What ends a light combo, and that each is told of once. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void eachComboEndsOnce(GameTestHelper helper) {
        ItemStack sword = SwingingSword.stack();
        Lane waits = new Lane(helper, 1.5, sword.copy());
        Lane swaps = new Lane(helper, 3.5, sword.copy());
        Lane rolls = new Lane(helper, 5.5, sword.copy());
        for (Lane lane : List.of(waits, swaps, rolls)) {
            helper.runAfterDelay(READY, lane::swing);
        }
        helper.runAfterDelay(READY + 10, () -> swaps.player.getInventory().selected = 3);
        // A roll after the hit doesn't end it: the engine goes on with the second attack.
        helper.runAfterDelay(READY + 5, () -> helper.assertTrue(rolls.roll(), "Roll refused"));
        helper.runAfterDelay(READY + NEXT, rolls::swing);
        helper.runAfterDelay(READY + 2 * NEXT, rolls::swing);
        helper.runAfterDelay(
                READY + 12,
                () -> {
                    helper.assertTrue(
                            swaps.combos().equals(List.of(false)), "Swapped " + swaps.combos());
                    helper.assertTrue(waits.combos().isEmpty(), "Too soon " + waits.combos());
                });
        helper.runAfterDelay(
                READY + 150,
                () -> {
                    helper.assertTrue(
                            waits.combos().equals(List.of(false)), "Waited " + waits.combos());
                    helper.assertTrue(
                            swaps.combos().equals(List.of(false)), "Swapped " + swaps.combos());
                    helper.assertTrue(
                            rolls.combos().equals(List.of(true)), "Rolled " + rolls.combos());
                    waits.leave();
                    swaps.leave();
                    rolls.leave();
                    helper.succeed();
                });
    }
}
