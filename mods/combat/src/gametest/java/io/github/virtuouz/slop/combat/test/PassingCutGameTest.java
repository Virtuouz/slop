package io.github.virtuouz.slop.combat.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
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
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Passing Cut, the first ability of every sword: 24 ticks, past whoever stands ahead, a cut worth
 * 3.1 on the way and turned to them at the end. Here on the server, with the real swords; {@code
 * PassGameTest} has the step itself over slow lines.
 */
public final class PassingCutGameTest implements FabricGameTest {
    private static final ResourceLocation ABILITY =
            ResourceLocation.parse("slop_combat:passing_cut");
    private static final Vec3 PLAYER = new Vec3(4.5, 2, 1.5);
    private static final double NEAR = 1.4;
    private static final int LASTS = 24;
    // A diamond sword does 7.
    private static final double CUT = 7 * 3.1;

    /** A player with a diamond sword on a floor of stone, and whoever the test puts there. */
    private static final class Fight {
        final GameTestHelper helper;
        final ServerPlayer player;
        // Catching the blows tells which they were and what click they count as, but then they
        // don't hurt.
        @Nullable final Caught caught;
        final List<Mob> mobs = new ArrayList<>();
        final List<String> nodes = new ArrayList<>();
        final long begun;
        int number;
        private int seen;
        // How near the body's box came to anybody's: below 0 they overlap.
        double nearest = 10;
        // Whether the player's game turns the view with the move, as it does unless they turn
        // turn_look off. No game is here, so the test does it.
        boolean turnsLook = true;

        Fight(GameTestHelper helper, int deep) {
            this(helper, deep, false);
        }

        Fight(GameTestHelper helper, int deep, boolean catching) {
            this.helper = helper;
            for (int x = 0; x < 9; x++) {
                for (int z = 0; z < deep; z++) {
                    helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
                }
            }
            ServerLevel level = helper.getLevel();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "passing-test"), false);
            player =
                    new ServerPlayer(
                            level.getServer(),
                            level,
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            EmbeddedChannel channel = new EmbeddedChannel(connection);
            level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            Vec3 spot = helper.absoluteVec(PLAYER);
            player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
            // As their game does. Until then no step moves them.
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                if (message instanceof ClientboundPlayerPositionPacket packet) {
                    player.connection.handleAcceptTeleportPacket(
                            new ServerboundAcceptTeleportationPacket(packet.getId()));
                }
            }
            player.setYHeadRot(0);
            player.setOnGround(true);
            player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.DIAMOND_SWORD));
            caught = catching ? Caught.of(player) : null;
            begun = player.server.getTickCount();
            helper.onEachTick(() -> {
                Run run = run();
                if (run != null && run.action() != seen) {
                    seen = run.action();
                    nodes.add(run.node() + " " + Math.round(run.start() - begun));
                }
                if (run != null && turnsLook && run.passes()) {
                    Engine.standing(player)
                            .ifPresent(stand -> {
                                player.setYRot((float) stand.yaw());
                                player.setYHeadRot((float) stand.yaw());
                            });
                }
                for (Mob mob : mobs) {
                    AABB a = player.getBoundingBox();
                    AABB b = mob.getBoundingBox();
                    nearest =
                            Math.min(
                                    nearest,
                                    Math.max(
                                            Math.max(a.minX - b.maxX, b.minX - a.maxX),
                                            Math.max(a.minZ - b.maxZ, b.minZ - a.maxZ)));
                }
            });
        }

        /** Somebody of 1000 health who stands still, that far to the left and ahead. */
        Mob mob(EntityType<? extends Mob> type, double left, double ahead) {
            Mob mob = helper.spawnWithNoFreeWill(type, PLAYER.add(left, 0, ahead));
            mob.setNoAi(true);
            mob.setSilent(true);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
            mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
            mob.setHealth(1000);
            mobs.add(mob);
            return mob;
        }

        boolean send(InputMessage.Kind kind, int slot) {
            return PlayerMoves.input(
                    player, new InputMessage(++number, kind, Steering.NONE.code(), slot));
        }

        /** A click of the attack key. Returns whether it counted. */
        boolean tap() {
            return send(InputMessage.Kind.PRESS, 0) && send(InputMessage.Kind.RELEASE, 0);
        }

        /** The key of the first ability. Returns whether it counted. */
        boolean ability() {
            return send(InputMessage.Kind.ABILITY, 1);
        }

        Run run() {
            return Engine.of(player).orElse(null);
        }

        String node() {
            Run run = run();
            return run == null ? "none" : run.node();
        }

        /** Where the player is, counted from where they began: to the left and ahead. */
        Vec3 gone() {
            return player.position().subtract(helper.absoluteVec(PLAYER));
        }

        /** By how many degrees the body's facing misses them. */
        double off(Mob mob) {
            Vec3 to = mob.position().subtract(player.position());
            double bearing = Math.toDegrees(Math.atan2(-to.x, to.z));
            return Math.abs(Mth.wrapDegrees(player.getYRot() - bearing));
        }

        int cooldown() {
            return Cooldowns.left(
                    player,
                    ABILITY,
                    AbilityData.ability(player.registryAccess(), ABILITY).orElseThrow());
        }

        String told() {
            return String.format(
                    Locale.ROOT,
                    "gone %.2f left and %.2f ahead, looks %.1f, nodes %s, %s, nearest %.2f",
                    gone().x,
                    gone().z,
                    Mth.wrapDegrees(player.getYRot()),
                    nodes,
                    caught != null
                            ? "blows " + caught.blows()
                            : "hurt " + mobs.stream().map(mob -> 1000 - mob.getHealth()).toList(),
                    nearest);
        }

        void expect(boolean right, String what) {
            helper.assertTrue(right, what + ": " + told());
        }

        /** Behind them, turned to them, and they were cut once on the way. */
        void expectPassed(Mob mob) {
            double clearance = player.getBoundingBox().minZ - mob.getBoundingBox().maxZ;
            expect(clearance >= 1.2, "space behind target " + clearance);
            expect(off(mob) < 3, "not turned to them, off by " + off(mob));
            expect(nearest > 0.04, "walked into them");
            expectCut(mob, 1);
        }

        void expectCut(Mob mob, int times) {
            expect(Math.abs(1000 - mob.getHealth() - times * CUT) < 0.01, "not cut " + times);
        }

        void after(int ticks, Runnable step) {
            helper.runAfterDelay(ticks, step);
        }

        void end(String name) {
            SlopCombat.LOGGER.info("PASSING {}: {}", name, told());
            if (!player.hasDisconnected()) {
                helper.getLevel().getServer().getPlayerList().remove(player);
            }
            helper.succeed();
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void fromAStandItCutsOnTheWayPastAndEndsBehindTurnedToThem(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(fight.ability(), "refused from a stand");
        fight.expect(fight.node().equals("pass"), "it didn't begin at once");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expectPassed(husk);
                    fight.expect(fight.gone().x > -0.05, "it ended on the other side of them");
                    // 8 seconds, of which the move took a little more than one.
                    fight.expect(
                            fight.cooldown() > 130 && fight.cooldown() <= 160,
                            "cooldown " + fight.cooldown());
                    fight.expect(!fight.ability(), "it began again within its cooldown");
                    fight.end("from a stand");
                });
    }

    static {
        // Give one sword a second ability only on the test server.
        Abilities.own(
                Abilities.NAMED,
                (registries, stack) ->
                        stack.is(Items.NETHERITE_SWORD)
                                ? List.of(AbilityGameTest.id("other_cut"))
                                : List.of());
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void passingCutStartsAsThePreviousAbilityEnds(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        fight.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.NETHERITE_SWORD));
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(fight.send(InputMessage.Kind.ABILITY, 2), "first ability refused");
        fight.expect(fight.node().equals("cut"), "expected the other cut");
        double end = fight.run().end();
        int tick = (int) Math.ceil(end - fight.begun);
        fight.after(3, () -> fight.expect(fight.ability(), "could not queue Passing Cut"));
        fight.after(
                tick + 1,
                () -> {
                    fight.expect(fight.node().equals("pass"), "expected Passing Cut");
                    fight.expect(
                            Math.abs(fight.run().start() - end) < 1.0E-5, "gap between abilities");
                });
        fight.after(
                tick + LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z > NEAR + 0.9, "not behind");
                    fight.expect(fight.off(husk) < 3, "not turned to the husk");
                    fight.expect(fight.cooldown() > 0, "missing Passing Cut cooldown");
                    fight.end("after another ability");
                });
    }

    /** Pressed in blow {@code at} of the phrase, with the attack key hammered otherwise. */
    private static void woven(GameTestHelper helper, int at) {
        Fight fight = new Fight(helper, 9, true);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        String[] names = {"main", "rise", "level", "lunge"};
        int[] lengths = {14, 8, 8, 21};
        List<String> nodes = new ArrayList<>();
        List<String> blows = new ArrayList<>();
        int time = 0;
        int press = 0;
        for (int click = 1; click <= 5; click++) {
            nodes.add(names[(click - 1) % 4] + " " + time);
            blows.add("main_" + ((click - 1) % 4));
            if (click == at) {
                press = time + 2;
            }
            time += lengths[(click - 1) % 4];
            if (click == at) {
                nodes.add("pass " + time);
                blows.add("passing_cut");
                time += LASTS;
            }
        }
        int pressed = press;
        int over = time;
        fight.expect(fight.tap(), "the first press was refused");
        for (int tick = 1; tick < over; tick++) {
            int now = tick;
            fight.after(
                    tick,
                    () -> {
                        if (now == pressed) {
                            fight.expect(fight.ability(), "the ability's press was refused");
                        } else {
                            fight.tap();
                        }
                    });
        }
        fight.after(
                over,
                () -> {
                    fight.expect(fight.nodes.equals(nodes), "not " + nodes);
                    // Every cut of the phrase met them, those after the pass from behind.
                    fight.expect(fight.caught.blows().equals(blows), "not " + blows);
                    // The ability was no click: the phrase counts on as if it had not been.
                    List<Integer> clicks =
                            fight.caught.strikes.stream()
                                    .filter(strike -> !strike.blow().equals("passing_cut"))
                                    .map(strike -> strike.doing().click())
                                    .toList();
                    fight.expect(clicks.subList(0, 3).equals(List.of(1, 2, 3)), "clicks " + clicks);
                    fight.expect(fight.gone().z > NEAR + 0.5, "not behind them");
                    fight.expect(fight.off(husk) < 25, "not turned to them");
                    fight.end("after blow " + at);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfTheFirstBlowThePhraseGoesOnBehindThem(GameTestHelper helper) {
        woven(helper, 1);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfTheSecondBlowThePhraseGoesOnBehindThem(GameTestHelper helper) {
        woven(helper, 2);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfTheThirdBlowThePhraseGoesOnBehindThem(GameTestHelper helper) {
        woven(helper, 3);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void outOfTheLastBlowThePhraseGoesOnBehindThem(GameTestHelper helper) {
        woven(helper, 4);
    }

    /** With turn_look off the view stays, and the next cut goes where the player looks. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void withTheViewLeftAloneTheNextCutGoesWhereThePlayerLooks(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.turnsLook = false;
        fight.expect(fight.ability(), "refused");
        double[] behind = new double[1];
        fight.after(
                LASTS - 1,
                () -> {
                    // The body has turned to them all the same.
                    fight.expect(
                            Engine.standing(fight.player)
                                    .filter(stand ->
                                            Math.abs(
                                                            Mth.wrapDegrees(
                                                                    stand.yaw()
                                                                            - Math.toDegrees(
                                                                                    Math.atan2(
                                                                                            -husk.position()
                                                                                                    .subtract(
                                                                                                            fight
                                                                                                                    .player
                                                                                                                    .position())
                                                                                                    .x,
                                                                                            husk.position()
                                                                                                    .subtract(
                                                                                                            fight
                                                                                                                    .player
                                                                                                                    .position())
                                                                                                    .z))))
                                                    < 3)
                                    .isPresent(),
                            "the move didn't turn");
                    behind[0] = fight.gone().z;
                    fight.expect(behind[0] > NEAR + 0.9, "not behind");
                    fight.tap();
                });
        fight.after(
                LASTS + 14,
                () -> {
                    fight.expect(
                            fight.nodes.size() == 2 && fight.nodes.get(1).startsWith("main"),
                            "nodes");
                    fight.expect(
                            Math.abs(Mth.wrapDegrees(fight.player.getYRot())) < 0.01,
                            "the view turned");
                    fight.expect(
                            Engine.standing(fight.player)
                                    .filter(stand -> Math.abs(Mth.wrapDegrees(stand.yaw())) < 3)
                                    .isPresent(),
                            "the cut didn't go on ahead");
                    fight.expectCut(husk, 1);
                    fight.end("view left alone");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardCutsOffThePassAndItsReturn(GameTestHelper helper) {
        guardPass(helper, 24);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void guardKeepsTheCommittedPassHit(GameTestHelper helper) {
        guardPass(helper, 28);
    }

    private static void guardPass(GameTestHelper helper, int tick) {
        Fight fight = new Fight(helper, 9, true);
        fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(fight.tap(), "first press refused");
        fight.after(2, () -> fight.expect(fight.ability(), "pass refused"));
        fight.after(
                tick,
                () -> {
                    fight.expect(fight.node().equals("pass"), "not in pass");
                    Vec3 at = fight.player.position();
                    int blows = fight.caught.blows().size();
                    fight.expect(blows == (tick == 24 ? 1 : 2), "unexpected contact before guard");
                    int paid = fight.cooldown();
                    fight.expect(
                            io.github.virtuouz.slop.combat.impl.Blocks.raise(fight.player, 1),
                            "guard refused");
                    fight.expect(
                            fight.run() == null && fight.cooldown() == paid && paid > 100,
                            "pass refunded");
                    io.github.virtuouz.slop.combat.impl.Blocks.lower(fight.player);
                    fight.after(
                            39 - tick,
                            () -> {
                                fight.expect(
                                        fight.player.position().subtract(at).horizontalDistance()
                                                < 0.01,
                                        "orphan dash");
                                fight.expect(fight.caught.blows().size() == blows, "late blow");
                                fight.expect(
                                        fight.tap() && fight.node().equals("main"), "handed back");
                                fight.end("guard");
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRollCallsItOffAndItsCooldownStays(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(fight.ability(), "refused");
        fight.after(
                3,
                () -> {
                    fight.expect(Rolls.roll(fight.player, 1, 0, -2), "the roll was refused");
                    fight.expect(Rolls.isRolling(fight.player), "it doesn't roll");
                });
        fight.after(
                LASTS,
                () -> {
                    fight.expect(fight.node().equals("none"), "still " + fight.node());
                    fight.expectCut(husk, 0);
                    fight.expect(fight.gone().z < NEAR, "it went past them all the same");
                    fight.expect(fight.cooldown() > 100, "cooldown " + fight.cooldown());
                    fight.end("rolled");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void outOfASprintItPassesToo(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR + 0.6);
        fight.player.setSprinting(true);
        fight.expect(fight.ability(), "refused in a sprint");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expectPassed(husk);
                    fight.end("sprint");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void afterARollItPasses(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        // No game is here to move the body in its roll, so it stays where it is.
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(Rolls.roll(fight.player, 1, 0, 2), "the roll was refused");
        int[] began = {0};
        for (int tick = 1; tick < 30; tick++) {
            int now = tick;
            fight.after(
                    tick,
                    () -> {
                        if (began[0] == 0 && !Rolls.isRolling(fight.player) && fight.ability()) {
                            began[0] = now;
                        }
                    });
        }
        fight.after(
                30 + LASTS,
                () -> {
                    fight.expect(began[0] > 0, "never began after the roll");
                    fight.expectPassed(husk);
                    fight.end("after a roll, begun at " + began[0]);
                });
    }

    /** Nobody is passed from the air: the cut goes straight on and the body stays before them. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void inTheAirItCutsWithoutPassing(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        // The step now carries six ticks of gravity before contact (1.59 blocks).
        // Start high enough for the hit to land while falling, not after touchdown.
        Vec3 up = fight.player.position().add(0, 2.1, 0);
        fight.player.setPos(up);
        fight.player.setOnGround(false);
        fight.player.fallDistance = 0.5F;
        fight.expect(fight.ability(), "refused in the air");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z < NEAR - 0.3, "it passed them out of the air");
                    fight.expect(fight.nearest > 0, "it landed in them");
                    // A falling blow is critical, as in vanilla.
                    fight.expect(Math.abs(1000 - husk.getHealth() - CUT * 1.5) < 0.01, "not cut");
                    fight.end("in the air");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void withNobodyAheadItIsAGlidingCutForward(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        fight.expect(fight.ability(), "refused");
        fight.after(
                LASTS + 1,
                () -> {
                    Vec3 gone = fight.gone();
                    fight.expect(Math.abs(gone.x) < 0.02 && Math.abs(gone.z - 3.2) < 0.05, "way");
                    fight.expect(Math.abs(Mth.wrapDegrees(fight.player.getYRot())) < 0.01, "turn");
                    fight.end("nobody");
                });
    }

    /** No room behind them: the cut is made on the spot, before them. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aWallBehindThemKeepsItBeforeThem(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        for (int x = 0; x < 9; x++) {
            for (int y = 2; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, 4), Blocks.STONE);
            }
        }
        fight.expect(fight.ability(), "refused");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z < NEAR - 0.3, "it went past them");
                    fight.expect(fight.nearest > 0.04, "walked into them");
                    fight.expectCut(husk, 1);
                    fight.end("wall behind");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aDropBehindThemKeepsItBeforeThem(GameTestHelper helper) {
        // The floor ends under the husk's heels.
        Fight fight = new Fight(helper, 3);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.expect(fight.ability(), "refused");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z < NEAR - 0.3, "it went past them");
                    fight.expect(Math.abs(fight.gone().y) < 0.01, "it fell");
                    fight.expectCut(husk, 1);
                    fight.end("drop behind");
                });
    }

    /** As wide as a large boss: nobody goes round that. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void somebodyVeryWideIsCutFromTheFront(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob ravager = fight.mob(EntityType.RAVAGER, 0, 2.2);
        fight.expect(fight.ability(), "refused");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z < 1.3, "it went into or past them");
                    fight.expect(fight.nearest > 0.04, "walked into them");
                    fight.expectCut(ravager, 1);
                    fight.end("ravager");
                });
    }

    /** Three in a row, shoulder to shoulder: there is a way round the end of the row or none. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aClosedRowIsNotGoneThrough(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob middle = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.mob(EntityType.HUSK, 0.7, NEAR);
        fight.mob(EntityType.HUSK, -0.7, NEAR);
        fight.expect(fight.ability(), "refused");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.nearest > 0.04, "walked into one of them");
                    fight.expectCut(middle, 1);
                    fight.end("row of three");
                });
    }

    /**
     * Two swords are a pair, which still swings the old way (rule 22): the main hand's ability
     * begins all the same, as the move it is.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void withASwordInEachHandTheMainHandsAbilityCounts(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        Mob husk = fight.mob(EntityType.HUSK, 0, NEAR);
        fight.player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.DIAMOND_SWORD));
        fight.expect(fight.ability(), "refused with a pair");
        fight.expect(fight.node().equals("pass"), "it didn't begin");
        fight.after(
                LASTS + 1,
                () -> {
                    fight.expect(fight.gone().z > NEAR + 0.9, "not behind");
                    fight.expect(fight.off(husk) < 3, "not turned to them");
                    // What a pair's blow is worth is the pair's business.
                    fight.expect(husk.getHealth() < 1000, "the cut missed");
                    fight.end("pair");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theRowIsHurtOnlyAsTheBladePasses(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        for (double x : new double[] {0, 0.7, -0.7}) {
            fight.mob(EntityType.HUSK, x, 2);
        }
        fight.expect(fight.ability(), "refused");
        fight.after(10, () -> fight.mobs.forEach(mob -> fight.expectCut(mob, 0)));
        fight.after(
                14,
                () -> {
                    fight.mobs.forEach(mob -> fight.expectCut(mob, 1));
                    fight.end("timing against a row");
                });
    }

    /** The first tap lasts two ticks. The next taps release in the link window. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void oneTapPerBlowBeforeWeaving(GameTestHelper helper) {
        Fight fight = new Fight(helper, 9);
        fight.mob(EntityType.HUSK, 0, 2);
        for (int press : new int[] {0, 15, 23, 31}) {
            fight.after(
                    1 + press,
                    () ->
                            fight.expect(
                                    fight.send(InputMessage.Kind.PRESS, 0),
                                    "early tap at " + press));
            fight.after(
                    (press == 0 ? 3 : 2) + press,
                    () ->
                            fight.expect(
                                    fight.send(InputMessage.Kind.RELEASE, 0),
                                    "lost tap at " + press));
        }
        fight.after(37, () -> fight.expect(fight.ability(), "refused"));
        fight.after(
                60,
                () -> {
                    fight.expect(
                            fight.nodes.equals(
                                    List.of(
                                            "main 3",
                                            "rise 17",
                                            "level 25",
                                            "lunge 33",
                                            "pass 54")),
                            "lost a blow");
                    fight.end("film taps");
                });
    }
}
