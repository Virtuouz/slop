package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Stamina;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A player's presses, from the message to the blade, with moves that only these tests have. At two
 * swings a second a node of the light one takes 20 ticks, and presses count in its last four.
 */
public final class KeysGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final double HOE = 3;
    private static final double PICKAXE = 2.8;

    private static final Set<UUID> HELD = new HashSet<>();
    private static final Set<UUID> DOWNED = new HashSet<>();
    private static final Map<UUID, List<String>> COMBOS = new HashMap<>();

    static {
        Held.when(player -> HELD.contains(player.getUUID()));
        Downed.when(player -> DOWNED.contains(player.getUUID()));
        CombatSignals.COMBO.register((player, last, full) ->
                COMBOS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>())
                        .add(full + (last == null ? " none" : "")));
    }

    /** One test's player, a husk in front of them, and what came of the presses. */
    private static final class Fight {
        final GameTestHelper helper;
        final ServerPlayer player;
        final Connection connection;
        final Mob husk;
        final Caught caught;
        // Each action once: its node, and how many ticks after the fight began.
        final List<String> nodes = new ArrayList<>();
        long begun;
        int number;
        private int seen;

        Fight(GameTestHelper helper, Item item, double base) {
            this.helper = helper;
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                }
            }
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "keys-test"), false);
            player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 spot = helper.absoluteVec(PLAYER);
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            answerTeleports(channel);
            player.setYHeadRot(0);
            player.setOnGround(true);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
            player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(base);
            husk = helper.spawnWithNoFreeWill(EntityType.HUSK, PLAYER.add(0, 0, 1.4));
            husk.setNoAi(true);
            caught = Caught.of(player);
            begun = now();
        }

        /** As their game does. Until then no step moves them. */
        private void answerTeleports(EmbeddedChannel channel) {
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                if (message instanceof ClientboundPlayerPositionPacket packet) {
                    player.connection.handleAcceptTeleportPacket(
                            new ServerboundAcceptTeleportationPacket(packet.getId()));
                }
            }
        }

        long now() {
            return player.server.getTickCount();
        }

        long since() {
            return now() - begun;
        }

        boolean send(InputMessage.Kind kind, Steering held) {
            return PlayerMoves.input(player, new InputMessage(++number, kind, held.code()));
        }

        /** Down and up again within a tick. Returns whether it counted. */
        boolean tap(Steering held) {
            return send(InputMessage.Kind.PRESS, held)
                    && (Weapon.of(player).orElseThrow().moves().heavy().isEmpty()
                            || send(InputMessage.Kind.RELEASE, held));
        }

        boolean tap() {
            return tap(Steering.NONE);
        }

        Run run() {
            return Engine.of(player).orElse(null);
        }

        void expectNode(String node) {
            Run run = run();
            String is = run == null ? "none" : run.node();
            helper.assertTrue(is.equals(node), "At " + since() + ": " + is + ", not " + node);
        }

        void expectSlowed(boolean slowed) {
            helper.assertTrue(
                    player.getAttribute(Attributes.MOVEMENT_SPEED).hasModifier(Swings.SLOW)
                            == slowed,
                    "Slowed at " + since() + ": " + !slowed);
        }

        /** A move that was broken off leaves nothing behind, and the next one begins anew. */
        void expectOver() {
            expectNode("none");
            expectSlowed(false);
        }

        /** Writes down each action. */
        void watch() {
            helper.onEachTick(() -> {
                Run run = run();
                if (run != null && run.action() != seen) {
                    seen = run.action();
                    nodes.add(run.node() + " " + Math.round(run.start() - begun));
                }
            });
        }

        void after(int ticks, Runnable step) {
            helper.runAfterDelay(ticks, step);
        }

        void end() {
            if (!player.hasDisconnected()) {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        }
    }

    private static Fight fight(GameTestHelper helper) {
        return new Fight(helper, Items.GOLDEN_HOE, HOE + 2);
    }

    /** Clicks for so long, and then looks how often a light combo ended, and how. */
    private static void combos(
            GameTestHelper helper,
            int clicks,
            java.util.function.Consumer<Fight> then,
            String... ends) {
        Fight fight = fight(helper);
        for (int tick = 0; tick < clicks; tick++) {
            fight.after(tick, fight::tap);
        }
        fight.after(clicks, () -> then.accept(fight));
        fight.after(
                clicks + 50,
                () -> {
                    List<String> ended = COMBOS.getOrDefault(fight.player.getUUID(), List.of());
                    helper.assertTrue(ended.equals(List.of(ends)), "Combos ended: " + ended);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFullComboOfMovesIsToldOfOnce(GameTestHelper helper) {
        combos(helper, 42, fight -> {}, "true");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboOfMovesThatIsLeftIsBroken(GameTestHelper helper) {
        combos(helper, 22, fight -> {}, "false");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboOfMovesThatHitsNobodyIsBroken(GameTestHelper helper) {
        combos(helper, 1, fight -> fight.husk.discard(), "false none");
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anotherWeaponBreaksAComboOfMoves(GameTestHelper helper) {
        combos(helper, 22, fight -> fight.player.getInventory().selected = 4, "false");
    }

    /** Clicking all the time: only the one near a node's end counts, and leads on. */
    private static void combo(GameTestHelper helper, double speed, int length) {
        Fight fight = new Fight(helper, Items.GOLDEN_HOE, HOE + speed);
        fight.watch();
        IntStream.range(0, 4 * length - 2)
                .forEach(tick -> {
                    if (tick == 0) {
                        helper.assertTrue(fight.tap(), "The first press was refused");
                    } else {
                        fight.after(tick, fight::tap);
                    }
                });
        fight.after(
                4 * length - 1,
                () -> {
                    List<String> nodes =
                            List.of(
                                    "one 0",
                                    "two " + length,
                                    "three " + 2 * length,
                                    "one " + 3 * length);
                    helper.assertTrue(fight.nodes.equals(nodes), "Nodes: " + fight.nodes);
                    List<String> blows =
                            List.of(
                                    "onea", "oneb", "twoa", "twob", "threea", "threeb", "onea",
                                    "oneb");
                    helper.assertTrue(
                            fight.caught.blows().equals(blows), "Blows: " + fight.caught.blows());
                    for (Caught.Strike strike : fight.caught.strikes) {
                        Run run = strike.run();
                        Graph.Blow blow =
                                run.part().blows().stream()
                                        .filter(b -> b.id().equals(strike.blow()))
                                        .findFirst()
                                        .orElseThrow();
                        helper.assertTrue(
                                strike.tick() > run.time(blow.at().first())
                                        && strike.tick() < run.time(blow.at().end()) + 1,
                                strike.blow() + " at " + (strike.tick() - fight.begun));
                    }
                    // Every click of the first round hurt, so the second is worth more.
                    List<Long> factors =
                            fight.caught.strikes.stream()
                                    .map(strike -> Math.round(strike.doing().factor() * 100))
                                    .toList();
                    helper.assertTrue(
                            factors.equals(List.of(100L, 100L, 100L, 100L, 100L, 100L, 110L, 110L)),
                            "Factors: " + factors);
                    List<Integer> clicks =
                            fight.caught.strikes.stream()
                                    .map(strike -> strike.doing().click())
                                    .toList();
                    helper.assertTrue(
                            clicks.equals(List.of(1, 1, 2, 2, 3, 3, 1, 1)), "Clicks: " + clicks);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboFromTheKeys(GameTestHelper helper) {
        combo(helper, 2, 20);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void aComboWithASlowWeapon(GameTestHelper helper) {
        combo(helper, 1, 40);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aComboWithAFastWeapon(GameTestHelper helper) {
        combo(helper, 4, 10);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void oneClickThatHurtsNobodySpoilsTheFullCombo(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        IntStream.range(1, 78).forEach(tick -> fight.after(tick, fight::tap));
        fight.after(21, () -> fight.caught.hurts = false);
        fight.after(41, () -> fight.caught.hurts = true);
        fight.after(
                75,
                () -> {
                    helper.assertTrue(
                            fight.caught.strikes.size() == 8, "Blows: " + fight.caught.blows());
                    helper.assertTrue(
                            fight.caught.strikes.getLast().doing().factor() == 1,
                            "It counted as full");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPressShortlyAfterTheEndGoesOn(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.watch();
        fight.tap();
        fight.after(
                28,
                () -> {
                    fight.expectOver();
                    fight.tap();
                    fight.expectNode("two");
                    helper.assertTrue(fight.run().action() == 2, "Action " + fight.run().action());
                });
        // The second is over at 48, and its links count until 58.
        fight.after(
                60,
                () -> {
                    fight.tap();
                    fight.expectNode("one");
                    helper.assertTrue(fight.run().action() == 3, "Action " + fight.run().action());
                    fight.end();
                });
    }

    private static void wayIn(Fight fight, String node) {
        fight.helper.assertTrue(fight.tap(), "The press was refused");
        fight.expectNode(node);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfASprint(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.player.setSprinting(true);
        wayIn(fight, "dash");
        fight.end();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfTheAirButNotJustAboveTheGround(GameTestHelper helper) {
        Fight fight = fight(helper);
        Vec3 up = fight.player.position().add(0, 1.2, 0);
        fight.player.teleportTo(up.x, up.y, up.z);
        fight.player.setOnGround(false);
        wayIn(fight, "drop");
        Fight low = fight(helper);
        Vec3 step = low.player.position().add(0, 0.4, 0);
        low.player.teleportTo(step.x, step.y, step.z);
        low.player.setOnGround(false);
        wayIn(low, "one");
        low.player.server.getPlayerList().remove(low.player);
        fight.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfARollOnlyOnce(GameTestHelper helper) {
        Fight fight = fight(helper);
        helper.assertTrue(Rolls.roll(fight.player, 1, 0, 2), "Roll refused");
        int over = (int) Math.ceil(Rolls.endsAt(fight.player) - fight.now());
        // Within the grace of a click: it waits for the roll's end.
        fight.after(
                over - 2,
                () -> {
                    fight.tap();
                    fight.expectNode("none");
                });
        fight.after(over + 1, () -> fight.expectNode("rise"));
        fight.after(over + 2, () -> Engine.stop(fight.player));
        fight.after(
                over + 3,
                () -> {
                    wayIn(fight, "one");
                    fight.end();
                });
    }

    /** A click counts from 4 ticks before a roll's end, and 3 more are kept for a late line. */
    private static void beforeARollEnds(GameTestHelper helper, int ticks, boolean counts) {
        Fight fight = fight(helper);
        helper.assertTrue(Rolls.roll(fight.player, 1, 0, 2), "Roll refused");
        double end = Rolls.endsAt(fight.player);
        int over = (int) Math.ceil(end - fight.now());
        fight.after(
                over - ticks,
                () ->
                        helper.assertTrue(
                                fight.tap() == counts,
                                ticks + " ticks before, it counts: " + !counts));
        fight.after(over - 1, () -> fight.expectNode("none"));
        fight.after(
                over + 1,
                () -> {
                    fight.expectNode(counts ? "rise" : "none");
                    if (counts) {
                        double start = fight.run().start();
                        helper.assertTrue(
                                start >= end && start < end + 1, "At " + start + ", not " + end);
                    }
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickSevenTicksBeforeARollEndsWaitsForThat(GameTestHelper helper) {
        beforeARollEnds(helper, 7, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickEightTicksBeforeARollEndsIsRefused(GameTestHelper helper) {
        beforeARollEnds(helper, 8, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfAPerfectBlock(GameTestHelper helper) {
        Fight fight = fight(helper);
        CombatSignals.PERFECT_BLOCK
                .invoker()
                .onBlock(fight.player, fight.player.damageSources().mobAttack(fight.husk), 4);
        wayIn(fight, "answer");
        fight.end();
    }

    /** A press counts from 16 on, and the next node begins at 20, however early the press came. */
    private static void early(GameTestHelper helper, int ticks, boolean counts) {
        Fight fight = fight(helper);
        fight.watch();
        fight.tap();
        fight.after(
                16 - ticks,
                () ->
                        helper.assertTrue(
                                fight.tap() == counts,
                                ticks + " ticks early, it counts: " + !counts));
        fight.after(
                23,
                () -> {
                    List<String> nodes = counts ? List.of("one 0", "two 20") : List.of("one 0");
                    helper.assertTrue(fight.nodes.equals(nodes), "Nodes: " + fight.nodes);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickTwoTicksEarlyIsKept(GameTestHelper helper) {
        early(helper, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickThreeTicksEarlyIsKept(GameTestHelper helper) {
        early(helper, 3, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aClickFourTicksEarlyIsKept(GameTestHelper helper) {
        early(helper, 4, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sixTickBuffer(GameTestHelper helper) {
        early(helper, 6, true);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outsideBuffer(GameTestHelper helper) {
        early(helper, 7, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theKeysAtThePressSteer(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        fight.after(18, fight::tap);
        fight.after(38, () -> fight.tap(Steering.of(1.0, 0)));
        fight.after(
                50,
                () -> {
                    fight.expectNode("three");
                    helper.assertTrue(
                            fight.run().steered() == StepWay.FORWARD,
                            "Steered " + fight.run().steered());
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void holdingBeginsTheHeavyMoveAndItIsPaid(GameTestHelper helper) {
        Fight fight = fight(helper);
        double full = Stamina.get(fight.player);
        helper.assertTrue(fight.send(InputMessage.Kind.PRESS, Steering.NONE), "Refused");
        // A game that says so too early gains nothing.
        fight.after(1, () -> fight.send(InputMessage.Kind.HOLD, Steering.NONE));
        fight.after(4, () -> fight.expectNode("none"));
        fight.after(
                6,
                () -> {
                    fight.expectNode("heavy");
                    helper.assertTrue(
                            Stamina.get(fight.player) < full,
                            "Stamina " + Stamina.get(fight.player));
                    fight.expectSlowed(true);
                });
        fight.after(
                36,
                () -> {
                    helper.assertTrue(
                            fight.caught.blows().equals(List.of("h")),
                            "Blows: " + fight.caught.blows());
                    helper.assertTrue(fight.caught.strikes.getFirst().doing().heavy(), "Not heavy");
                    fight.expectOver();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoIsTiredHasNoHeavyMove(GameTestHelper helper) {
        Fight fight = fight(helper);
        Stamina.spend(fight.player, Stamina.get(fight.player) - 1);
        fight.send(InputMessage.Kind.PRESS, Steering.NONE);
        fight.after(5, () -> fight.send(InputMessage.Kind.HOLD, Steering.NONE));
        fight.after(
                8,
                () -> {
                    fight.expectOver();
                    fight.end();
                });
    }

    /** Nothing follows on a heavy press after the light move, so the heavy one begins. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPressThatLedNowhereBeginsAnew(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.watch();
        fight.tap();
        // The light move has no link for holding.
        fight.after(16, () -> fight.send(InputMessage.Kind.PRESS, Steering.NONE));
        fight.after(21, () -> fight.send(InputMessage.Kind.HOLD, Steering.NONE));
        fight.after(
                24,
                () -> {
                    fight.expectNode("heavy");
                    helper.assertTrue(
                            fight.nodes.equals(List.of("one 0", "heavy 21")),
                            "Nodes: " + fight.nodes);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLeapThatNeverLandsEndsAndTakesNoPress(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.STONE_HOE, 4);
        fight.watch();
        helper.assertTrue(fight.tap(), "Refused");
        fight.expectNode("up");
        fight.after(5, () -> helper.assertFalse(fight.tap(), "A press counted in a leap"));
        // It never comes down.
        fight.after(
                12,
                () -> {
                    fight.expectOver();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anEarlyRollEndsItAtOnce(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        fight.expectSlowed(true);
        // The first blow comes at 2, and until one tick before it nothing is committed.
        fight.after(
                5,
                () -> {
                    helper.assertTrue(Rolls.roll(fight.player, 1, 0, 2), "Roll refused");
                    helper.assertTrue(Rolls.isRolling(fight.player), "It doesn't roll yet");
                });
        fight.after(
                7,
                () -> {
                    fight.expectOver();
                    helper.assertTrue(
                            fight.caught.blows().equals(List.of("onea")),
                            "Blows: " + fight.caught.blows());
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aRollWaitsForABlowThatIsAboutToLand(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        // The second blow cuts from 8 to 10.
        fight.after(
                7,
                () -> {
                    helper.assertTrue(Rolls.roll(fight.player, 1, 0, 2), "Roll refused");
                    helper.assertFalse(Rolls.isRolling(fight.player), "It rolls already");
                    helper.assertFalse(Rolls.roll(fight.player, 2, 0, 2), "Two rolls");
                });
        fight.after(
                12,
                () -> {
                    helper.assertTrue(
                            fight.caught.blows().equals(List.of("onea", "oneb")),
                            "Blows: " + fight.caught.blows());
                    helper.assertTrue(Rolls.isRolling(fight.player), "It never rolled");
                    fight.expectOver();
                });
        fight.after(
                40,
                () -> {
                    // A roll forgets the combo.
                    fight.tap();
                    fight.expectNode("one");
                    fight.end();
                });
    }

    /** Another weapon ends the move, but strikes no sooner for it. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anotherWeaponEndsItAndWaitsItsTimeOut(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.player.getInventory().setItem(1, new ItemStack(Items.IRON_SWORD));
        fight.player.getInventory().setItem(2, new ItemStack(Items.GOLDEN_HOE));
        fight.tap();
        fight.after(5, () -> fight.player.getInventory().selected = 1);
        fight.after(
                7,
                () -> {
                    fight.expectOver();
                    helper.assertFalse(Swings.attack(fight.player, 1, 0), "It struck too soon");
                });
        fight.after(
                8,
                () -> {
                    fight.player.getInventory().selected = 2;
                    fight.tap();
                    fight.expectNode("none");
                });
        // The press waited, and it is a new combo.
        fight.after(
                22,
                () -> {
                    fight.expectNode("one");
                    helper.assertTrue(
                            fight.run().start() - fight.begun >= 20,
                            "It began at " + (fight.run().start() - fight.begun));
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void deathEndsIt(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        fight.after(5, () -> fight.player.setHealth(0));
        fight.after(
                7,
                () -> {
                    fight.expectOver();
                    helper.assertFalse(fight.tap(), "The dead strike");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void leavingEndsIt(GameTestHelper helper) {
        Fight fight = fight(helper);
        Fight removed = fight(helper);
        fight.tap();
        removed.tap();
        fight.after(
                5,
                () -> {
                    ServerPlayConnectionEvents.DISCONNECT
                            .invoker()
                            .onPlayDisconnect(fight.player.connection, fight.player.server);
                    fight.expectOver();
                    // Taken out without a word, as other mods do.
                    helper.getLevel().getServer().getPlayerList().remove(removed.player);
                });
        fight.after(
                7,
                () -> {
                    removed.expectOver();
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherDimensionEndsIt(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.tap();
        fight.after(
                5,
                () -> {
                    ServerLevel nether = fight.player.server.getLevel(Level.NETHER);
                    fight.player.teleportTo(nether, 0, 100, 0, 0, 0);
                });
        fight.after(
                7,
                () -> {
                    fight.expectOver();
                    fight.end();
                });
    }

    private static void state(GameTestHelper helper, Set<UUID> in) {
        Fight fight = fight(helper);
        fight.tap();
        fight.after(5, () -> in.add(fight.player.getUUID()));
        fight.after(
                7,
                () -> {
                    fight.expectOver();
                    helper.assertFalse(fight.tap(), "It strikes all the same");
                    in.remove(fight.player.getUUID());
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beingHeldEndsIt(GameTestHelper helper) {
        state(helper, HELD);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void beingDownedEndsIt(GameTestHelper helper) {
        state(helper, DOWNED);
    }

    /** Neither today's swing nor vanilla's own attack acts for a weapon with moves. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyTheMoveActsOnAPress(GameTestHelper helper) {
        Fight fight = fight(helper);
        helper.assertFalse(Swings.attack(fight.player, 1, 0), "Today's swing began");
        float before = fight.husk.getHealth();
        fight.player.connection.handleInteract(
                ServerboundInteractPacket.createAttackPacket(fight.husk, false));
        helper.assertTrue(fight.husk.getHealth() == before, "Vanilla's attack hurt");
        fight.tap();
        helper.assertFalse(Swings.attack(fight.player, 2, 0), "Today's swing began in a move");
        helper.assertTrue(
                io.github.virtuouz.slop.combat.impl.Blocks.raise(fight.player, 1),
                "Guard refused during a move");
        fight.end();
    }

    /** The heavy move is missing, so the weapon keeps all of its swings. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aMissingMoveLeavesTheSwings(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.STONE_PICKAXE, PICKAXE + 2);
        helper.assertTrue(Weapon.of(fight.player).isEmpty(), "It fights with moves");
        helper.assertFalse(fight.tap(), "A press counted");
        helper.assertTrue(Swings.attack(fight.player, 1, 0), "It doesn't swing");
        fight.end();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aPairStrikesWithBothHands(GameTestHelper helper) {
        Fight fight = fight(helper);
        fight.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.GOLDEN_HOE));
        helper.assertTrue(fight.tap(), "The press was refused");
        double end = fight.run().end() - fight.begun;
        fight.after(
                (int) Math.ceil(end) + 1,
                () -> {
                    helper.assertTrue(
                            fight.caught.blows().equals(List.of("onea", "oneb")),
                            "Blows: " + fight.caught.blows());
                    PlayerMoves.Doing doing = fight.caught.strikes.getFirst().doing();
                    helper.assertTrue(doing.pair().isPresent(), "No pair");
                    // One hand is empty: a different weapon, so no link.
                    fight.player.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
                    fight.tap();
                    fight.expectNode("one");
                    fight.end();
                });
    }

    /**
     * At ten swings a second the blow of one action strikes in the tick in which the next begins.
     * Each is asked about by its own run and keeps what it was worth.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void twoActionsThatMeetInOneTickKeepTheirFactors(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.GOLDEN_PICKAXE, PICKAXE + 10);
        fight.tap();
        fight.after(1, fight::tap);
        fight.after(
                3,
                () -> {
                    Caught.Strike first = fight.caught.strikes.getFirst();
                    Run next = fight.run();
                    helper.assertTrue(
                            next != null
                                    && next.action() == first.run().action() + 1
                                    && next.start() == first.run().end()
                                    && Math.ceil(next.start()) == first.tick(),
                            "Struck at "
                                    + (first.tick() - fight.begun)
                                    + ", next "
                                    + (next == null ? "missing" : next.start() - fight.begun));
                    double was =
                            PlayerMoves.doing(fight.player, first.run()).orElseThrow().factor();
                    double is = PlayerMoves.doing(fight.player, next).orElseThrow().factor();
                    helper.assertTrue(
                            was == 1 && Math.abs(is - 1.1) < 1.0E-9, was + " and then " + is);
                    fight.end();
                });
    }
}
