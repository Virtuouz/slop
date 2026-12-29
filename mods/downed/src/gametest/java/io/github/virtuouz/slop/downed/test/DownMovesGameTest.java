package io.github.virtuouz.slop.downed.test;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import io.github.virtuouz.slop.downed.impl.DownMoves;
import io.github.virtuouz.slop.downed.impl.SeenDown;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;

/**
 * Which movement a body is in while its player is down, helps or gets up, from what a player's game
 * is told. The server's own players stand in for those in sight.
 */
public final class DownMovesGameTest implements FabricGameTest {
    private static SeenDown.Seen lies(double left, long now, String... helpers) {
        return new SeenDown.Seen(
                (float) left, 30, 0, helpers.length > 0 ? 4 : 0, List.of(helpers), now);
    }

    /** With a name that no other test's player has. */
    private static ServerPlayer join(GameTestHelper helper, Players players, double x, double z) {
        UUID id = UUID.randomUUID();
        ServerPlayer player =
                players.join(new GameProfile(id, "m" + id.toString().substring(0, 13)));
        player.setPos(helper.absoluteVec(new Vec3(x, 2, z)));
        player.xo = player.getX();
        player.zo = player.getZ();
        return player;
    }

    private static void does(
            GameTestHelper helper, ServerPlayer player, long now, ResourceLocation move) {
        var is = DownMoves.of(player, now);
        ResourceLocation id = is == null ? null : is.id();
        helper.assertTrue(
                move == null ? id == null : move.equals(id),
                "In tick " + now + " it is " + id + " instead of " + move);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoGoesDownFallsAndThenCrawls(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            does(helper, player, 0, null);
            DownMoves.told(player.getUUID(), player, lies(30, 0), 0);
            does(helper, player, 0, DownMoves.FALL);
            // The server tells how much time is left once a second.
            DownMoves.told(player.getUUID(), player, lies(29, 20), 20);
            does(helper, player, DownMoves.FALLS - 1, DownMoves.FALL);
            does(helper, player, DownMoves.FALLS, DownMoves.CRAWL);
            helper.assertTrue(
                    Math.abs(DownMoves.of(player, 20).gone() - 0) < 0.05, "Spent while falling");
            DownMoves.told(player.getUUID(), player, lies(15, 300), 300);
            helper.assertTrue(
                    Math.abs(DownMoves.of(player, 300).gone() - 0.5) < 0.01, "Half is not half");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theBlowDecidesTheFall(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            for (boolean behind : new boolean[] {false, true}) {
                ServerPlayer player = join(helper, players, 1, 3);
                player.setYBodyRot(0);
                var zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 2, 5);
                zombie.setPos(player.position().add(0, 0, behind ? -1.5 : 1.5));
                player.handleDamageEvent(player.damageSources().mobAttack(zombie));
                DownMoves.told(player.getUUID(), player, lies(30, 0), 0);
                does(helper, player, 5, behind ? DownMoves.FALL_FROM_BEHIND : DownMoves.FALL);
                zombie.discard();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoWasDownBeforeDoesntFallAgain(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            // They join, or come into sight.
            ServerPlayer player = join(helper, players, 1, 1);
            DownMoves.told(player.getUUID(), player, lies(12, 0), 0);
            does(helper, player, 0, DownMoves.CRAWL);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void helpingBeginsAndIsBrokenOff(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            ServerPlayer friend = join(helper, players, 2, 1);
            String name = friend.getScoreboardName();
            DownMoves.told(player.getUUID(), player, lies(25, 0), 0);
            does(helper, friend, 0, null);
            DownMoves.told(player.getUUID(), player, lies(24, 20, name), 20);
            does(helper, player, 30, DownMoves.HELPED);
            does(helper, friend, 30, DownMoves.HELP);
            helper.assertTrue(
                    DownMoves.of(friend, 30).other() == player
                            && DownMoves.of(player, 30).other() == friend,
                    "They don't know of each other");
            // A hit, or the helper walks away.
            DownMoves.told(player.getUUID(), player, lies(24, 40), 40);
            does(helper, player, 40, DownMoves.CRAWL);
            does(helper, friend, 40, null);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void oneHelperPullsThemUpAndTheOthersJustStand(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            ServerPlayer first = join(helper, players, 2, 1);
            ServerPlayer second = join(helper, players, 1, 2);
            String[] both = {first.getScoreboardName(), second.getScoreboardName()};
            DownMoves.told(player.getUUID(), player, lies(24, 0, both), 0);
            does(helper, second, 10, DownMoves.HELP);
            DownMoves.told(player.getUUID(), player, null, 80);
            does(helper, player, 80, DownMoves.RISE);
            does(helper, first, 80, DownMoves.PULL);
            does(helper, second, 80, null);
            // One of them goes on with something else, for good.
            first.swinging = true;
            does(helper, first, 95, null);
            first.swinging = false;
            does(helper, first, 96, null);
            does(helper, player, 96, DownMoves.RISE);
            does(helper, player, 80 + DownMoves.RISES, null);
            does(helper, player, 81, null);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void gettingUpAloneAndUnderACeiling(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            DownMoves.told(player.getUUID(), player, lies(24, 0), 0);
            DownMoves.told(player.getUUID(), player, null, 50);
            // It may turn out that they are dead.
            does(helper, player, 51, DownMoves.CRAWL);
            does(helper, player, 55, DownMoves.RISE_ALONE);
            player.setPose(Pose.SWIMMING);
            does(helper, player, 58, null);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anAttackEndsGettingUp(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            DownMoves.told(player.getUUID(), player, lies(24, 0), 0);
            DownMoves.told(player.getUUID(), player, null, 50);
            does(helper, player, 60, DownMoves.RISE_ALONE);
            MoveView.provide(one -> one == player ? Optional.of(new Attack()) : Optional.empty());
            try {
                does(helper, player, 61, null);
            } finally {
                MoveView.provide(one -> Optional.empty());
            }
            does(helper, player, 62, null);
        }
        helper.succeed();
    }

    /** Any move of a combat engine. */
    private record Attack() implements MoveView.Shown {
        @Override
        public ResourceLocation move() {
            return ResourceLocation.withDefaultNamespace("attack");
        }

        @Override
        public int action() {
            return 0;
        }

        @Override
        public String node() {
            return "";
        }

        @Override
        public double now(float partialTick) {
            return 0;
        }

        @Override
        public double tick(double time) {
            return 0;
        }

        @Override
        public double passage(double time) {
            return 1;
        }

        @Override
        public List<MoveView.Blow> blows() {
            return List.of();
        }

        @Override
        public Optional<MoveView.Throw> thrown() {
            return Optional.empty();
        }

        @Override
        public Vec3 at(String track, Vec3 fixed, double time) {
            return Vec3.ZERO;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whoDiesDownStaysDown(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            ServerPlayer friend = join(helper, players, 2, 1);
            DownMoves.told(player.getUUID(), player, lies(2, 0, friend.getScoreboardName()), 0);
            DownMoves.told(player.getUUID(), player, null, 20);
            player.setHealth(0);
            does(helper, player, 21, DownMoves.DIE);
            does(helper, friend, 21, null);
            does(helper, player, 39, DownMoves.DIE);
            // They come back.
            player.setHealth(20);
            does(helper, player, 60, null);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swingingOnTheGroundChangesNothing(GameTestHelper helper) {
        try (Players players = new Players(helper)) {
            ServerPlayer player = join(helper, players, 1, 1);
            DownMoves.told(player.getUUID(), player, lies(24, 0), 0);
            player.swing(InteractionHand.MAIN_HAND);
            does(helper, player, 40, DownMoves.CRAWL);
        }
        helper.succeed();
    }
}
