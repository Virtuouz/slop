package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.TestCombatConfig;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.travel.Inbox;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.resources.ResourceLocation;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Abilities among a player's moves, from the message to the blade, with files that only these tests
 * have. At two swings a second a node of the combo takes 20 ticks and the ability's move 10. The
 * wooden hoe has five: 1 woven, 2 a finisher, 3 alone, 4 a state without a move, 5 woven again.
 */
public final class AbilityGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final double HOE = 3;
    static final int WOVEN = 1;
    static final int FINISHER = 2;
    static final int ALONE = 3;
    static final int BRACE = 4;
    static final int WOVEN_TOO = 5;

    private static final List<String> BEGUN = new ArrayList<>();
    // For each player, how each of their light combos ended: full or not.
    private static final Map<UUID, List<Boolean>> COMBOS = new HashMap<>();

    private static final List<Runnable> AFTER_MOVES = new ArrayList<>();

    static {
        // Game tests tick before the engine. Players send the next press between server ticks.
        ResourceLocation phase = id("after_abilities");
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, phase);
        ServerTickEvents.END_SERVER_TICK.register(
                phase,
                server -> {
                    AFTER_MOVES.forEach(Runnable::run);
                    AFTER_MOVES.clear();
                });
        Abilities.own(
                Abilities.NAMED,
                (registries, stack) ->
                        stack.is(Items.WOODEN_HOE)
                                ? List.of(
                                        id("finisher_cut"),
                                        id("alone_cut"),
                                        id("brace"),
                                        id("other_cut"))
                                : stack.is(Items.STICK)
                                        ? List.of(id("brace"), id("finisher_cut"))
                                        : stack.is(Items.BLAZE_POWDER)
                                                ? List.of(
                                                        id("linked"),
                                                        id("nowhere"),
                                                        id("air_cut"),
                                                        id("rage"),
                                                        id("note"))
                                                : List.of());
        CombatSignals.ABILITY.register(
                (player, ability) -> BEGUN.add(player.getUUID() + " " + ability.getPath()));
        CombatSignals.COMBO.register((player, last, full) ->
                COMBOS.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(full));
    }

    static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_combat_test", name);
    }

    /** One test's player, a husk in front of them, and what came of the presses. */
    private static final class Fight {
        final GameTestHelper helper;
        ServerPlayer player;
        final Mob husk;
        final Caught caught;
        // Each action once: its node, and how many ticks after the fight began.
        final List<String> nodes = new ArrayList<>();
        final long begun;
        int number;
        private int seen;

        Fight(GameTestHelper helper, Item item) {
            this.helper = helper;
            for (int x = 0; x < 8; x++) {
                for (int z = 0; z < 8; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                }
            }
            player = join(new GameProfile(UUID.randomUUID(), "ability-test"));
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(item));
            husk = helper.spawnWithNoFreeWill(EntityType.HUSK, PLAYER.add(0, 0, 1.4));
            husk.setNoAi(true);
            caught = Caught.of(player);
            begun = now();
        }

        ServerPlayer join(GameProfile profile) {
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            ServerPlayer joined =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, joined, cookie);
            joined.setGameMode(GameType.SURVIVAL);
            Vec3 spot = helper.absoluteVec(PLAYER);
            joined.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                if (message instanceof ClientboundPlayerPositionPacket packet) {
                    joined.connection.handleAcceptTeleportPacket(
                            new ServerboundAcceptTeleportationPacket(packet.getId()));
                }
            }
            joined.setYHeadRot(0);
            joined.setOnGround(true);
            joined.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(HOE + 2);
            return joined;
        }

        long now() {
            return player.server.getTickCount();
        }

        long since() {
            return now() - begun;
        }

        /** A click of the attack key. Returns whether it counted. */
        boolean tap() {
            return PlayerMoves.input(
                    player,
                    new InputMessage(++number, InputMessage.Kind.PRESS, Steering.NONE.code()));
        }

        /** A key of an ability. Returns whether it counted. */
        boolean ability(int slot) {
            return PlayerMoves.input(
                    player,
                    new InputMessage(
                            ++number, InputMessage.Kind.ABILITY, Steering.NONE.code(), slot));
        }

        Run run() {
            return Engine.of(player).orElse(null);
        }

        void expect(boolean right, String what) {
            helper.assertTrue(right, "At " + since() + ": " + what);
        }

        /** Writes down each action. */
        void watch() {
            helper.onEachTick(() -> {
                Run run = run();
                if (run != null && run.action() != seen) {
                    seen = run.action();
                    // In twentieths of a tick, as an ability begins between two ticks too.
                    nodes.add(run.node() + " " + Math.round(run.start() - begun));
                }
            });
        }

        void after(int ticks, Runnable step) {
            helper.runAfterDelay(ticks, step);
        }

        void hold(int slot, Item item) {
            player.getInventory().items.set(slot, new ItemStack(item));
        }

        void select(int slot) {
            player.getInventory().selected = slot;
        }

        int left(String ability) {
            ResourceLocation id = id(ability);
            return Cooldowns.left(
                    player, id, AbilityData.ability(player.registryAccess(), id).orElseThrow());
        }

        void end() {
            if (!player.hasDisconnected()) {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        }
    }

    /**
     * A combo in which an ability is pressed during its click {@code at}, {@code when} ticks into
     * that node, and the attack key all the time otherwise.
     */
    private static Fight weave(GameTestHelper helper, int slot, int at, int when) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        int press = 20 * (at - 1) + when;
        fight.expect(fight.tap(), "the first press was refused");
        for (int tick = 1; tick < 110; tick++) {
            int now = tick;
            fight.after(
                    tick,
                    () -> {
                        if (now == press) {
                            fight.expect(fight.ability(slot), "the ability's press was refused");
                        } else {
                            fight.tap();
                        }
                    });
        }
        return fight;
    }

    private static List<Long> factors(Fight fight) {
        return fight.caught.strikes.stream()
                .map(strike -> Math.round(strike.doing().factor() * 100))
                .toList();
    }

    /** The combo goes on with the node that would have come next, and still counts as full. */
    private static void woven(GameTestHelper helper, int at, int when) {
        Fight fight = weave(helper, WOVEN, at, when);
        fight.after(
                109,
                () -> {
                    List<String> nodes = new ArrayList<>();
                    List<String> blows = new ArrayList<>();
                    int time = 0;
                    String[] names = {"one", "two", "three"};
                    for (int click = 1; click <= 4; click++) {
                        String name = names[(click - 1) % 3];
                        nodes.add(name + " " + time);
                        blows.add(name + "a");
                        blows.add(name + "b");
                        time += 20;
                        if (click == at) {
                            nodes.add("cut " + time);
                            blows.add("cut");
                            time += 10;
                        }
                    }
                    fight.expect(
                            fight.nodes.subList(0, nodes.size()).equals(nodes),
                            "nodes " + fight.nodes + ", not " + nodes);
                    fight.expect(
                            fight.caught.blows().subList(0, blows.size()).equals(blows),
                            "blows " + fight.caught.blows());
                    // Every click of the first round hurt, so the second is worth more: the
                    // ability neither counted as a click nor broke the count.
                    List<Long> factors =
                            fight.caught.strikes.stream()
                                    .filter(strike -> !strike.blow().equals("cut"))
                                    .map(strike -> Math.round(strike.doing().factor() * 100))
                                    .toList();
                    fight.expect(
                            factors.subList(0, 8)
                                    .equals(
                                            List.of(
                                                    100L, 100L, 100L, 100L, 100L, 100L, 110L,
                                                    110L)),
                            "factors " + factors);
                    List<Integer> clicks =
                            fight.caught.strikes.stream()
                                    .filter(strike -> !strike.blow().equals("cut"))
                                    .map(strike -> strike.doing().click())
                                    .toList();
                    fight.expect(
                            clicks.subList(0, 8).equals(List.of(1, 1, 2, 2, 3, 3, 1, 1)),
                            "clicks " + clicks);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheFirstBlowPressedEarly(GameTestHelper helper) {
        woven(helper, 1, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheFirstBlowPressedLate(GameTestHelper helper) {
        woven(helper, 1, 19);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheSecondBlowPressedEarly(GameTestHelper helper) {
        woven(helper, 2, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheSecondBlowPressedLate(GameTestHelper helper) {
        woven(helper, 2, 18);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheLastBlowPressedEarly(GameTestHelper helper) {
        woven(helper, 3, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenOutOfTheLastBlowPressedLate(GameTestHelper helper) {
        woven(helper, 3, 19);
    }

    private static List<Boolean> combos(Fight fight) {
        return COMBOS.getOrDefault(fight.player.getUUID(), List.of());
    }

    /** The light combo that an ability is woven into is told of once, as full. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWovenAbilityLeavesTheLightComboWhole(GameTestHelper helper) {
        Fight fight = weave(helper, WOVEN, 2, 2);
        // The third click is over at 70, and the second round at 109 is not.
        fight.after(
                109,
                () -> {
                    fight.expect(combos(fight).equals(List.of(true)), "combos " + combos(fight));
                    fight.end();
                });
    }

    /**
     * So it is in the time after a node, in which nothing runs and the ability still hands back.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aWovenAbilityAfterABlowLeavesTheLightComboWhole(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.tap();
        fight.after(25, () -> fight.expect(fight.ability(WOVEN), "it was refused"));
        // Its move is over at 35. The second and third click follow, and a new round after them.
        for (int tick = 36; tick < 80; tick++) {
            fight.after(tick, fight::tap);
        }
        fight.after(
                80,
                () -> {
                    fight.expect(
                            fight.nodes
                                    .subList(0, 4)
                                    .equals(List.of("one 0", "cut 25", "two 36", "three 56")),
                            "nodes " + fight.nodes);
                    fight.expect(combos(fight).equals(List.of(true)), "combos " + combos(fight));
                    fight.end();
                });
    }

    /** A finisher ends the light combo it comes out of, once and not as full. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFinisherBreaksTheLightComboOnce(GameTestHelper helper) {
        Fight fight = weave(helper, FINISHER, 2, 2);
        fight.after(
                109,
                () -> {
                    fight.expect(combos(fight).equals(List.of(false)), "combos " + combos(fight));
                    fight.end();
                });
    }

    /** The combo is over after it. It was full only if its last click had come before. */
    private static void finisher(GameTestHelper helper, int at, int when) {
        Fight fight = weave(helper, FINISHER, at, when);
        fight.after(
                109,
                () -> {
                    List<String> nodes = new ArrayList<>();
                    String[] names = {"one", "two", "three"};
                    for (int click = 1; click <= at; click++) {
                        nodes.add(names[click - 1] + " " + 20 * (click - 1));
                    }
                    nodes.add("cut " + 20 * at);
                    nodes.add("one " + (20 * at + 10));
                    fight.expect(
                            fight.nodes.subList(0, nodes.size()).equals(nodes),
                            "nodes " + fight.nodes + ", not " + nodes);
                    List<Long> factors = factors(fight);
                    long after = factors.get(2 * at + 1);
                    fight.expect(
                            after == (at == 3 ? 110 : 100), "factors " + factors + " after " + at);
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFinisherOutOfTheFirstBlowPressedEarly(GameTestHelper helper) {
        finisher(helper, 1, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFinisherOutOfTheSecondBlowPressedLate(GameTestHelper helper) {
        finisher(helper, 2, 19);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFinisherOutOfTheLastBlowPressedEarly(GameTestHelper helper) {
        finisher(helper, 3, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aFinisherOutOfTheLastBlowPressedLate(GameTestHelper helper) {
        finisher(helper, 3, 19);
    }

    /** Out of no blow of a combo, and not in the time after one in which a press still goes on. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anAbilityThatStandsAloneWaitsForTheComboToBeOver(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.tap();
        for (int tick : List.of(1, 10, 19)) {
            fight.after(tick, () -> fight.expect(!fight.ability(ALONE), "it counted in a node"));
        }
        fight.after(17, fight::tap);
        fight.after(30, () -> fight.expect(!fight.ability(ALONE), "it counted in the second"));
        fight.after(37, fight::tap);
        fight.after(50, () -> fight.expect(!fight.ability(ALONE), "it counted in the last"));
        // The last is over at 60, and a press still goes on from it until 70.
        fight.after(65, () -> fight.expect(!fight.ability(ALONE), "it counted right after"));
        fight.after(
                72,
                () -> {
                    fight.expect(fight.left("alone_cut") == 0, "it rests without having begun");
                    fight.expect(fight.ability(ALONE), "it was refused between combos");
                    fight.expect(fight.run().node().equals("cut"), "node " + fight.run().node());
                });
        fight.after(
                84,
                () -> {
                    fight.expect(fight.run() == null, "it still runs");
                    fight.expect(fight.tap(), "the press after it was refused");
                    fight.expect(fight.run().node().equals("one"), "node " + fight.run().node());
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aloneBeginsFromAStandAndFromIdleWovenDoesToo(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.expect(fight.ability(ALONE), "alone was refused");
        fight.after(
                12,
                () -> {
                    fight.expect(fight.ability(WOVEN), "woven was refused");
                    fight.expect(fight.run().node().equals("cut"), "no move");
                });
        fight.after(
                24,
                () -> {
                    // Nothing was before it, so the combo begins with its first blow.
                    fight.expect(fight.tap(), "the press was refused");
                    fight.expect(fight.run().node().equals("one"), "node " + fight.run().node());
                    fight.expect(
                            Math.round(fight.run().start() - fight.begun) == 24
                                    && fight.nodes.equals(List.of("cut 0", "cut 12")),
                            "nodes " + fight.nodes);
                    fight.end();
                });
    }

    /** In the time after a node a woven ability still hands back to what would have come. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void wovenShortlyAfterABlowStillHandsBack(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.tap();
        fight.after(25, () -> fight.expect(fight.ability(WOVEN), "it was refused"));
        // Its move is over at 35, and the first blow's links count for ten ticks from then.
        fight.after(
                43,
                () -> {
                    fight.expect(fight.tap(), "the press was refused");
                    fight.expect(
                            fight.run().node().equals("two")
                                    && fight.nodes.equals(List.of("one 0", "cut 25")),
                            "nodes " + fight.nodes + ", now " + fight.run().node());
                    fight.end();
                });
    }

    /** The first press is kept, the attack key gives way, and two abilities chain. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theAbilityTakesTheNodesEndFromTheAttackKey(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.tap();
        fight.after(17, () -> fight.expect(fight.tap(), "the attack press didn't count"));
        fight.after(
                18,
                () -> {
                    fight.expect(fight.ability(WOVEN), "the ability was refused");
                    fight.expect(!fight.ability(FINISHER), "a second one counted");
                    fight.expect(!fight.tap(), "the attack key counted after it");
                });
        // During the ability's move another one of the same weapon is kept the same way.
        fight.after(22, () -> fight.expect(fight.ability(FINISHER), "chaining was refused"));
        fight.after(
                45,
                () -> {
                    fight.expect(
                            fight.nodes.equals(List.of("one 0", "cut 20", "cut 30")),
                            "nodes " + fight.nodes);
                    fight.expect(fight.run() == null, "something runs");
                    // The finisher closed the combo.
                    fight.tap();
                    fight.expect(fight.run().node().equals("one"), "node " + fight.run().node());
                    fight.end();
                });
    }

    /** Two woven ones in a row hand the same node on, and none follows itself. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void wovenAfterWovenHandsTheSameNodeOn(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        fight.tap();
        fight.after(5, () -> fight.expect(fight.ability(WOVEN), "the ability was refused"));
        fight.after(
                22,
                () -> {
                    // Its cooldown runs since it began.
                    fight.expect(!fight.ability(WOVEN), "it began in its own cooldown");
                    fight.expect(fight.left("woven_cut") == 78, "left " + fight.left("woven_cut"));
                    fight.expect(fight.ability(WOVEN_TOO), "chaining was refused");
                });
        fight.after(38, () -> fight.expect(fight.tap(), "the attack press didn't count"));
        fight.after(
                42,
                () -> {
                    fight.expect(
                            fight.nodes.equals(List.of("one 0", "cut 20", "cut 30", "two 40")),
                            "nodes " + fight.nodes);
                    fight.end();
                });
    }

    /** An action of the core is run with the player, the victim and the file's strength. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void anActionGetsThePlayerTheVictimAndItsStrength(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.BLAZE_POWDER);
        TestSetup.NOTED.clear();
        fight.expect(fight.ability(6), "it was refused");
        fight.after(
                6,
                () -> {
                    String expected =
                            fight.player.getUUID()
                                    + " "
                                    + fight.husk.getUUID()
                                    + " slop_combat_test:note slop_combat:ability 2.5";
                    fight.expect(
                            TestSetup.NOTED.equals(List.of(expected)), "noted " + TestSetup.NOTED);
                    fight.end();
                });
    }

    /** A state without a move begins at the press, and the node that runs doesn't notice. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void anAbilityWithoutAMoveBeginsInTheMiddleOfANode(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.watch();
        BEGUN.clear();
        fight.tap();
        fight.after(
                5,
                () -> {
                    Run before = fight.run();
                    fight.expect(fight.ability(BRACE), "it was refused");
                    fight.expect(fight.run() == before, "the node changed");
                    fight.expect(States.count(fight.player, id("braced"), null) == 1, "no state");
                    fight.expect(fight.left("brace") == 280, "left " + fight.left("brace"));
                    fight.expect(!fight.ability(BRACE), "it began again while it rests");
                    fight.expect(
                            BEGUN.contains(fight.player.getUUID() + " brace"),
                            "no signal " + BEGUN);
                });
        fight.after(17, () -> fight.expect(fight.tap(), "the attack press didn't count"));
        fight.after(
                22,
                () -> {
                    fight.expect(
                            fight.nodes.equals(List.of("one 0", "two 20")), "nodes " + fight.nodes);
                    fight.end();
                });
    }

    /** What the file says it does: at the beginning, on a hit and at the end. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void itDoesWhatItsFileSaysAndWhenItSays(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.expect(fight.ability(WOVEN), "it was refused");
        fight.after(
                1,
                () -> {
                    fight.expect(
                            States.count(fight.player, id("covered"), null) == 1,
                            "nothing at the beginning");
                    fight.expect(States.untouchable(fight.player), "it can be touched");
                    fight.expect(
                            States.count(fight.husk, id("marked"), null) == 0, "marked too early");
                });
        fight.after(
                6,
                () -> {
                    fight.expect(
                            States.count(fight.husk, id("marked"), null) == 1,
                            "the hit marked nobody");
                    fight.expect(
                            States.count(fight.player, id("finished"), null) == 0,
                            "the end came too early");
                });
        fight.after(
                11,
                () -> {
                    // What lasts as long as the move is over with it.
                    fight.expect(
                            States.count(fight.player, id("covered"), null) == 0,
                            "the cover outlasted the move");
                    fight.expect(
                            States.count(fight.player, id("finished"), null) == 1,
                            "nothing at the end");
                    fight.end();
                });
    }

    /** A roll calls it off like a blow. The cooldown stays spent, and nothing comes at the end. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aRollCallsItOffAndTheCooldownStays(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.caught.hurts = false;
        fight.expect(fight.ability(WOVEN), "it was refused");
        fight.after(
                6,
                () -> {
                    fight.expect(PlayerMoves.mayRoll(fight.player).isPresent(), "no roll allowed");
                    PlayerMoves.roll(fight.player);
                });
        fight.after(
                8,
                () -> {
                    fight.expect(fight.run() == null, "it still runs");
                    fight.expect(fight.left("woven_cut") > 0, "the cooldown came back");
                    fight.expect(
                            States.count(fight.player, id("covered"), null) == 0,
                            "the cover outlasted the move");
                    fight.expect(
                            States.count(fight.player, id("finished"), null) == 0,
                            "it ended as if it ran its course");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void threeAbilitiesAcrossTwoWeaponsFromACombo(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.hold(1, Items.IRON_HOE);
        fight.watch();
        fight.expect(fight.tap(), "no combo");
        fight.after(5, () -> fight.expect(fight.ability(WOVEN), "first refused"));
        fight.after(22, () -> fight.expect(fight.ability(FINISHER), "second refused"));
        List<String> results = new ArrayList<>();
        fight.after(
                40,
                () ->
                        AFTER_MOVES.add(() -> {
                            if (fight.run() != null) results.add("finisher still running");
                            if (Cooldowns.lock(fight.player) != 0)
                                results.add("unexpected swap lock");
                            fight.select(1);
                            if (!fight.ability(1)) results.add("third refused on the other weapon");
                            if (fight.left("other_cut") != 80)
                                results.add("third did not start immediately");
                        }));
        fight.after(41, () -> fight.expect(results.isEmpty(), results.toString()));
        fight.after(
                45,
                () -> {
                    fight.expect(
                            fight.nodes.equals(List.of("one 0", "cut 20", "cut 30", "cut 40")),
                            "nodes " + fight.nodes);
                    fight.expect(fight.left("woven_cut") == 55, "first cooldown paused");
                    fight.expect(fight.left("finisher_cut") == 65, "second cooldown paused");
                    fight.expect(fight.left("other_cut") == 75, "third cooldown");
                    fight.select(0);
                    fight.expect(
                            !fight.ability(WOVEN) && !fight.ability(FINISHER),
                            "swap reset cooldowns");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void passingCutFollowsAnotherWeaponsAbilityOnTheSameTick(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.IRON_HOE);
        fight.hold(1, Items.DIAMOND_SWORD);
        fight.watch();
        fight.expect(fight.ability(1), "first ability refused");
        ResourceLocation pass = ResourceLocation.parse("slop_combat:passing_cut");
        List<String> errors = new ArrayList<>();
        fight.after(
                10,
                () ->
                        AFTER_MOVES.add(() -> {
                            if (fight.run() != null) errors.add("first ability still running");
                            fight.select(1);
                            if (!AbilityData.slot(fight.player, 1).filter(pass::equals).isPresent())
                                errors.add("Passing Cut missing from slot one");
                            if (!fight.ability(1))
                                errors.add("Passing Cut refused after switching");
                        }));
        fight.after(
                12,
                () -> {
                    fight.expect(errors.isEmpty(), errors.toString());
                    fight.expect(
                            fight.nodes.equals(List.of("cut 0", "pass 10")),
                            "nodes " + fight.nodes);
                    fight.expect(fight.left("other_cut") == 68, "first cooldown changed");
                    fight.expect(
                            Cooldowns.left(
                                            fight.player,
                                            pass,
                                            AbilityData.ability(fight.player.registryAccess(), pass)
                                                    .orElseThrow())
                                    == 158,
                            "Passing Cut cooldown");
                    fight.end();
                });
    }

    @BeforeBatch(batch = "ability_swap_lock")
    public void withLock(ServerLevel level) {
        TestCombatConfig.enable("lock_abilities_on_swap");
    }

    @AfterBatch(batch = "ability_swap_lock")
    public void restoreSettings(ServerLevel level) {
        TestCombatConfig.restore();
    }

    /** Swapping in the middle stops it as any move, and the next weapon waits out its time. */
    @GameTest(batch = "ability_swap_lock", template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void swappingInTheMiddleStopsIt(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.hold(1, Items.IRON_HOE);
        fight.expect(fight.ability(WOVEN), "it was refused");
        fight.after(3, () -> fight.select(1));
        fight.after(
                5,
                () -> {
                    fight.expect(fight.run() == null, "it still runs");
                    fight.expect(
                            States.count(fight.player, id("covered"), null) == 0,
                            "the cover outlasted the move");
                    fight.expect(!fight.ability(WOVEN), "the other weapon's began at once");
                    fight.end();
                });
    }

    /**
     * After an ability those of another kind of weapon are shut for 3 s, the same kind's aren't.
     */
    @GameTest(batch = "ability_swap_lock", template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void anotherWeaponsAbilitiesAreShutForAWhile(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.hold(1, Items.IRON_HOE);
        fight.hold(2, Items.WOODEN_HOE);
        fight.expect(fight.ability(WOVEN), "it was refused");
        // The lock begins as the move ends, at 10.
        fight.after(
                12,
                () -> {
                    fight.expect(
                            Cooldowns.lock(fight.player) == 58,
                            "lock " + Cooldowns.lock(fight.player));
                    fight.select(1);
                    fight.expect(!fight.ability(1), "another kind's began in the lock");
                    fight.select(2);
                    // A second weapon of the same kind: no lock, but the same cooldown.
                    fight.expect(!fight.ability(WOVEN), "a second hoe was a second cut");
                    fight.expect(fight.ability(FINISHER), "the same kind was locked");
                });
        // That one ended at 22, so the lock lasts until 82.
        fight.after(
                80,
                () -> {
                    fight.select(1);
                    fight.expect(!fight.ability(1), "another kind's began in the lock");
                });
        fight.after(
                83,
                () -> {
                    fight.expect(fight.ability(1), "it stayed shut after the lock");
                    fight.expect(fight.run().node().equals("cut"), "no move");
                    fight.end();
                });
    }

    /** A state on the own player ends when another kind of weapon is taken, unless it stays. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aStateEndsWithItsWeapon(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.BLAZE_POWDER);
        fight.hold(1, Items.WOODEN_HOE);
        fight.hold(2, Items.BLAZE_POWDER);
        fight.expect(fight.ability(5), "it was refused");
        fight.expect(States.deals(fight.player) == 1.5, "deals " + States.deals(fight.player));
        fight.expect(States.count(fight.player, id("carried"), null) == 1, "nothing to carry");
        fight.after(2, () -> fight.select(2));
        fight.after(
                4,
                () -> {
                    fight.expect(
                            States.deals(fight.player) == 1.5,
                            "a second one of the same kind ended it");
                    fight.select(1);
                });
        fight.after(
                6,
                () -> {
                    fight.expect(
                            States.deals(fight.player) == 1,
                            "it went along to another weapon: " + States.deals(fight.player));
                    fight.expect(
                            States.count(fight.player, id("carried"), null) == 1,
                            "what stays went too");
                    fight.end();
                });
    }

    /** Something that is no weapon can have abilities, with a move too. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void anItemWithoutAMovesetCanHaveAbilities(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.STICK);
        fight.watch();
        fight.expect(!fight.ability(1), "it has a base ability");
        fight.expect(fight.ability(2), "the state was refused");
        fight.expect(States.count(fight.player, id("braced"), null) == 1, "no state");
        fight.expect(fight.ability(3), "the move was refused");
        fight.after(
                12,
                () -> {
                    fight.expect(fight.nodes.equals(List.of("cut 0")), "nodes " + fight.nodes);
                    fight.expect(fight.caught.blows().equals(List.of("cut")), "no blow");
                    fight.expect(fight.run() == null, "it still runs");
                    fight.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void onlyTheMainHandOwnsTheThreeKeys(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.GOLDEN_HOE);
        fight.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.WOODEN_HOE));
        for (int slot = 1; slot <= 3; slot++) {
            fight.expect(AbilityData.slot(fight.player, slot).isEmpty(), "offhand slot " + slot);
            fight.expect(!fight.ability(slot), "offhand press " + slot);
        }
        fight.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.STICK));
        fight.expect(AbilityData.slot(fight.player, 1).isEmpty(), "borrowed the offhand base");
        fight.expect(
                AbilityData.slot(fight.player, 2).equals(Optional.of(id("brace"))),
                "wrong second key");
        fight.expect(
                AbilityData.slot(fight.player, 3).equals(Optional.of(id("finisher_cut"))),
                "wrong third key");
        fight.expect(fight.ability(2) && !fight.ability(2), "repeat while resting");
        fight.end();
    }

    /** A weapon without an ability, a key without one, and files with mistakes. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void withoutAnAbilityNothingHappens(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.GOLDEN_HOE);
        for (int slot : List.of(-1, 0, 1, 2, 9, 10, 127)) {
            fight.expect(!fight.ability(slot), "slot " + slot + " of a weapon without any");
        }
        fight.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
        for (int slot : List.of(-1, 0, 6, 9, 10, 127)) {
            fight.expect(!fight.ability(slot), "slot " + slot + " of the hoe");
        }
        fight.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BLAZE_POWDER));
        List<Optional<ResourceLocation>> slots = AbilityData.slots(fight.player);
        // A move with links, a file that isn't there: their keys stay empty.
        fight.expect(
                slots.get(0).isEmpty() && slots.get(1).isEmpty() && slots.get(2).isEmpty(),
                "slots " + slots);
        fight.expect(!fight.ability(2) && !fight.ability(3), "a broken one began");
        // No way into its move from the ground: nothing is spent.
        fight.expect(!fight.ability(4), "it began without a way in");
        fight.expect(fight.left("air_cut") == 0, "it rests without having begun");
        fight.expect(fight.run() == null && fight.number > 0, "something runs");
        List<String> problems = AbilityData.problems(helper.getLevel().registryAccess());
        String folder = "data/slop_combat_test/slop_combat/";
        for (String expected :
                List.of(
                        folder
                                + "ability/linked.json is skipped: its move"
                                + " slop_combat_test:ability_linked has links",
                        folder
                                + "ability/moveless_hit.json is skipped: does: without a move only"
                                + " \"when\": \"begin\" can happen",
                        folder
                                + "state/both_times.json is skipped: needs either seconds or"
                                + " \"lasts\": \"move\", and not both",
                        folder + "state/misspelled.json is skipped: unknown field [taks]")) {
            fight.expect(problems.contains(expected), "problems " + problems);
        }
        fight.expect(
                problems.stream().anyMatch(p -> p.startsWith(folder + "ability/two_things.json")),
                "problems " + problems);
        fight.expect(problems.size() == 5, "problems " + problems);
        fight.end();
    }

    /** Forged, repeated and far too many messages. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void forgedAndRepeatedMessagesDoNothing(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        BEGUN.clear();
        InputMessage press =
                new InputMessage(1, InputMessage.Kind.ABILITY, Steering.NONE.code(), BRACE);
        fight.expect(Inbox.read(fight.player, press), "the first was refused");
        fight.expect(!Inbox.read(fight.player, press), "the same number counted twice");
        // Keys that no file can mean, and movement keys that there aren't.
        for (int[] forged : new int[][] {{2, 0, -3}, {3, 99, 0}, {4, 0, 200}, {5, -128, 1}}) {
            InputMessage message =
                    new InputMessage(forged[0], InputMessage.Kind.ABILITY, forged[1], forged[2]);
            fight.expect(!Inbox.read(fight.player, message), "forged " + message);
        }
        // Far more in a second than anybody presses: what comes after the first few is dropped
        // unread, so the one among them that could begin doesn't.
        for (int i = 6; i < 400; i++) {
            int slot = i == 399 ? WOVEN : BRACE;
            fight.expect(
                    !Inbox.read(
                            fight.player,
                            new InputMessage(
                                    i, InputMessage.Kind.ABILITY, Steering.NONE.code(), slot)),
                    "message " + i + " counted");
        }
        fight.expect(BEGUN.size() == 1, "begun " + BEGUN);
        fight.expect(!fight.player.hasDisconnected(), "the player was thrown out");
        fight.after(
                12,
                () -> {
                    fight.expect(fight.run() == null, "more than one move came of it");
                    fight.end();
                });
    }

    /** A cooldown is kept through death, and the player's game hears of it again. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void deathKeepsTheCooldownAndEndsStates(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.expect(fight.ability(BRACE), "it was refused");
        fight.after(
                3,
                () -> {
                    fight.expect(fight.ability(WOVEN), "it was refused");
                });
        fight.after(
                6,
                () -> {
                    ServerPlayer dead = fight.player;
                    dead.setHealth(0);
                    dead.die(dead.damageSources().generic());
                });
        fight.after(
                8,
                () -> {
                    ServerPlayer dead = fight.player;
                    fight.expect(Engine.of(dead).isEmpty(), "the move outlived them");
                    fight.expect(States.takes(dead) == 1, "a state outlived them");
                    fight.player =
                            dead.server
                                    .getPlayerList()
                                    .respawn(
                                            dead,
                                            false,
                                            net.minecraft.world.entity.Entity.RemovalReason.KILLED);
                    fight.player.setItemSlot(
                            EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
                    fight.expect(fight.left("brace") == 272, "brace " + fight.left("brace"));
                    fight.expect(fight.left("woven_cut") == 75, "cut " + fight.left("woven_cut"));
                    fight.expect(!fight.ability(BRACE), "death was a way around the cooldown");
                    fight.end();
                });
    }

    /** And through leaving and coming back. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void leavingKeepsTheCooldown(GameTestHelper helper) {
        Fight fight = new Fight(helper, Items.WOODEN_HOE);
        fight.expect(fight.ability(BRACE), "it was refused");
        fight.after(
                4,
                () -> {
                    GameProfile profile = fight.player.getGameProfile();
                    helper.getLevel().getServer().getPlayerList().remove(fight.player);
                    fight.expect(States.takes(fight.player) == 0.5, "the state ended too soon");
                    fight.after(
                            6,
                            () -> {
                                fight.expect(
                                        States.takes(fight.player) == 1, "a state stayed behind");
                                fight.player = fight.join(profile);
                                fight.player.setItemSlot(
                                        EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
                                // Time went on while they were away.
                                fight.expect(
                                        fight.left("brace") == 270, "brace " + fight.left("brace"));
                                fight.expect(!fight.ability(BRACE), "leaving was a way around it");
                                fight.expect(fight.ability(WOVEN), "another ability was refused");
                                fight.end();
                            });
                });
    }
}
