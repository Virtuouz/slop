package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage;
import io.github.virtuouz.slop.combat.impl.move.net.InputMessage.Kind;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public final class ChargeGameTest implements FabricGameTest {
    private static final class Take implements Line.Script {
        final int level;
        final int delay;
        final int up;
        final Line line;
        Run start;
        Run local;
        Run server;
        Run confirmed;
        boolean paid;

        Take(GameTestHelper test, int delay, int level) {
            this.level = level;
            this.delay = delay;
            up = 9 + (level == 3 ? 10 : 3 + 8 * level);
            line = new Line(test, new Vec3(1.5 + level * 2, 2, 1.5 + delay), delay, false, this);
            line.mute = true;
            line.engine = PlayerMoves::input;
            line.player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CLAY_BALL));
            line.twin.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CLAY_BALL));
            Sync.pin(line.player, "exits", "", Double.NaN, List.of());
            line.snapshots();
        }

        @Override
        public void play(Line wire, int tick) {
            if (tick == 3) {
                wire.own.down();
                wire.send(new InputMessage(1, Kind.PRESS, 0));
            }
            if (tick == 9) {
                var message = new InputMessage(2, Kind.HOLD, 0, 25);
                wire.send(message);
                wire.own.phase(message.fraction());
                wire.own.press(
                        Graph.Input.HEAVY,
                        Steering.NONE,
                        2,
                        0,
                        () -> Wish.of(wire.twin, Graph.Input.HEAVY, Steering.NONE, false, false));
                start = wire.own.run();
            }
            if (tick == up) {
                var message = new InputMessage(3, Kind.RELEASE, 0, level == 3 ? -1 : 89);
                wire.send(message);
                if (level == 3) wire.own.cancelCharge(3);
                else wire.own.release(3, message.fraction());
            }
            if (tick == up + 1) local = wire.own.run();
            if (tick == 11 + delay / 2) paid = Staminas.get(wire.player) == 80;
            if (tick == up + delay / 2 + 2) {
                server = Engine.of(wire.player).orElse(null);
                paid &= Staminas.get(wire.player) >= 80;
            }
            if (tick == up + delay + 2) confirmed = wire.own.run();
        }

        void check(GameTestHelper test) {
            String where = "delay " + delay + " level " + level + " ";
            test.assertTrue(start != null && start.charge() != null, where + "no local hold");
            test.assertTrue(paid, where + "heavy payment");
            if (level == 3) {
                test.assertTrue(
                        local == null && server == null && confirmed == null,
                        where
                                + "cancel local="
                                + (local != null)
                                + " server="
                                + (server != null)
                                + " confirmed="
                                + (confirmed != null));
                return;
            }
            String node = List.of("low", "middle", "high").get(level);
            for (Run run : new Run[] {local, server, confirmed}) {
                test.assertTrue(
                        run != null && run.node().equals(node) && run.action() == start.action(),
                        where + "expected " + node + " got " + (run == null ? "idle" : run.node()));
                test.assertTrue(run.timing().length() == 16 - 4 * level, where + "clock");
                test.assertTrue(
                        Math.abs(run.before() - (up - 9 + 64.0 / 127)) < .001,
                        where + "age " + run.before());
            }
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void chargeOnDelayedLines(GameTestHelper test) {
        var takes = new java.util.ArrayList<Take>();
        for (int delay : List.of(0, 2, 4))
            for (int level = 0; level < 4; level++) takes.add(new Take(test, delay, level));
        test.runAfterDelay(
                40,
                () -> {
                    for (Take take : takes) take.line.close();
                    for (Take take : takes) take.check(test);
                    test.succeed();
                });
    }
}
