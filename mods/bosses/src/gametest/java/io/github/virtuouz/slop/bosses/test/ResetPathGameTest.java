package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.reset.ResetReport;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Path;

/** What mobs on their way hear of a reset. Each in a batch of its own: one reset at a time. */
public final class ResetPathGameTest implements FabricGameTest {
    /** Stands where it is put, and counts how often it is asked about a changed block. */
    private static final class Walker extends Zombie {
        int asked;

        Walker(Level level) {
            super(EntityType.ZOMBIE, level);
            setPersistenceRequired();
            setSilent(true);
        }

        @Override
        protected void registerGoals() {}

        @Override
        protected PathNavigation createNavigation(Level level) {
            return new GroundPathNavigation(this, level) {
                @Override
                public boolean shouldRecomputePath(BlockPos pos) {
                    asked++;
                    return super.shouldRecomputePath(pos);
                }
            };
        }
    }

    private static Walker walker(Scene scene, int x, int y, int z) {
        Walker walker = new Walker(scene.level);
        walker.moveTo(scene.spot(x, z).add(0, y, 0));
        scene.level.addFreshEntity(walker);
        return walker;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_path_count", timeoutTicks = 400)
    public void mobsAreAskedOnceATickAndNotForEveryBlock(GameTestHelper helper) {
        Scene scene = new Scene(helper, 110);
        ServerLevel level = scene.level;
        int built = 0;
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        scene.floor.offset(-8, 5, -8), scene.floor.offset(8, 6, 8))) {
            Arena.set(level, pos, Blocks.STONE.defaultBlockState());
            built++;
        }
        List<Walker> walkers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            walkers.add(walker(scene, i * 2 - 6, 0, 0));
        }
        int blocks = built;
        ResetReport[] report = new ResetReport[1];
        scene.after(
                5,
                () -> {
                    walkers.forEach(walker -> walker.asked = 0);
                    Arena.reset(scene, Arena.area(scene), null, counted -> report[0] = counted);
                });
        Arena.whenDone(
                helper,
                level,
                () -> {
                    scene.check(level.getBlockState(scene.floor.above(5)).isAir(), "not reset");
                    scene.check(report[0].blockCount() == blocks, "" + report[0].blocks());
                    for (Walker walker : walkers) {
                        // Far fewer than blocks: once for each tick the reset took, at most.
                        scene.check(
                                walker.asked >= 1 && walker.asked <= 20,
                                "asked " + walker.asked + " times about " + blocks + " blocks");
                        walker.discard();
                    }
                    scene.end();
                });
    }

    /** Whether a path goes over one of the places at this height. */
    private static boolean crosses(Path path, BlockPos from, int length) {
        for (int i = 0; i < path.getNodeCount(); i++) {
            BlockPos at = path.getNodePos(i);
            if (at.getY() == from.getY()
                    && at.getZ() == from.getZ()
                    && at.getX() >= from.getX()
                    && at.getX() < from.getX() + length) {
                return true;
            }
        }
        return false;
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_path_ways", timeoutTicks = 400)
    public void aBlockedOrFreedWayIsLookedForAgain(GameTestHelper helper) {
        Scene scene = new Scene(helper, 111);
        ServerLevel level = scene.level;
        // A walkway that stays, with a bridge in it that goes.
        for (int x = -8; x <= 8; x++) {
            Arena.set(
                    level,
                    scene.floor.offset(x, 4, -8),
                    (Math.abs(x) <= 2 ? Blocks.STONE : Blocks.BEDROCK).defaultBlockState());
        }
        // A wall in the way, which goes.
        for (BlockPos pos :
                BlockPos.betweenClosed(scene.floor.offset(0, 1, 4), scene.floor.offset(0, 3, 12))) {
            Arena.set(level, pos, Blocks.STONE.defaultBlockState());
        }
        Walker above = walker(scene, -6, 4, -8);
        Walker below = walker(scene, -4, 0, 8);
        BlockPos gap = scene.floor.offset(-2, 5, -8);
        BlockPos across = scene.floor.offset(6, 5, -8);
        BlockPos behind = scene.floor.offset(4, 1, 8);
        Path[] before = new Path[2];
        scene.after(
                30,
                () -> {
                    before[0] = above.getNavigation().createPath(across, 0);
                    before[1] = below.getNavigation().createPath(behind, 0);
                    // Slowly: they are still on their way when the reset is over.
                    above.getNavigation().moveTo(before[0], 0.05);
                    below.getNavigation().moveTo(before[1], 0.05);
                    Arena.reset(scene, Arena.area(scene), null, counted -> {});
                });
        Arena.whenDone(
                helper,
                level,
                // A mob looks for a new way at most once a second: give it that long.
                () ->
                        helper.runAfterDelay(
                                25,
                                () -> {
                                    scene.check(
                                            crosses(before[0], gap, 5),
                                            "no way over the bridge: " + before[0]);
                                    scene.check(
                                            before[1].getNodeCount() > 10,
                                            "no way round: " + before[1]);
                                    Path blocked = above.getNavigation().getPath();
                                    Path freed = below.getNavigation().getPath();
                                    scene.check(
                                            blocked != null && !crosses(blocked, gap, 5),
                                            "still over the gap: " + blocked);
                                    scene.check(
                                            freed != null
                                                    && freed.getNodeCount() <= 10
                                                    && freed.canReach(),
                                            "still round: " + freed);
                                    above.discard();
                                    below.discard();
                                    scene.end();
                                }));
    }
}
