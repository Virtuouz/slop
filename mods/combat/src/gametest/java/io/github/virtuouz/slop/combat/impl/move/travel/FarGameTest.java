package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.Steps;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Places far from the body, as a tampered game or a rider's sends them. Before, the server looked
 * at the ground every 0.05 blocks of the way back from there, and stood still for as long.
 */
public final class FarGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, 1);
    private static final double FINE = 0.05;
    private static final double HAIR = 1.0E-3;

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
    }

    /** As {@link Steps#stayUp} was before it had a limit, word for word. */
    private static Vec3 before(Entity entity, Vec3 move, double lowest) {
        if (stands(entity, HAIR, move.x, move.z, lowest) || !stands(entity, 0, 0, 0, lowest)) {
            return move;
        }
        double x = move.x;
        double z = move.z;
        while (x != 0 && !stands(entity, HAIR, x, 0, lowest)) {
            x = less(x);
        }
        while (z != 0 && !stands(entity, HAIR, 0, z, lowest)) {
            z = less(z);
        }
        while (x != 0 && z != 0 && !stands(entity, HAIR, x, z, lowest)) {
            x = less(x);
            z = less(z);
        }
        return new Vec3(x, move.y, z);
    }

    private static double less(double move) {
        return Math.abs(move) <= FINE ? 0 : move - Math.signum(move) * FINE;
    }

    private static boolean stands(Entity entity, double hair, double x, double z, double lowest) {
        AABB box = entity.getBoundingBox().deflate(hair, 0, hair);
        double top = Math.max(box.minY, lowest + FINE);
        return !entity.level()
                .noCollision(
                        entity,
                        new AABB(
                                box.minX + x,
                                lowest,
                                box.minZ + z,
                                box.maxX + x,
                                top,
                                box.maxZ + z));
    }

    /**
     * On a broken floor with a step down and a pit, from many places and in all directions: nobody
     * is held who wasn't, and nobody falls who was held.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void onRealGroundEveryStepEndsWhereItDidBefore(GameTestHelper helper) {
        floor(helper);
        // A pit, a hole of one block, a half step down, a wall, and the edges of the floor itself.
        helper.setBlock(new BlockPos(2, 1, 2), Blocks.AIR);
        helper.setBlock(new BlockPos(2, 1, 3), Blocks.AIR);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.AIR);
        helper.setBlock(new BlockPos(5, 1, 5), Blocks.AIR);
        helper.setBlock(new BlockPos(5, 1, 2), Blocks.STONE_SLAB);
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.STONE_SLAB);
        helper.setBlock(new BlockPos(1, 2, 6), Blocks.STONE);
        Line line = new Line(helper, START, 0, false, (l, tick) -> {});
        ServerPlayer player = line.player;
        double[] lengths = {0.05, 0.31, 1, 2.45, 7, Steps.REACH};
        int cut = 0;
        int whole = 0;
        int compared = 0;
        String wrong = null;
        for (double atX = 0.3; atX < 8 && wrong == null; atX += 0.85) {
            for (double atZ = 0.3; atZ < 8 && wrong == null; atZ += 0.85) {
                // On the floor, and on the half step where there is one.
                Vec3 spot = helper.absoluteVec(new Vec3(atX, 2, atZ));
                player.setPos(spot.x, spot.y, spot.z);
                double lowest = spot.y - player.maxUpStep();
                for (int turn = 0; turn < 12 && wrong == null; turn++) {
                    double angle = Math.toRadians(30 * turn + 7);
                    for (double length : lengths) {
                        // The longest along x and z alike, where the limit is.
                        Vec3 move =
                                length == Steps.REACH
                                        ? new Vec3(
                                                Math.signum(Math.cos(angle)) * length,
                                                -0.0784,
                                                Math.signum(Math.sin(angle)) * length)
                                        : new Vec3(
                                                Math.cos(angle) * length,
                                                -0.0784,
                                                Math.sin(angle) * length);
                        Vec3 old = before(player, move, lowest);
                        Vec3 now = Steps.stayUp(player, move, lowest);
                        compared++;
                        if (!old.equals(now)) {
                            wrong =
                                    "From "
                                            + atX
                                            + ", "
                                            + atZ
                                            + " by "
                                            + move
                                            + ": "
                                            + old
                                            + " became "
                                            + now;
                            break;
                        }
                        if (now.equals(move)) {
                            whole++;
                        } else {
                            cut++;
                        }
                    }
                }
            }
        }
        line.close();
        helper.assertTrue(wrong == null, "" + wrong);
        helper.assertTrue(
                cut > 500 && whole > 500, compared + " steps, " + cut + " cut, " + whole + " not");
        helper.succeed();
    }

    /** Neither the ground nor those around are looked at for a place that no step reaches. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlaceOutOfReachIsNotLookedAt(GameTestHelper helper) {
        floor(helper);
        for (int x = 0; x < 8; x++) {
            for (int z = 4; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.AIR);
            }
        }
        Line line = new Line(helper, START, 0, false, (l, tick) -> {});
        ServerPlayer player = line.player;
        List<AABB> asked = new ArrayList<>();
        Crowd counting =
                (area, landing) -> {
                    asked.add(area);
                    return List.of();
                };
        Stride stride = new Stride(player, counting, Stride.STANDING);
        Vec3 here = player.position();
        Vec3[] far = {
            here.add(1.0E7, 0, 0),
            here.add(0, 0, -1.0E7),
            here.add(Steps.REACH + 0.01, 0, 0),
            // What a rider's game sends.
            new Vec3(0, -999, 0),
            new Vec3(1.0E300, 0, 0),
            new Vec3(Double.NaN, 0, 0),
            new Vec3(0, 0, Double.NEGATIVE_INFINITY)
        };
        boolean stayed = true;
        for (Vec3 place : far) {
            stayed &= stride.toward(place).equals(here);
        }
        int forFar = asked.size();
        // Within reach it goes, and looks no farther than there: 5.5 blocks on is nothing to stand
        // on, and the floor ends 3 blocks from here.
        Vec3 near = stride.toward(helper.absoluteVec(START.add(0, 0, 5.5)));
        double went = near.subtract(here).horizontalDistance();
        line.close();
        helper.assertTrue(stayed, "It set out for a place out of reach");
        helper.assertTrue(forFar == 0, "Those around were looked for " + forFar + " times");
        helper.assertTrue(
                asked.size() == 1 && asked.get(0).getXsize() < 8 && asked.get(0).getZsize() < 8,
                "Within reach: " + asked);
        helper.assertTrue(went > 3.2 && went < 3.35, "To the edge it went " + went);
        helper.succeed();
    }

    /** After a step, their game says that the body is ten million blocks away. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aPlaceFarAwayMovesNobody(GameTestHelper helper) {
        floor(helper);
        Line line = new Line(helper, START, 0, false, Line.phrase(tick -> Vec3.ZERO));
        line.mute = true;
        ServerPlayer player = line.player;
        List<Double> places = new ArrayList<>();
        int[] answered = {0};
        boolean[] elsewhere = {false};
        for (int i = 0; i < 50; i++) {
            helper.runAfterDelay(
                    i,
                    () -> {
                        places.add(player.getZ());
                        Vec3 far = player.position().add(1.0E7, 0, -1.0E7);
                        var word = new ServerboundMovePlayerPacket.Pos(far.x, far.y, far.z, true);
                        ServerboundMovePlayerPacket made = Walk.hears(player, word);
                        if (made.hasPosition() && made != word) {
                            // The answer of a step: as far as the body gets toward there.
                            answered[0]++;
                            Vec3 at = new Vec3(made.getX(0), made.getY(0), made.getZ(0));
                            elsewhere[0] |= !at.equals(player.position());
                        }
                    });
        }
        helper.runAfterDelay(
                50,
                () -> {
                    line.close();
                    double most = 0;
                    for (int i = 1; i < places.size(); i++) {
                        most = Math.max(most, Math.abs(places.get(i) - places.get(i - 1)));
                    }
                    // The step itself does 0.3 blocks in a tick.
                    helper.assertTrue(most < 0.32, "It jumped by " + most);
                    helper.assertTrue(answered[0] > 0, "No word came while the step still counted");
                    helper.assertTrue(!elsewhere[0], "The body was sent off toward the place");
                    helper.succeed();
                });
    }

    /**
     * Who mounts in the middle of a step says from then on how the mount moves, 999 blocks down
     * near the middle of the world. That is no place, and the game's own matter: the server makes
     * no more of it than of a rider who says nothing.
     */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aRidersWordIsNoPlace(GameTestHelper helper) {
        floor(helper);
        Line speaks = new Line(helper, new Vec3(1.5, 2, 1), 0, false, Line.phrase(t -> Vec3.ZERO));
        Line silent = new Line(helper, new Vec3(5.5, 2, 1), 0, false, Line.phrase(t -> Vec3.ZERO));
        Vec3[] from = {speaks.player.position(), silent.player.position()};
        int[] told = new int[2];
        int[] taken = {0};
        int[] left = {0};
        for (int i = 6; i < 40; i++) {
            helper.runAfterDelay(
                    i,
                    () -> {
                        Line[] lines = {speaks, silent};
                        for (int who = 0; who < 2; who++) {
                            Line line = lines[who];
                            ServerPlayer player = line.player;
                            // As soon as the step has carried them half a block.
                            if (!player.isPassenger()
                                    && player.position().distanceTo(from[who]) >= 0.5) {
                                line.mute = true;
                                Entity mount = EntityType.MINECART.create(helper.getLevel());
                                mount.setPos(player.position());
                                helper.getLevel().addFreshEntity(mount);
                                player.startRiding(mount, true);
                                told[who] = line.runs.size();
                            }
                        }
                        ServerPlayer rider = speaks.player;
                        if (!rider.isPassenger()) {
                            return;
                        }
                        var word =
                                new ServerboundMovePlayerPacket.PosRot(
                                        0.01, -999, 0, rider.getYRot(), 0, false);
                        ServerboundMovePlayerPacket made = Walk.hears(rider, word);
                        if (made == word) {
                            left[0]++;
                        } else if (made.hasPosition()) {
                            taken[0]++;
                        }
                    });
        }
        helper.runAfterDelay(
                40,
                () -> {
                    boolean ride = speaks.player.isPassenger() && silent.player.isPassenger();
                    int more = speaks.runs.size() - told[0] - (silent.runs.size() - told[1]);
                    speaks.close();
                    silent.close();
                    helper.assertTrue(ride, "Not both ride");
                    helper.assertTrue(taken[0] == 0, "Taken for a place " + taken[0] + " times");
                    helper.assertTrue(left[0] > 0, "Never left to the game");
                    // Taken for a place, it is one that the body can't be at, and they are told.
                    helper.assertTrue(more == 0, "The rider was put right " + more + " times");
                    helper.succeed();
                });
    }
}
