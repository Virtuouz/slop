package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.impl.move.End;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Rules;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * An ability woven into a combo over a slow line: the player's own game begins it and hands back by
 * itself, the real engine does the same a little later, and neither has to correct the other.
 */
public final class WeaveNetGameTest implements FabricGameTest {
    private static final Vec3 START = new Vec3(3.5, 2, 2.5);
    private static final ResourceLocation CUT =
            ResourceLocation.parse("slop_combat_test:ability_cut");
    private static final int LASTS = 90;

    /** What ran at each end, one entry an action: the node and when it began. */
    private static final class Seen {
        final List<String> nodes = new ArrayList<>();
        final List<Double> starts = new ArrayList<>();
        private int action;

        void see(Run run) {
            if (run != null && run.action() != action) {
                action = run.action();
                nodes.add(run.node());
                starts.add(run.start());
            }
        }
    }

    private record Trial(Line line, Seen here, Seen there) {}

    /**
     * A click, the ability during the first blow, and a click while the ability runs.
     *
     * @param delay ticks there and back
     * @param late whether the ability is pressed in the node's last tick and not early in it
     */
    private static Trial trial(GameTestHelper helper, int delay, boolean uneven, boolean late) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
            }
        }
        Seen here = new Seen();
        Seen there = new Seen();
        boolean[] pressed = new boolean[2];
        Line line =
                new Line(
                        helper,
                        START,
                        delay,
                        uneven,
                        (at, tick) -> {
                            Run run = at.own.run();
                            here.see(run);
                            there.see(Engine.of(at.player).orElse(null));
                            if (tick == 5) {
                                at.tap();
                            } else if (run != null && run.node().equals("one") && !pressed[0]) {
                                double when = late ? Math.ceil(run.end()) - 1 : run.start() + 3;
                                if (at.now() >= when) {
                                    pressed[0] = true;
                                    at.ability(1, true, CUT);
                                }
                            } else if (run != null
                                    && run.node().equals("cut")
                                    && !pressed[1]
                                    && at.now() >= Math.ceil(Rules.open(run)) + 1) {
                                pressed[1] = true;
                                at.tap();
                            }
                        });
        line.engine = PlayerMoves::input;
        line.player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
        line.player.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(5);
        // Nobody ticks the body at the other end, so the hoe doesn't slow its hand by itself.
        line.twin.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.WOODEN_HOE));
        line.twin.getAttribute(Attributes.ATTACK_SPEED).setBaseValue(2);
        return new Trial(line, here, there);
    }

    private static void steady(GameTestHelper helper, int delay, boolean late) {
        Trial trial = trial(helper, delay, false, late);
        helper.runAfterDelay(
                LASTS,
                () -> {
                    Line line = trial.line;
                    line.close();
                    String told =
                            "here "
                                    + trial.here.nodes
                                    + trial.here.starts
                                    + ", there "
                                    + trial.there.nodes
                                    + trial.there.starts
                                    + ", refused "
                                    + line.ended()
                                    + ", corrections "
                                    + line.corrections;
                    List<String> nodes = List.of("one", "cut", "two");
                    helper.assertTrue(trial.here.nodes.equals(nodes), told);
                    helper.assertTrue(trial.there.nodes.equals(nodes), told);
                    for (Seen seen : List.of(trial.here, trial.there)) {
                        // It begins exactly as the blow ends, and hands back exactly at its end.
                        helper.assertTrue(
                                Math.abs(seen.starts.get(1) - seen.starts.get(0) - 20) < 1.0E-6,
                                told);
                        helper.assertTrue(
                                Math.abs(seen.starts.get(2) - seen.starts.get(1) - 10) < 1.0E-6,
                                told);
                    }
                    helper.assertTrue(
                            line.ended().stream().noneMatch(end -> end.end() == End.REFUSED), told);
                    helper.assertTrue(line.corrections == 0 && line.teleports == 0, told);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenWithoutDelay(GameTestHelper helper) {
        steady(helper, 0, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenAt100MsPressedEarly(GameTestHelper helper) {
        steady(helper, 2, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenAt200MsPressedEarly(GameTestHelper helper) {
        steady(helper, 4, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void wovenAt200MsPressedLate(GameTestHelper helper) {
        steady(helper, 4, true);
    }

    /**
     * On a line that also stands still now and then, a press may come too late to count. Whatever
     * comes of it, both ends agree in the end.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void onAnUnevenLineBothEndsAgreeInTheEnd(GameTestHelper helper) {
        Trial trial = trial(helper, 4, true, true);
        helper.runAfterDelay(
                LASTS,
                () -> {
                    Line line = trial.line;
                    String told =
                            "here "
                                    + trial.here.nodes
                                    + ", there "
                                    + trial.there.nodes
                                    + ", refused "
                                    + line.ended();
                    boolean idle = line.own.run() == null && Engine.of(line.player).isEmpty();
                    line.close();
                    helper.assertTrue(idle, "Something still runs: " + told);
                    helper.assertTrue(trial.there.nodes.contains("cut"), told);
                    helper.assertTrue(
                            trial.here.nodes.getLast().equals(trial.there.nodes.getLast()), told);
                    helper.assertTrue(line.teleports == 0, told);
                    helper.succeed();
                });
    }
}
