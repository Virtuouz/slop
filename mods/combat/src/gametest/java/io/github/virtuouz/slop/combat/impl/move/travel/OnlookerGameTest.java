package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.net.RunMessage;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry;
import io.netty.buffer.Unpooled;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * A creature whose moves follow each other without a gap, on the server and as a player sees it at
 * the other end of a line. It leaps three blocks with a cut, turns round while it steps on, and
 * cuts again the other way.
 */
public final class OnlookerGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, 1);
    private static final Vec3 TIP = new Vec3(0, 0, 1.4);
    private static final Entry ROUND = new Entry(-172, 0.625, 7);

    /** The width of a hand, in blocks. */
    private static final double HAND = 0.1;

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_combat_test", name);
    }

    /** Lunges, and goes on with the turn as often as told. */
    private static final class Dancer implements MoveDriver.Doer {
        final Mob mob;
        final List<Double> starts = new ArrayList<>();
        final List<Boolean> ends = new ArrayList<>();
        int left;

        Dancer(Mob mob, int turns) {
            this.mob = mob;
            left = turns;
        }

        boolean begin() {
            return MoveDriver.start(mob, id("lunge"), 1, this);
        }

        @Override
        public void begins(String node) {
            starts.add(Engine.of(mob).orElseThrow().start());
        }

        @Override
        public boolean mayHit(Entity target) {
            return false;
        }

        @Override
        public boolean strike(MoveDriver.Strike strike) {
            return false;
        }

        @Override
        public void over(boolean finished) {
            ends.add(finished);
            if (finished && left-- > 0) {
                MoveDriver.start(mob, id("turn"), 1, ROUND, this);
            }
        }
    }

    /** A husk's game at the other end: hears late, and draws it. */
    private static final class Viewer {
        private record Sent(long arrives, RunMessage message) {}

        final Mob mob;
        final Line line;
        final int delay;
        final Random uneven;
        final Deque<Sent> wire = new ArrayDeque<>();
        final Map<Integer, Seen> server = new HashMap<>();
        final List<String> wrong = new ArrayList<>();
        Onlooker seen;
        Vec3 shown;
        int read;
        int heard;
        double worst;
        int compared;
        double worstPast;
        int past;
        private Run last;
        private long arrived;
        private float drawn = Float.NaN;
        double quickestTurn;

        Viewer(Mob mob, Line line, int delay, boolean uneven) {
            this.mob = mob;
            this.line = line;
            this.delay = delay;
            this.uneven = uneven ? new Random(479 + delay) : null;
            shown = mob.position();
        }

        void tick() {
            long now = line.server();
            remember(now);
            for (; read < line.around.size(); read++) {
                RunMessage message = line.around.get(read);
                if (message.entity() == mob.getId()) {
                    heard++;
                    long late = uneven == null ? 0 : uneven.nextInt(3);
                    // At once means in the next tick of their game.
                    arrived = Math.max(arrived, now + 1 + delay + late);
                    wire.add(new Sent(arrived, copy(message)));
                }
            }
            // Its clock is another one.
            long clock = now + 700;
            while (!wire.isEmpty() && wire.peek().arrives <= now) {
                RunMessage message = wire.remove().message;
                seen =
                        Onlooker.told(
                                        seen,
                                        message,
                                        id -> MoveData.plan(mob.level().registryAccess(), id),
                                        shown,
                                        clock - 1)
                                .orElseThrow();
            }
            if (seen != null) {
                shown = seen.tick(clock, Travel.stand(mob)).feet();
                float yaw = (float) seen.drawnYaw();
                if (!Float.isNaN(drawn)) {
                    quickestTurn = Math.max(quickestTurn, Math.abs(Mth.wrapDegrees(yaw - drawn)));
                }
                drawn = yaw;
                compare(clock);
            }
        }

        private static RunMessage copy(RunMessage message) {
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            RunMessage.CODEC.encode(buffer, message);
            RunMessage copy = RunMessage.CODEC.decode(buffer);
            if (buffer.isReadable() || !copy.equals(message)) {
                throw new IllegalStateException("Sent " + message + ", read " + copy);
            }
            return copy;
        }

        // What the server swept, node by node.
        private void remember(long now) {
            Run run = Engine.of(mob).orElse(null);
            Stand stand = Engine.standing(mob).orElse(null);
            if (run == null) {
                return;
            }
            Seen one = server.get(run.action());
            if (one == null) {
                server.put(run.action(), new Seen(run, stand, now));
            } else {
                one.moved(stand, now);
            }
        }

        /** The blade here and there at the same moment of the blow. */
        private void compare(long clock) {
            Run run = seen.run();
            Seen there = server.get(run.action());
            if (last != null && last.action() < run.action() && clock >= run.start()) {
                // A trail looks back over the moment in which it began to face elsewhere.
                Seen before = server.get(last.action());
                for (double back = 0.05; back < 2; back += 0.15) {
                    double tick = last.tick(run.start() - back);
                    Vec3 here = seen.seen().at("main", TIP, run.start() - back);
                    Vec3 real = before.at("main", TIP, before.run().time(tick));
                    past++;
                    worstPast = Math.max(worstPast, here.distanceTo(real));
                }
                last = run;
            }
            last = last == null ? run : last;
            for (double part = 0; part < 1; part += 0.125) {
                double time = clock - 1 + part;
                double tick = run.tick(time);
                var blow = run.part().blows().getFirst();
                if (tick < blow.at().first() || tick > blow.at().end()) {
                    continue;
                }
                Vec3 here = seen.seen().at("main", TIP, time);
                Vec3 real = there.at("main", TIP, there.run().time(tick));
                if (here == null || real == null) {
                    continue;
                }
                compared++;
                // The body goes straight within a tick, and the ticks of both games lie elsewhere.
                worst = Math.max(worst, here.distanceTo(real));
            }
        }
    }

    private static Mob husk(GameTestHelper helper, Vec3 at) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Mob husk = helper.spawnWithNoFreeWill(EntityType.HUSK, at);
        husk.setNoAi(true);
        husk.setLeftHanded(false);
        husk.setYRot(0);
        husk.setOnGround(true);
        return husk;
    }

    private interface Check {
        void look(Dancer dancer, Viewer viewer);
    }

    private static void watch(
            GameTestHelper helper,
            int delay,
            boolean uneven,
            int turns,
            Runnable meanwhile,
            Check check) {
        Viewer[] viewer = new Viewer[1];
        new Line(
                helper,
                new Vec3(6.5, 2, 6.5),
                0,
                false,
                (line, tick) -> {
                    if (viewer[0] != null) {
                        viewer[0].tick();
                    } else if (line.sees(helper.absoluteVec(START))) {
                        Mob husk = husk(helper, START);
                        Dancer dancer = new Dancer(husk, turns);
                        viewer[0] = new Viewer(husk, line, delay, uneven);
                        play(helper, line, dancer, viewer[0], turns, meanwhile, check);
                    }
                });
    }

    private static void play(
            GameTestHelper helper,
            Line line,
            Dancer dancer,
            Viewer viewer,
            int turns,
            Runnable meanwhile,
            Check check) {
        helper.runAfterDelay(1, () -> helper.assertTrue(dancer.begin(), "It doesn't begin"));
        helper.runAfterDelay(7, meanwhile);
        helper.runAfterDelay(
                28 + 19 * turns,
                () -> {
                    line.close();
                    helper.assertTrue(line.shown.contains(dancer.mob.getId()), "Never shown");
                    check.look(dancer, viewer);
                    helper.succeed();
                });
    }

    private static void sees(GameTestHelper helper, int delay, boolean uneven) {
        watch(
                helper,
                delay,
                uneven,
                3,
                () -> {},
                (dancer, viewer) -> {
                    helper.assertTrue(
                            viewer.compared > 60, "Only " + viewer.compared + " moments seen");
                    helper.assertTrue(
                            viewer.worst < HAND,
                            "The blade is drawn " + viewer.worst + " beside the hit");
                    helper.assertTrue(
                            viewer.past > 30, "Only " + viewer.past + " moments of the past");
                    helper.assertTrue(
                            viewer.worstPast < HAND,
                            "A trail goes " + viewer.worstPast + " astray");
                    // One word for each move, as nothing held it.
                    helper.assertTrue(viewer.heard == 4, "Told " + viewer.heard + " times");
                    double apart = viewer.shown.distanceTo(viewer.mob.position());
                    helper.assertTrue(apart < 0.01, "It ends " + apart + " apart");
                    helper.assertTrue(
                            viewer.quickestTurn < 45, "It snaps round by " + viewer.quickestTurn);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void pictureAndHitAgreeAtOnce(GameTestHelper helper) {
        sees(helper, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void pictureAndHitAgreeAt100Milliseconds(GameTestHelper helper) {
        sees(helper, 1, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void pictureAndHitAgreeAt200Milliseconds(GameTestHelper helper) {
        sees(helper, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void pictureAndHitAgreeOverAnUnevenLine(GameTestHelper helper) {
        sees(helper, 2, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void theNextMoveBeginsWhereTheLastOneEnded(GameTestHelper helper) {
        watch(
                helper,
                0,
                false,
                2,
                () -> {},
                (dancer, viewer) -> {
                    double first = dancer.starts.getFirst();
                    helper.assertTrue(
                            dancer.starts.equals(List.of(first, first + 20.5, first + 38.75)),
                            "Began at " + dancer.starts);
                    helper.assertTrue(
                            dancer.ends.equals(List.of(true, true, true)), "Ends: " + dancer.ends);
                    // A word of an end in between would take the trail away.
                    long over =
                            viewer.line.over.stream()
                                    .filter(end -> end.entity() == dancer.mob.getId())
                                    .count();
                    helper.assertTrue(over == 1, "Told " + over + " times that it is over");
                    // Every step is whole, in the way the move faced.
                    Vec3 went = new Vec3(0, 0, 3);
                    for (int i = 1; i <= 2; i++) {
                        went = went.add(Travel.level(new Vec3(0.3, 0, 1.6 + 0.625), -172.0 * i));
                    }
                    Vec3 is = dancer.mob.position().subtract(helper.absoluteVec(START));
                    helper.assertTrue(
                            is.distanceTo(went) < 1.0E-3, "It went " + is + ", not " + went);
                    float off = Mth.wrapDegrees(dancer.mob.getYRot() - -344);
                    helper.assertTrue(Math.abs(off) < 0.01, "It faces " + dancer.mob.getYRot());
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aWallHoldsThePictureToo(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int y = 2; y < 5; y++) {
                helper.setBlock(new BlockPos(x, y, 3), Blocks.STONE);
            }
        }
        watch(
                helper,
                2,
                false,
                0,
                () -> {},
                (dancer, viewer) -> {
                    double apart = viewer.shown.distanceTo(dancer.mob.position());
                    helper.assertTrue(
                            dancer.mob.getZ() < helper.absoluteVec(new Vec3(0, 0, 3)).z,
                            "No wall there");
                    helper.assertTrue(apart < HAND, "It stands " + apart + " beside itself");
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aPushIsSeenToo(GameTestHelper helper) {
        Mob[] husk = new Mob[1];
        Runnable push =
                () -> {
                    husk[0] =
                            (Mob)
                                    helper.getEntities(EntityType.HUSK).stream()
                                            .findFirst()
                                            .orElseThrow();
                    husk[0].setPos(husk[0].position().add(0.6, 0, 0));
                };
        watch(
                helper,
                2,
                false,
                1,
                push,
                (dancer, viewer) -> {
                    double apart = viewer.shown.distanceTo(dancer.mob.position());
                    helper.assertTrue(apart < 0.02, "It ends " + apart + " apart");
                    helper.assertTrue(viewer.heard <= 4, "Told " + viewer.heard + " times");
                });
    }

    /** Nobody may be hurt by a blow that comes while the body still turns to them. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBlowBeforeItHasTurnedIsRefused(GameTestHelper helper) {
        Mob husk = husk(helper, START);
        Dancer dancer = new Dancer(husk, 0);
        boolean late = MoveDriver.start(husk, id("turn"), 1, new Entry(90, 0, 9.5), dancer);
        helper.assertFalse(late, "It begins although its blow comes first");
        helper.assertTrue(husk.getYRot() == 0, "It turned to " + husk.getYRot());
        helper.assertTrue(
                MoveDriver.start(husk, id("turn"), 1, new Entry(90, 0, 9), dancer),
                "It doesn't begin");
        MoveDriver.stop(husk);
        helper.assertTrue(dancer.ends.equals(List.of(false)), "Ends: " + dancer.ends);
        helper.succeed();
    }
}
