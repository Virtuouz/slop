package io.github.virtuouz.slop.armor.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.impl.shell.Shells;
import io.github.virtuouz.slop.armor.impl.trim.KeyMessage;
import io.github.virtuouz.slop.armor.impl.trim.KeyMessage.Key;
import io.github.virtuouz.slop.armor.impl.trim.Marks;
import io.github.virtuouz.slop.armor.impl.trim.WaterBorn;
import io.github.virtuouz.slop.armor.impl.trim.WingBeat;
import io.github.virtuouz.slop.core.api.combat.Jumps;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundKeepAlivePacket;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ServerboundKeepAlivePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.armortrim.ArmorTrim;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * Trims that move their wearer. The players here move as real ones do: by the messages of their
 * game, which the server checks and may refuse.
 */
public final class TrimMoveGameTest implements FabricGameTest {
    private static final double GRAVITY = 0.08;

    // Whom these rules of the test are about, as rules stay for all tests.
    private static final Set<UUID> FIGHTING = new HashSet<>();
    private static final Map<UUID, List<BlockPos>> ASKED = new HashMap<>();
    private static final Map<UUID, Consumer<BlockPos>> LISTENS = new HashMap<>();
    private static final Set<BlockPos> CLAIMED = new HashSet<>();
    private static final Map<UUID, Integer> STEPS = new HashMap<>();

    static {
        MayMove.rule(
                ResourceLocation.parse("slop_armor_test:fight"),
                request ->
                        FIGHTING.contains(request.player().getUUID())
                                ? Optional.of(Component.literal("fight"))
                                : Optional.empty());
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> {
            ASKED.computeIfAbsent(player.getUUID(), key -> new ArrayList<>()).add(pos.immutable());
            LISTENS.getOrDefault(player.getUUID(), at -> {}).accept(pos);
            return !CLAIMED.contains(pos);
        });
        // Something that wants any jump while sneaking.
        Jumps.use(
                ResourceLocation.parse("slop_armor_test:step"),
                100,
                player ->
                        STEPS.containsKey(player.getUUID()) && player.isShiftKeyDown()
                                ? () -> STEPS.merge(player.getUUID(), 1, Integer::sum)
                                : null);
    }

    /** A player and what their own game would do with them. */
    private static final class Walker {
        private final GameTestHelper helper;
        private final ServerPlayer player;
        private final EmbeddedChannel sent;
        private Vec3 speed = Vec3.ZERO;
        // On its way to their game.
        private Vec3 given;
        private boolean ground = true;
        // While their game flies them.
        private boolean flies;
        private boolean leapt;
        private boolean left;
        private int back;
        private double top;

        private Walker(GameTestHelper helper, Vec3 at) {
            this.helper = helper;
            for (BlockPos floor : BlockPos.betweenClosed(0, 1, 0, 8, 1, 8)) {
                helper.setBlock(floor, Blocks.STONE);
            }
            // Like the game's own mock player, but the test can read what is sent to them.
            var server = helper.getLevel().getServer();
            CommonListenerCookie cookie =
                    CommonListenerCookie.createInitial(
                            new GameProfile(UUID.randomUUID(), "walker"), false);
            player =
                    new ServerPlayer(
                            server,
                            helper.getLevel(),
                            cookie.gameProfile(),
                            cookie.clientInformation());
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            sent = new EmbeddedChannel(connection);
            server.getPlayerList().placeNewPlayer(connection, player, cookie);
            player.setGameMode(GameType.SURVIVAL);
            player.setInvulnerable(false);
            answer();
            Vec3 there = helper.absoluteVec(at);
            player.connection.teleport(there.x, there.y, there.z, 0, 0);
            answer();
            player.connection.resetPosition();
            // Nothing hurts a player who has just joined.
            for (int i = 0; i < 70; i++) {
                player.tick();
            }
            move(Vec3.ZERO, true);
            helper.onEachTick(this::tick);
        }

        /** Their game flies on, and then the server does all it does for a connected player. */
        private void tick() {
            if (left) {
                return;
            }
            if (flies) {
                hear();
                double height = height(2);
                boolean lands = height + speed.y <= 0;
                move(lands ? new Vec3(0, -height, 0) : speed, lands);
                flies = !lands;
                top = Math.max(top, height(2));
            }
            player.connection.tick();
            alive();
        }

        /**
         * Answers when the server asks whether they are still there, as their game does. The server
         * counts real seconds for that, not ticks: without an answer it puts a player out after
         * half a minute, which a test can take on a busy computer.
         */
        private void alive() {
            sent.flush();
            sent.outboundMessages()
                    .removeIf(packet -> {
                        if (!(packet instanceof ClientboundKeepAlivePacket asked)) {
                            return false;
                        }
                        player.connection.handleKeepAlive(
                                new ServerboundKeepAlivePacket(asked.getId()));
                        return true;
                    });
        }

        private void land() {
            flies = false;
            given = null;
            player.setDeltaMovement(Vec3.ZERO);
            move(new Vec3(0, -height(2), 0), true);
        }

        /** Tells the server that the game has put the player where it said. */
        private void answer() {
            for (int id = 0; id < 40; id++) {
                player.connection.handleAcceptTeleportPacket(
                        new ServerboundAcceptTeleportationPacket(id));
            }
        }

        private void trims(String pattern, int pieces) {
            for (int i = 0; i < 4; i++) {
                ItemStack stack =
                        i < pieces ? new ItemStack(TestArmor.NETHERITE.get(i)) : ItemStack.EMPTY;
                if (i < pieces) {
                    stack.set(DataComponents.TRIM, trim(helper, pattern));
                }
                player.setItemSlot(TestArmor.SLOTS.get(i), stack);
            }
            player.doTick();
        }

        private void sneak(boolean down) {
            player.connection.handlePlayerCommand(
                    new ServerboundPlayerCommandPacket(
                            player,
                            down
                                    ? ServerboundPlayerCommandPacket.Action.PRESS_SHIFT_KEY
                                    : ServerboundPlayerCommandPacket.Action.RELEASE_SHIFT_KEY));
        }

        private void sprint(boolean on) {
            player.connection.handlePlayerCommand(
                    new ServerboundPlayerCommandPacket(
                            player,
                            on
                                    ? ServerboundPlayerCommandPacket.Action.START_SPRINTING
                                    : ServerboundPlayerCommandPacket.Action.STOP_SPRINTING));
        }

        private void key(Key key) {
            player.connection.handleCustomPayload(
                    new ServerboundCustomPayloadPacket(new KeyMessage(key)));
        }

        /** One step, as the game tells it. Counts how often the server puts the player back. */
        private void move(Vec3 by, boolean onGround) {
            Vec3 to = player.position().add(by);
            player.connection.handleMovePlayer(
                    new ServerboundMovePlayerPacket.Pos(to.x, to.y, to.z, onGround));
            if (player.position().distanceTo(to) > 1e-6) {
                back++;
                answer();
            }
            ground = onGround;
        }

        private void jump() {
            leapt = false;
            given = null;
            sent.releaseOutbound();
            speed = new Vec3(0, 0.42, 0);
            move(speed, false);
            flies = true;
        }

        /** The speed the server sends takes a tick to reach their game, which flies on with it. */
        private void hear() {
            if (given != null) {
                speed = given;
                leapt |= speed.y > 0.45;
                given = null;
            } else {
                speed = new Vec3(0, (speed.y - GRAVITY) * 0.98, 0);
            }
            sent.flush();
            for (Object packet = sent.readOutbound();
                    packet != null;
                    packet = sent.readOutbound()) {
                if (packet instanceof ClientboundSetEntityMotionPacket motion
                        && motion.getId() == player.getId()) {
                    given = new Vec3(motion.getXa(), motion.getYa(), motion.getZa());
                }
                ReferenceCountUtil.release(packet);
            }
        }

        private double height(double above) {
            return player.getY() - helper.absoluteVec(new Vec3(0, above, 0)).y;
        }

        private void gone() {
            left = true;
            helper.getLevel().getServer().getPlayerList().remove(player);
            sent.releaseOutbound();
        }
    }

    private static ArmorTrim trim(GameTestHelper helper, String pattern) {
        var registries = helper.getLevel().registryAccess();
        return new ArmorTrim(
                registries
                        .registryOrThrow(Registries.TRIM_MATERIAL)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.TRIM_MATERIAL,
                                        ResourceLocation.parse("slop_armor_test:plain"))),
                registries
                        .registryOrThrow(Registries.TRIM_PATTERN)
                        .getHolderOrThrow(
                                ResourceKey.create(
                                        Registries.TRIM_PATTERN, ResourceLocation.parse(pattern))));
    }

    // Flow

    /** Up as far as promised, down again, and unhurt, without the server putting them back. */
    private static void leaps(GameTestHelper helper, int pieces, double wanted) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        walker.trims("flow", pieces);
        float health = walker.player.getHealth();
        walker.sneak(true);
        helper.runAfterDelay(25, walker::jump);
        helper.runAfterDelay(
                112,
                () -> {
                    helper.assertTrue(walker.ground, "Still in the air");
                    helper.assertTrue(
                            Math.abs(walker.top - wanted) < 0.1,
                            "Up " + walker.top + ", not " + wanted);
                    helper.assertTrue(walker.back == 0, "Put back " + walker.back + " times");
                    helper.assertTrue(
                            walker.player.getHealth() == health,
                            "Hurt: " + walker.player.getHealth());
                    walker.gone();
                    helper.succeed();
                });
    }

    // Without the barriers that the game puts over a test.
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, skyAccess = true)
    public void flowLeapsFourBlocksWithOnePiece(GameTestHelper helper) {
        leaps(helper, 1, 4);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, skyAccess = true)
    public void flowLeapsEightBlocksWithFourPieces(GameTestHelper helper) {
        leaps(helper, 4, 8);
    }

    /** Jumps after so many ticks of sneaking, and says whether it was a leap. */
    private static void tries(
            Walker walker, int at, int sneaks, int stands, Consumer<Boolean> then) {
        GameTestHelper helper = walker.helper;
        Runnable begin = () -> walker.sneak(true);
        if (at == 0) {
            begin.run();
        } else {
            helper.runAfterDelay(at, begin);
        }
        if (stands > 0) {
            helper.runAfterDelay(at + sneaks, () -> walker.sneak(false));
        }
        int jump = at + sneaks + stands;
        helper.runAfterDelay(jump, walker::jump);
        helper.runAfterDelay(
                jump + 4,
                () -> {
                    boolean leapt = walker.leapt;
                    walker.sneak(false);
                    // Back down, so that the next one starts from the ground.
                    walker.land();
                    then.accept(leapt);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void flowHasToGatherAndToRest(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        walker.trims("flow", 4);
        tries(walker, 0, 12, 0, leapt -> helper.assertFalse(leapt, "After half a second"));
        tries(walker, 20, 24, 5, leapt -> helper.assertTrue(leapt, "Stood up first"));
        tries(walker, 60, 24, 0, leapt -> helper.assertFalse(leapt, "Rested only two seconds"));
        // Another set in between: the rest is the player's, not the armor's.
        helper.runAfterDelay(95, () -> walker.trims("flow", 0));
        helper.runAfterDelay(97, () -> walker.trims("flow", 4));
        tries(walker, 100, 20, 0, leapt -> helper.assertFalse(leapt, "New armor, old rest"));
        tries(walker, 135, 24, 14, leapt -> helper.assertFalse(leapt, "Stood around too long"));
        tries(walker, 180, 24, 0, leapt -> helper.assertTrue(leapt, "Rested"));
        helper.runAfterDelay(
                210,
                () -> {
                    walker.gone();
                    helper.succeed();
                });
    }

    /** One jump, one use: who gets it goes by what is ready. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void aReadyFlowGoesBeforeAStep(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        UUID id = walker.player.getUUID();
        walker.trims("flow", 4);
        STEPS.put(id, 0);
        tries(
                walker,
                0,
                24,
                0,
                leapt -> {
                    helper.assertTrue(leapt, "Ready");
                    helper.assertTrue(STEPS.get(id) == 0, "Both had the jump");
                });
        tries(
                walker,
                35,
                24,
                0,
                leapt -> {
                    helper.assertFalse(leapt, "Resting");
                    helper.assertTrue(STEPS.get(id) == 1, "No step while Flow rests");
                });
        helper.runAfterDelay(110, () -> FIGHTING.add(id));
        tries(
                walker,
                115,
                24,
                0,
                leapt -> {
                    helper.assertFalse(leapt, "Refused");
                    helper.assertTrue(STEPS.get(id) == 2, "Flow kept a jump it may not have");
                    FIGHTING.remove(id);
                });
        tries(
                walker,
                150,
                24,
                0,
                leapt -> {
                    helper.assertTrue(leapt, "A refusal must cost no rest");
                    helper.assertTrue(STEPS.get(id) == 2, "Both had the jump");
                });
        helper.runAfterDelay(185, () -> walker.trims("flow", 0));
        tries(
                walker,
                280,
                24,
                0,
                leapt -> {
                    helper.assertFalse(leapt, "Not worn");
                    helper.assertTrue(STEPS.get(id) == 3, "Only the step");
                    STEPS.remove(id);
                    walker.gone();
                    helper.succeed();
                });
    }

    /** The same with real rift armor: the leap spends nothing of the step. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void aLeapLeavesTheRiftReady(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 2));
        ServerPlayer player = walker.player;
        walker.trims("flow", 4);
        for (int i = 0; i < 2; i++) {
            player.setItemSlot(
                    TestArmor.SLOTS.get(i),
                    Shells.create(
                            Shells.PIECES.get(i), SlopArmor.id("rift_set"), Optional.empty(), 1));
        }
        player.doTick();
        double from = player.getZ();
        tries(
                walker,
                0,
                24,
                0,
                leapt -> {
                    helper.assertTrue(leapt, "No leap");
                    helper.assertTrue(Math.abs(player.getZ() - from) < 0.01, "It also stepped");
                });
        tries(
                walker,
                35,
                4,
                0,
                leapt -> {
                    helper.assertFalse(leapt, "Leapt again");
                    helper.assertTrue(player.getZ() - from > 2, "No step");
                    walker.gone();
                    helper.succeed();
                });
    }

    // Vex

    // The wall is in the south, with the player right in front of it.
    private static final Vec3 BEFORE_WALL = new Vec3(4.5, 2, 1.69);

    private static void wall(GameTestHelper helper, int from, int to, Block block) {
        for (int z = from; z <= to; z++) {
            for (int x = 2; x <= 6; x++) {
                for (int y = 2; y <= 4; y++) {
                    helper.setBlock(x, y, z, block);
                }
            }
        }
        for (int z = 0; z <= 9; z++) {
            for (int x = 2; x <= 6; x++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    /** Presses for a little over a second, and gives how far south that led. */
    private static void presses(
            GameTestHelper helper, int pieces, Consumer<Walker> before, Consumer<Walker> after) {
        Walker walker = new Walker(helper, BEFORE_WALL);
        walker.trims("vex", pieces);
        before.accept(walker);
        walker.sneak(true);
        helper.runAfterDelay(1, () -> walker.key(Key.PRESS));
        helper.runAfterDelay(
                28,
                () -> {
                    after.accept(walker);
                    LISTENS.remove(walker.player.getUUID());
                    FIGHTING.remove(walker.player.getUUID());
                    walker.gone();
                    helper.succeed();
                });
    }

    private static double south(Walker walker) {
        return walker.helper.relativeVec(walker.player.position()).z;
    }

    /** Stands free on the far side, and the player's game can go on from there. */
    private static void passed(Walker walker, double z) {
        GameTestHelper helper = walker.helper;
        helper.assertTrue(Math.abs(south(walker) - z) < 0.05, "At " + south(walker));
        helper.assertTrue(
                helper.getLevel().noCollision(walker.player), "In a block after the passage");
        walker.answer();
        int before = walker.back;
        walker.move(new Vec3(0, 0, 0.1), true);
        helper.assertTrue(walker.back == before, "The server puts them back");
    }

    private static void stayed(Walker walker, String why) {
        walker.helper.assertTrue(
                Math.abs(south(walker) - BEFORE_WALL.z) < 0.01, why + ": at " + south(walker));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexPassesOneBlockWithOnePiece(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        presses(
                helper,
                1,
                walker -> {},
                walker -> {
                    passed(walker, 3.32);
                    List<BlockPos> asked = ASKED.get(walker.player.getUUID());
                    helper.assertTrue(
                            asked.size() == 4, "Two in the wall and both floors: " + asked);
                    helper.assertBlockPresent(Blocks.STONE_BRICKS, 4, 2, 2);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexDoesNotPassTwoBlocksWithOnePiece(GameTestHelper helper) {
        wall(helper, 2, 3, Blocks.STONE_BRICKS);
        presses(helper, 1, walker -> {}, walker -> stayed(walker, "Too thick"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexPassesFourBlocksWithFourPieces(GameTestHelper helper) {
        wall(helper, 2, 5, Blocks.STONE_BRICKS);
        presses(helper, 4, walker -> {}, walker -> passed(walker, 6.32));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexStopsAtWhatNobodyCanBreak(GameTestHelper helper) {
        wall(helper, 2, 3, Blocks.STONE_BRICKS);
        helper.setBlock(4, 3, 3, Blocks.BEDROCK);
        presses(
                helper,
                4,
                walker -> {},
                walker -> {
                    stayed(walker, "Bedrock");
                    helper.assertTrue(
                            !ASKED.containsKey(walker.player.getUUID()),
                            "Asked for nothing to gain");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexStopsAtTheBlocksOfItsTag(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.OBSIDIAN);
        presses(helper, 4, walker -> {}, walker -> stayed(walker, "Obsidian"));
    }

    /** The second layer leaves no room for a head, so the way ends behind the third. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void vexComesOutOnlyWhereAWholeBodyFits(GameTestHelper helper) {
        wall(helper, 2, 4, Blocks.STONE_BRICKS);
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(x, 2, 3, Blocks.AIR);
        }
        presses(helper, 3, walker -> {}, walker -> passed(walker, 5.32));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexComesOutInNoLava(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        for (int x = 2; x <= 6; x++) {
            helper.setBlock(x, 2, 4, Blocks.STONE_BRICKS);
            helper.setBlock(x, 3, 4, Blocks.STONE_BRICKS);
        }
        helper.setBlock(4, 2, 3, Blocks.LAVA);
        presses(helper, 1, walker -> {}, walker -> stayed(walker, "Lava"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexNeedsAFloorBehindTheWall(GameTestHelper helper) {
        // The test's own floor is what is left, so the wall stands high above it.
        for (int y = 6; y <= 8; y++) {
            helper.setBlock(4, y, 2, Blocks.STONE_BRICKS);
        }
        helper.setBlock(4, 5, 1, Blocks.STONE);
        presses(
                helper,
                4,
                walker -> {
                    Vec3 up = helper.absoluteVec(new Vec3(4.5, 6, 1.69));
                    walker.player.connection.teleport(up.x, up.y, up.z, 0, 0);
                    walker.answer();
                    walker.move(Vec3.ZERO, true);
                },
                walker -> stayed(walker, "Into the depth"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexAsksWhoProtectsLand(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        // Only the floor behind the wall is claimed.
        BlockPos claimed = helper.absolutePos(new BlockPos(4, 1, 3));
        CLAIMED.add(claimed);
        presses(
                helper,
                4,
                walker -> {},
                walker -> {
                    CLAIMED.remove(claimed);
                    stayed(walker, "Claimed land");
                    List<BlockPos> asked = ASKED.get(walker.player.getUUID());
                    helper.assertTrue(
                            asked.size() == Set.copyOf(asked).size(),
                            "Asked again and again: " + asked);
                });
    }

    /** A mod that breaks more than one block at once, and does so on a mere question. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void vexLooksAgainAfterAsking(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        presses(
                helper,
                1,
                walker ->
                        LISTENS.put(
                                walker.player.getUUID(),
                                at -> {
                                    for (int y = 2; y <= 4; y++) {
                                        helper.setBlock(4, y, 3, Blocks.STONE);
                                    }
                                }),
                walker -> stayed(walker, "Would end in the new block"));
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void vexLeadsNobodyOutOfAFight(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        presses(
                helper,
                4,
                walker -> FIGHTING.add(walker.player.getUUID()),
                walker -> stayed(walker, "In a fight"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void vexNeedsPressingAndRests(GameTestHelper helper) {
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        wall(helper, 4, 4, Blocks.STONE_BRICKS);
        Walker walker = new Walker(helper, BEFORE_WALL);
        walker.trims("vex", 4);
        walker.sneak(true);
        // Only standing there, as anybody does who opens a chest or hides.
        helper.runAfterDelay(30, () -> stayed(walker, "Not pressing"));
        helper.runAfterDelay(31, () -> walker.key(Key.PRESS));
        helper.runAfterDelay(41, () -> walker.key(Key.LET_GO));
        helper.runAfterDelay(43, () -> walker.key(Key.PRESS));
        helper.runAfterDelay(58, () -> stayed(walker, "Let go in between"));
        helper.runAfterDelay(70, () -> passed(walker, 3.32));
        helper.runAfterDelay(
                71,
                () -> {
                    walker.key(Key.LET_GO);
                    walker.move(new Vec3(0, 0, 3.69 - south(walker)), true);
                    walker.key(Key.PRESS);
                });
        helper.runAfterDelay(
                100,
                () -> {
                    helper.assertTrue(south(walker) < 4, "Without a rest");
                    walker.gone();
                    helper.succeed();
                });
    }

    // Spire

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300)
    public void spireBeatsOnlyWhileGlidingAndRests(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        ServerPlayer player = walker.player;
        walker.trims("spire", 4);
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        player.doTick();
        ResourceLocation spire = ResourceLocation.parse("spire");
        helper.assertTrue(
                Trims.step(player, spire) == 4, "Three and elytra: " + Trims.step(player, spire));
        Map<String, Integer> flaps = new HashMap<>();
        walker.key(Key.BEAT);
        flaps.put("ground", rests(player));
        player.startFallFlying();
        walker.key(Key.BEAT);
        flaps.put("gliding", rests(player));
        helper.assertTrue(flaps.get("ground") == 0, "Beat on the ground");
        helper.assertTrue(flaps.get("gliding") == 100, "Rests " + flaps.get("gliding"));
        helper.runAfterDelay(
                50,
                () -> {
                    player.startFallFlying();
                    walker.key(Key.BEAT);
                    helper.assertTrue(rests(player) <= 51, "Beat while it rested");
                });
        helper.runAfterDelay(
                104,
                () -> {
                    FIGHTING.add(player.getUUID());
                    player.startFallFlying();
                    walker.key(Key.BEAT);
                    helper.assertTrue(rests(player) == 0, "Beat in a fight");
                    FIGHTING.remove(player.getUUID());
                    player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
                    player.doTick();
                    helper.assertTrue(
                            Trims.step(player, spire) == 2, "Two and elytra are not three");
                    walker.gone();
                    helper.succeed();
                });
    }

    /** What moves the player's body for them doesn't get to use their trims. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void nothingMovesWhoIsHeld(GameTestHelper helper) {
        Walker flow = new Walker(helper, new Vec3(1.5, 2, 6.5));
        Walker vex = new Walker(helper, BEFORE_WALL);
        Walker spire = new Walker(helper, new Vec3(7, 2, 6.5));
        wall(helper, 2, 2, Blocks.STONE_BRICKS);
        flow.trims("flow", 4);
        vex.trims("vex", 4);
        spire.trims("spire", 4);
        spire.player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.ELYTRA));
        spire.player.doTick();
        List<Walker> all = List.of(flow, vex, spire);
        // One that was ready before it was held.
        flow.sneak(true);
        vex.sneak(true);
        helper.runAfterDelay(
                25,
                () -> {
                    all.forEach(walker -> ArmorEffectGameTest.HELD.add(walker.player.getUUID()));
                    flow.jump();
                    vex.key(Key.PRESS);
                    spire.player.startFallFlying();
                    spire.key(Key.BEAT);
                    helper.assertTrue(rests(spire.player) == 0, "Spire beat while held");
                });
        helper.runAfterDelay(
                55,
                () -> {
                    helper.assertTrue(!flow.leapt, "Flow leapt while held");
                    stayed(vex, "Held");
                    all.forEach(walker -> {
                        ArmorEffectGameTest.HELD.remove(walker.player.getUUID());
                        walker.gone();
                    });
                    helper.succeed();
                });
    }

    private static int rests(ServerPlayer player) {
        return Marks.left(player, SlopArmor.id("beat_wings"), 5);
    }

    /** As fast as with a rocket, whatever the start. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBeatPushesLikeARocket(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        walker.player.setDeltaMovement(0, -0.8, 0.2);
        for (int i = 0; i < 12; i++) {
            WingBeat.push(walker.player);
        }
        double speed = walker.player.getDeltaMovement().dot(walker.player.getLookAngle());
        helper.assertTrue(Math.abs(speed - 1.7) < 0.02, "At " + speed);
        walker.gone();
        helper.succeed();
    }

    // Dune

    private static double faster(Walker walker) {
        var found =
                walker.player
                        .getAttribute(Attributes.MOVEMENT_SPEED)
                        .getModifier(SlopArmor.id("long_run"));
        return found == null ? 0 : found.amount();
    }

    /** Runs in a circle, as the test's place is small. */
    private static void run(Walker walker, int from, int to) {
        for (int i = from; i < to; i++) {
            double turn = i * 0.2;
            walker.helper.runAfterDelay(
                    i,
                    () ->
                            walker.move(
                                    new Vec3(Math.cos(turn) * 0.28, 0, Math.sin(turn) * 0.28),
                                    true));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void duneRunsFasterUntilSomethingHappens(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 2.5));
        ServerPlayer player = walker.player;
        walker.trims("dune", 4);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(1, 2, 7));
        walker.sprint(true);
        run(walker, 1, 560);
        helper.runAfterDelay(70, () -> is(helper, walker, 0, "Before four seconds"));
        helper.runAfterDelay(90, () -> is(helper, walker, 0.4, "After four seconds"));
        helper.runAfterDelay(
                95,
                () -> {
                    cow.hurt(player.damageSources().playerAttack(player), 1);
                    is(helper, walker, 0, "After a strike");
                });
        helper.runAfterDelay(185, () -> is(helper, walker, 0.4, "Again"));
        helper.runAfterDelay(
                190,
                () -> {
                    player.hurt(player.damageSources().generic(), 1);
                    is(helper, walker, 0, "Hit");
                });
        helper.runAfterDelay(280, () -> is(helper, walker, 0.4, "And again"));
        helper.runAfterDelay(285, () -> walker.sprint(false));
        helper.runAfterDelay(288, () -> is(helper, walker, 0, "Only walking"));
        helper.runAfterDelay(290, () -> walker.sprint(true));
        helper.runAfterDelay(380, () -> is(helper, walker, 0.4, "Once more"));
        helper.runAfterDelay(385, () -> walker.trims("dune", 1));
        helper.runAfterDelay(388, () -> is(helper, walker, 0.15, "Three pieces off"));
        helper.runAfterDelay(
                390,
                () -> {
                    walker.trims("dune", 0);
                    is(helper, walker, 0, "Taken off");
                    walker.gone();
                    helper.succeed();
                });
    }

    private static void is(GameTestHelper helper, Walker walker, double wanted, String when) {
        helper.assertTrue(faster(walker) == wanted, when + ": " + faster(walker));
    }

    // Tide

    @GameTest(template = EMPTY_STRUCTURE)
    public void tideMakesAirLast(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        double[] wanted = {120, 60, 40, 30, 0};
        for (int pieces = 0; pieces <= 4; pieces++) {
            walker.trims("tide", pieces);
            int used = 0;
            for (int tick = 0; tick < 120; tick++) {
                walker.player.tickCount++;
                used += 300 - WaterBorn.breathe(walker.player, 300, left -> left - 1);
            }
            helper.assertTrue(used == wanted[pieces], pieces + " pieces use " + used);
        }
        walker.gone();
        helper.succeed();
    }

    /** The pull of the look has to give the promised speed, up and down. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void tideDivesAsMuchFasterAsItSwims(GameTestHelper helper) {
        Walker walker = new Walker(helper, new Vec3(4, 2, 4));
        for (double pull : List.of(0.06, 0.085)) {
            walker.trims("tide", 0);
            double plain = dives(WaterBorn.pull(walker.player, pull));
            walker.trims("tide", 4);
            double trimmed = dives(WaterBorn.pull(walker.player, pull));
            helper.assertTrue(
                    Math.abs(trimmed / plain - 2) < 0.01,
                    trimmed / plain + " times as fast at " + pull);
        }
        helper.assertTrue(WaterBorn.speed(walker.player) == 2, "Not twice as fast");
        walker.gone();
        helper.succeed();
    }

    private static double dives(double pull) {
        double speed = 0;
        for (int i = 0; i < 200; i++) {
            speed = (speed + (1 - speed) * pull) * 0.8;
        }
        return speed;
    }
}
