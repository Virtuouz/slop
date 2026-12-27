package io.github.virtuouz.slop.combat.test;

import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** A made-up move from its file to the hit, done by a husk that looks south. */
public final class MoveGameTest implements FabricGameTest {
    private static final ResourceLocation CROSS = ResourceLocation.parse("slop_combat_test:cross");
    private static final Vec3 HUSK = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 2.9);

    /** Writes down what the engine tells it, and does 4 damage. */
    private static final class Doer implements MoveDriver.Doer {
        final Mob mob;
        final Entity victim;
        final List<String> strikes = new ArrayList<>();
        final List<Boolean> ends = new ArrayList<>();
        final long start;

        Doer(Mob mob, Entity victim) {
            this.mob = mob;
            this.victim = victim;
            start = now();
        }

        long now() {
            return mob.getServer().getTickCount();
        }

        @Override
        public boolean mayHit(Entity target) {
            return target == victim;
        }

        @Override
        public boolean strike(MoveDriver.Strike strike) {
            strikes.add(strike.blow() + " " + (now() - start));
            strike.victim().invulnerableTime = 0;
            return strike.victim()
                    .hurt(mob.damageSources().mobAttack(mob), (float) (4 * strike.damage()));
        }

        @Override
        public void over(boolean finished) {
            ends.add(finished);
        }
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type, Vec3 at) {
        Mob mob = helper.spawnWithNoFreeWill(type, at);
        mob.setNoAi(true);
        mob.setYRot(0);
        mob.setXRot(0);
        return mob;
    }

    private static Doer start(GameTestHelper helper, Vec3 victim) {
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        husk.setLeftHanded(false);
        Doer doer = new Doer(husk, mob(helper, EntityType.COW, victim));
        helper.assertTrue(MoveDriver.start(husk, CROSS, 1, doer), "The move didn't start");
        return doer;
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void eachHandStrikesOnceAtItsTick(GameTestHelper helper) {
        Doer doer = start(helper, NEAR);
        Mob cow = (Mob) doer.victim;
        helper.assertTrue(MoveDriver.busy(doer.mob), "It should be busy");
        helper.assertFalse(
                MoveDriver.start(doer.mob, CROSS, 1, doer), "Two moves at the same time");
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(
                            doer.strikes.equals(List.of("a 3", "b 9")), "Struck: " + doer.strikes);
                    float lost = cow.getMaxHealth() - cow.getHealth();
                    helper.assertTrue(lost == 6, "The cow lost " + lost);
                    helper.assertTrue(doer.ends.equals(List.of(true)), "Ends: " + doer.ends);
                    helper.assertFalse(MoveDriver.busy(doer.mob), "It should be done");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aBlockInBetweenStopsBothBlows(GameTestHelper helper) {
        for (int x = 1; x <= 5; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 2), Blocks.GLASS_PANE);
            }
        }
        Doer doer = start(helper, new Vec3(3.5, 2, 3.05));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(doer.strikes.isEmpty(), "Struck: " + doer.strikes);
                    helper.assertTrue(doer.ends.equals(List.of(true)), "Ends: " + doer.ends);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void nobodyIsStruckBeyondTheBlade(GameTestHelper helper) {
        Doer doer = start(helper, new Vec3(3.5, 2, 4.2));
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(doer.strikes.isEmpty(), "Struck: " + doer.strikes);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aStoppedMoveStrikesNoMore(GameTestHelper helper) {
        Doer doer = start(helper, NEAR);
        helper.runAfterDelay(6, () -> MoveDriver.stop(doer.mob));
        helper.runAfterDelay(
                15,
                () -> {
                    helper.assertTrue(
                            doer.strikes.equals(List.of("a 3")), "Struck: " + doer.strikes);
                    helper.assertTrue(doer.ends.equals(List.of(false)), "Ends: " + doer.ends);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void wrongFilesAreReportedByNameAndNeverStart(GameTestHelper helper) {
        List<String> problems = MoveData.problems(helper.getLevel().registryAccess());
        String folder = "data/slop_combat_test/slop_combat/graph/";
        helper.assertTrue(problems.size() == 2, "Problems: " + problems);
        for (String expected :
                List.of(
                        folder + "broken.json is skipped: ways: there is no node cut",
                        folder
                                + "pathless.json is skipped: nodes: cut: clip: there is no path"
                                + " slop_combat_test:nowhere")) {
            helper.assertTrue(problems.contains(expected), "Problems: " + problems);
        }
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        for (String id : List.of("broken", "pathless", "missing")) {
            helper.assertFalse(
                    MoveDriver.start(
                            husk,
                            ResourceLocation.fromNamespaceAndPath("slop_combat_test", id),
                            1,
                            new Doer(husk, husk)),
                    id + " started");
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void playersAreSentMovesAndPaths(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        Map<ResourceKey<?>, Set<ResourceLocation>> sent = new HashMap<>();
        RegistrySynchronization.packRegistries(
                registries.createSerializationContext(NbtOps.INSTANCE),
                registries,
                Set.of(),
                (key, entries) ->
                        sent.put(
                                key,
                                entries.stream()
                                        .filter(entry -> entry.data().isPresent())
                                        .map(RegistrySynchronization.PackedRegistryEntry::id)
                                        .collect(java.util.stream.Collectors.toSet())));
        helper.assertTrue(
                sent.getOrDefault(MoveData.GRAPHS, Set.of()).contains(CROSS), "No moves sent");
        helper.assertTrue(
                sent.getOrDefault(MoveData.PATHS, Set.of()).contains(CROSS), "No paths sent");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aHitsShareLastsOnlyForTheHit(GameTestHelper helper) {
        Mob husk = mob(helper, EntityType.HUSK, HUSK);
        Mob other = mob(helper, EntityType.COW, NEAR);
        List<Double> shares = new ArrayList<>();
        HitShare.during(
                husk,
                0.5,
                () -> {
                    shares.add(HitShare.of(husk));
                    shares.add(HitShare.of(other));
                    HitShare.during(other, 0.25, () -> shares.add(HitShare.of(other)));
                    shares.add(HitShare.of(husk));
                });
        shares.add(HitShare.of(husk));
        helper.assertTrue(shares.equals(List.of(0.5, 1.0, 0.25, 0.5, 1.0)), "Shares: " + shares);
        helper.succeed();
    }
}
