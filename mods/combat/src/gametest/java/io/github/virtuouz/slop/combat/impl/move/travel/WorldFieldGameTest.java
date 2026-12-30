package io.github.virtuouz.slop.combat.impl.move.travel;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.CombatTrace;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Fighter;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public final class WorldFieldGameTest implements FabricGameTest {
    private record Cut(Mob body, Entity target, List<Integer> hits, Runnable effect)
            implements Fighter {
        Cut(Mob body, Entity target, List<Integer> hits) {
            this(body, target, hits, () -> {});
        }

        public boolean able(Run run) {
            return true;
        }

        public boolean aims(Entity entity) {
            return entity == target;
        }

        public boolean strike(Run run, Graph.Blow blow, Contact contact, Entity victim) {
            hits.add(body.getId());
            effect.run();
            return true;
        }

        void begin(GameTestHelper test) {
            var ask =
                    new Ask(
                            ResourceLocation.parse("slop_combat_test:exits"),
                            1.6,
                            1,
                            1,
                            false,
                            Set.of(),
                            Steering.NONE);
            test.assertTrue(Engine.start(this, 1, ask).isPresent(), "trial refused");
        }
    }

    private static Mob body(GameTestHelper test, double z) {
        Mob mob = test.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(3.5, 2, z));
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setYRot(0);
        mob.setXRot(0);
        return mob;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void actorsResolveByIdEvenWhenStartedBackwards(GameTestHelper test) {
        var hits = new ArrayList<Integer>();
        var target = body(test, 3.35);
        var first = new Cut(body(test, 2.6), target, hits);
        var last = new Cut(body(test, 2.6), target, hits);
        target.setPos(test.absoluteVec(new Vec3(3.15, 2, 3.35)));
        last.begin(test);
        first.begin(test);
        test.runAfterDelay(
                7,
                () -> {
                    test.assertTrue(
                            hits.equals(List.of(first.body.getId(), last.body.getId())),
                            "actor order " + hits);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void earlierResultCanCancelTheOtherActor(GameTestHelper test) {
        var hits = new ArrayList<Integer>();
        var target = body(test, 3.35);
        target.setPos(test.absoluteVec(new Vec3(3.15, 2, 3.35)));
        var first = body(test, 2.6);
        var later = new Cut(body(test, 2.6), target, hits);
        later.begin(test);
        new Cut(first, target, hits, () -> Engine.stop(later.body)).begin(test);
        test.runAfterDelay(
                7,
                () -> {
                    test.assertTrue(
                            hits.equals(List.of(first.getId())), "canceled actor struck " + hits);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void savedCutBeatsLiveCutAtTheSameFraction(GameTestHelper test) {
        var hits = new ArrayList<Integer>();
        var target = body(test, 3.35);
        target.setPos(test.absoluteVec(new Vec3(3.15, 2, 3.35)));
        var live = new Cut(body(test, 2.6), target, hits);
        test.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        var line = new Line(test, new Vec3(3.15, 2, 3.35), 3, false, (wire, tick) -> {});
        line.mute = true;
        var old = new Cut(body(test, 2.6), line.player, hits);
        old.begin(test);
        test.runAfterDelay(3, () -> live.begin(test));
        test.runAfterDelay(
                10,
                () -> {
                    line.close();
                    test.assertTrue(
                            hits.equals(List.of(old.body.getId(), live.body.getId())),
                            "saved and live " + hits);
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void originalEyeObstructionSurvivesRemoval(GameTestHelper test) {
        var hits = new ArrayList<Integer>();
        test.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        var line = new Line(test, new Vec3(3.15, 2, 3.35), 3, false, (wire, tick) -> {});
        line.mute = true;
        // Above the horizontal shaft, around the attacker's eyes.
        var high = new BlockPos(3, 3, 2);
        test.setBlock(high, Blocks.STONE);
        var cut = new Cut(body(test, 2.6), line.player, hits);
        cut.begin(test);
        test.runAfterDelay(6, () -> test.setBlock(high, Blocks.AIR));
        test.runAfterDelay(
                10,
                () -> {
                    line.close();
                    test.assertTrue(hits.isEmpty(), "old eye obstruction lost");
                    test.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void grassSurvivesADelayedCut(GameTestHelper test) {
        delayed(test, false, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void removingTheWallDoesNotRestoreTheStroke(GameTestHelper test) {
        delayed(test, true, false);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void newWallBlocksSavedSteel(GameTestHelper test) {
        delayed(test, false, true);
    }

    private static void delayed(GameTestHelper test, boolean oldWall, boolean newWall) {
        var hits = new ArrayList<Integer>();
        var block = new BlockPos(3, 2, 3);
        test.setBlock(block.below(), Blocks.DIRT);
        var line = new Line(test, new Vec3(3.15, 2, 3.35), 3, false, (wire, tick) -> {});
        line.mute = true;
        test.setBlock(block, oldWall ? Blocks.STONE : Blocks.SHORT_GRASS);
        var cut = new Cut(body(test, 2.6), line.player, hits);
        CombatTrace trace = new CombatTrace(16384);
        cut.begin(test);
        test.runAfterDelay(
                6,
                () -> {
                    test.assertTrue(hits.isEmpty(), "early hit");
                    if (oldWall || newWall)
                        test.setBlock(block, newWall ? Blocks.STONE : Blocks.AIR);
                });
        test.runAfterDelay(
                10,
                () -> {
                    trace.close();
                    var observed =
                            trace.rows().stream()
                                    .filter(row ->
                                            row.id()
                                                    .visit()
                                                    .actor()
                                                    .uuid()
                                                    .equals(cut.body().getUUID()))
                                    .toList();
                    test.assertTrue(
                            observed.stream()
                                    .anyMatch(row ->
                                            row.id()
                                                            .kind()
                                                            .equals(
                                                                    oldWall || newWall
                                                                            ? "solid"
                                                                            : "contact")
                                                    && !row.id().blow().isEmpty()),
                            "Missing stroke " + observed);
                    line.close();
                    test.assertTrue(
                            hits.size() == (oldWall || newWall ? 0 : 1), "delayed hits " + hits);
                    if (!oldWall && !newWall)
                        test.assertTrue(
                                test.getBlockState(block).is(Blocks.SHORT_GRASS), "grass broke");
                    test.succeed();
                });
    }
}
