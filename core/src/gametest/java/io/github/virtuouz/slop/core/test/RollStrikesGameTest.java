package io.github.virtuouz.slop.core.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.RollStrikes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The step that a blow after a roll takes. The test tells of rolls and swings itself. */
public final class RollStrikesGameTest implements FabricGameTest {
    // What each player is offered, and whose offer carried them.
    private static final Map<UUID, Map<String, Double>> OFFERS = new HashMap<>();
    private static final Map<UUID, List<String>> TAKEN = new HashMap<>();
    // Between a player's side and that of the zombie, which stand 6 apart.
    private static final double GAP = 6 - 0.6;

    static {
        offer("short");
        offer("long");
    }

    private static void offer(String name) {
        RollStrikes.offer(
                TestGear.id(name),
                new RollStrikes.Stride() {
                    @Override
                    public double blocks(ServerPlayer player, boolean heavy) {
                        return OFFERS.getOrDefault(player.getUUID(), Map.of())
                                .getOrDefault(name, 0.0);
                    }

                    @Override
                    public void taken(ServerPlayer player, Entity target) {
                        TAKEN.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(name);
                    }
                });
    }

    // The mock server player is who strikes. Only the test ticks them.
    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, Map<String, Double> offers) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        OFFERS.put(player.getUUID(), offers);
        stand(helper, player);
        return player;
    }

    private static void stand(GameTestHelper helper, ServerPlayer player) {
        player.setPos(helper.absoluteVec(new Vec3(1, 2, 4)));
        // Toward the other end, whichever way the test lies.
        player.lookAt(
                net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,
                helper.absoluteVec(new Vec3(7, 3.2, 4)));
        player.setOnGround(true);
        player.setDeltaMovement(Vec3.ZERO);
        player.hurtMarked = false;
    }

    private static Mob zombie(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            helper.setBlock(x, 1, 4, Blocks.STONE);
        }
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new Vec3(7, 2, 4));
        zombie.setNoGravity(true);
        return zombie;
    }

    private static void roll(ServerPlayer player) {
        CombatSignals.ROLL.invoker().onRoll(player, player.position(), player.getLookAngle());
        CombatSignals.ROLL_END.invoker().onRollEnd(player);
    }

    private static void swing(ServerPlayer player) {
        CombatSignals.SWING.invoker().onSwing(player, false);
    }

    private static void took(GameTestHelper helper, ServerPlayer player, String... wanted) {
        List<String> taken = TAKEN.getOrDefault(player.getUUID(), List.of());
        helper.assertTrue(taken.equals(List.of(wanted)), "Carried by " + taken);
    }

    private static void leave(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void twoOffersAreOneStepAndTheLongerCounts(GameTestHelper helper) {
        zombie(helper);
        ServerPlayer player = player(helper, Map.of("short", 2.0, "long", 6.0));
        roll(player);
        swing(player);
        took(helper, player, "long");
        Vec3 from = player.position();
        // What their game would do with each message. The server itself moves nobody.
        Vec3[] gone = {Vec3.ZERO};
        int[] messages = {0};
        helper.onEachTick(() -> {
            if (!player.getDeltaMovement().equals(Vec3.ZERO)) {
                messages[0]++;
                gone[0] = gone[0].add(player.getDeltaMovement());
            }
        });
        helper.runAfterDelay(
                12,
                () -> {
                    double blocks = gone[0].horizontalDistance();
                    helper.assertTrue(
                            Math.abs(blocks - (GAP - 1)) < 0.01, "Went " + blocks + " blocks");
                    helper.assertTrue(messages[0] <= 5, "It took " + messages[0] + " messages");
                    helper.assertTrue(player.getDeltaMovement().equals(Vec3.ZERO), "They slide on");
                    helper.assertTrue(player.position().equals(from), "The server moved them");
                    // The second blow is an ordinary one.
                    swing(player);
                    took(helper, player, "long");
                    leave(helper, player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyRightAfterARollAndOnlyWithinReach(GameTestHelper helper) {
        Mob zombie = zombie(helper);
        ServerPlayer calm = player(helper, Map.of("long", 6.0));
        swing(calm);
        took(helper, calm);
        ServerPlayer little = player(helper, Map.of("short", 3.0));
        roll(little);
        swing(little);
        took(helper, little);
        ServerPlayer away = player(helper, Map.of("long", 6.0));
        away.setYRot(away.getYRot() + 90);
        roll(away);
        swing(away);
        took(helper, away);
        ServerPlayer none = player(helper, Map.of());
        roll(none);
        swing(none);
        took(helper, none);
        ServerPlayer blind = player(helper, Map.of("long", 6.0));
        helper.setBlock(4, 2, 4, Blocks.STONE);
        helper.setBlock(4, 3, 4, Blocks.STONE);
        roll(blind);
        swing(blind);
        took(helper, blind);
        helper.setBlock(4, 2, 4, Blocks.AIR);
        helper.setBlock(4, 3, 4, Blocks.AIR);
        ServerPlayer late = player(helper, Map.of("long", 6.0));
        roll(late);
        ServerPlayer early = player(helper, Map.of("long", 6.0));
        roll(early);
        helper.runAfterDelay(
                15,
                () -> {
                    stand(helper, early);
                    swing(early);
                    took(helper, early, "long");
                });
        helper.runAfterDelay(
                25,
                () -> {
                    stand(helper, late);
                    swing(late);
                    took(helper, late);
                    helper.assertTrue(zombie.isAlive(), "The zombie is gone");
                    leave(helper, calm, little, away, none, blind, late, early);
                    helper.succeed();
                });
    }

    /** A villager is nobody to strike, and neither is another player without PvP. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "roll_strikes_pvp")
    public void nobodyIsCarriedToWhomTheyMayNotHarm(GameTestHelper helper) {
        zombie(helper).discard();
        var server = helper.getLevel().getServer();
        boolean before = server.isPvpAllowed();
        ServerPlayer other = player(helper, Map.of());
        other.setPos(helper.absoluteVec(new Vec3(7, 2, 4)));
        ServerPlayer player = player(helper, Map.of("long", 6.0));
        try {
            server.setPvpAllowed(false);
            roll(player);
            swing(player);
            took(helper, player);
            server.setPvpAllowed(true);
            roll(player);
            swing(player);
            took(helper, player, "long");
        } finally {
            server.setPvpAllowed(before);
        }
        other.setPos(other.position().add(0, 50, 0));
        helper.spawnWithNoFreeWill(EntityType.VILLAGER, new Vec3(7, 2, 4));
        roll(player);
        swing(player);
        took(helper, player, "long");
        leave(helper, player, other);
        helper.succeed();
    }
}
