package io.github.virtuouz.slop.bosses.test;

import io.github.virtuouz.slop.bosses.reset.ArenaReset;
import io.github.virtuouz.slop.bosses.reset.ResetReport;
import io.github.virtuouz.slop.bosses.reset.Sweep;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Chunks that unload in the middle of a reset, as when everyone leaves or the server restarts. */
public final class ResetUnloadGameTest implements FabricGameTest {
    /** Blocks in a line through the area, and a reset slow enough to stop halfway. */
    private static final class Line {
        final Scene scene;
        final ServerLevel level;
        final List<BlockPos> blocks = new ArrayList<>();
        final List<ResetReport> done = new ArrayList<>();

        Line(GameTestHelper helper, int number) {
            scene = new Scene(helper, number);
            level = scene.level;
            for (int x = -18; x <= 18; x++) {
                blocks.add(scene.floor.offset(x, 1, 0));
                Arena.set(level, scene.floor.offset(x, 1, 0), Blocks.STONE.defaultBlockState());
            }
            ArenaReset.onFinished((where, report) -> {
                if (where == level) {
                    done.add(report);
                }
            });
            Vec3 west = Vec3.atCenterOf(scene.floor).add(-20, 0, 0);
            scene.after(
                    5,
                    () ->
                            ArenaReset.preview(
                                    level,
                                    Arena.area(scene),
                                    null,
                                    preview ->
                                            preview.start(
                                                    new Sweep(
                                                            List.of(west, west.add(40, 0, 0)),
                                                            8))));
        }

        long left() {
            return blocks.stream().filter(pos -> !level.getBlockState(pos).isAir()).count();
        }

        void force(boolean on) {
            ChunkPos.rangeClosed(
                            new ChunkPos(scene.floor.offset(-24, 0, -24)),
                            new ChunkPos(scene.floor.offset(24, 0, 24)))
                    .forEach(chunk -> level.setChunkForced(chunk.x, chunk.z, on));
        }

        boolean gone() {
            return level.getChunkSource()
                            .getChunkNow(scene.floor.getX() >> 4, scene.floor.getZ() >> 4)
                    == null;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_unload", timeoutTicks = 3000)
    public void itWaitsForUnloadedChunksAndGoesOn(GameTestHelper helper) {
        Line line = new Line(helper, 106);
        int[] ticks = new int[3];
        helper.onEachTick(() -> {
            if (ticks[0] == 0) {
                // About halfway.
                if (ArenaReset.progress(line.level).map(p -> p.blockCount() > 10).orElse(false)) {
                    ticks[0] = 1;
                    line.force(false);
                }
            } else if (ticks[1] == 0) {
                if (line.gone()) {
                    ticks[1] = 1;
                }
            } else if (++ticks[2] == 200) {
                helper.assertTrue(ArenaReset.isRunning(line.level), "It waits");
                helper.assertTrue(line.gone(), "It loads nothing");
                Arena.restart(line.level);
                line.force(true);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!line.done.isEmpty(), "Not done");
            helper.assertTrue(ticks[2] >= 200, "Done before the chunks were away");
            helper.assertTrue(line.left() == 0, "Left " + line.left());
            helper.assertTrue(line.done.get(0).blockCount() == 37, "" + line.done.get(0));
            helper.assertTrue(line.done.get(0).givenUp() == 0, "Gave up");
            line.force(false);
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "reset_give_up", timeoutTicks = 4000)
    public void withPlayersAboutItGivesUnloadedChunksUp(GameTestHelper helper) {
        Line line = new Line(helper, 107);
        // Someone in the dimension, far from the area.
        Scene away = new Scene(helper, 108);
        away.player(0, 0);
        boolean[] unforced = new boolean[1];
        long[] removed = new long[1];
        helper.onEachTick(() -> {
            ArenaReset.progress(line.level).ifPresent(p -> removed[0] = p.blockCount());
            if (!unforced[0] && removed[0] > 10) {
                unforced[0] = true;
                line.force(false);
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(!line.done.isEmpty(), "Not done");
            ResetReport report = line.done.get(0);
            helper.assertTrue(report.givenUp() > 0, "" + report);
            helper.assertTrue(report.ticks() >= 20 * 60, "Too soon: " + report.ticks());
            line.force(true);
            line.level.getChunk(line.scene.floor);
            helper.assertTrue(
                    line.left() == 37 - report.blockCount() && line.left() > 0,
                    "Left " + line.left() + ", removed " + report.blockCount());
            line.force(false);
            away.end();
        });
    }
}
