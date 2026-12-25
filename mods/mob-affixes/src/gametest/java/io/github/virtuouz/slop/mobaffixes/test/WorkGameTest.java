package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.core.impl.perf.Recorder;
import io.github.virtuouz.slop.core.impl.perf.Snapshot;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/**
 * How much the mod looks around, which unlike its time is the same on every machine. The bounds are
 * a few times what it did when they were set; a change that makes every mob search or find its way
 * in every tick breaks them.
 */
public final class WorkGameTest implements FabricGameTest {
    private static final int HIGH = 180;
    private static final int MOBS = 20;
    private static final int TICKS = 100;

    @GameTest(template = EMPTY_STRUCTURE, batch = "perf_work", timeoutTicks = 200)
    public void mobsWithKeywordsSearchRarely(GameTestHelper helper) {
        var level = helper.getLevel();
        for (int x = -1; x <= 8; x++) {
            for (int z = -1; z <= 8; z++) {
                helper.setBlock(new BlockPos(x, HIGH, z), Blocks.STONE);
                helper.setBlock(new BlockPos(x, HIGH + 5, z), Blocks.STONE);
                if (x == -1 || z == -1 || x == 8 || z == 8) {
                    for (int y = HIGH + 1; y < HIGH + 5; y++) {
                        helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                    }
                }
            }
        }
        List<Mob> all = new ArrayList<>();
        Cow prey = EntityType.COW.create(level);
        place(helper, prey, 0);
        prey.setNoAi(true);
        prey.setInvulnerable(true);
        level.addFreshEntity(prey);
        all.add(prey);
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), level.getRandom());
        for (int i = 0; i < MOBS; i++) {
            Mob mob = (i % 2 == 0 ? EntityType.ZOMBIE : EntityType.SKELETON).create(level);
            place(helper, mob, i + 1);
            mob.setPersistenceRequired();
            AffixedMobs.assign(
                    mob,
                    Tier.DIAMOND,
                    roller.rollKeywords(Tier.DIAMOND, AffixedMobs.typeOf(mob), false),
                    false);
            level.addFreshEntity(mob);
            mob.setTarget(prey);
            all.add(mob);
        }
        helper.runAtTickTime(10, () -> Recorder.start(level.getServer()));
        helper.runAtTickTime(
                10 + TICKS,
                () -> {
                    Snapshot shot = Recorder.snapshot();
                    Recorder.stop();
                    long searches = 0;
                    long paths = 0;
                    for (Snapshot.Part part : shot.parts()) {
                        if (part.mod().equals(SlopMobAffixes.MOD_ID)) {
                            searches += part.work(Perf.Work.ENTITY_SEARCHES);
                            paths += part.work(Perf.Work.PATHS);
                        }
                    }
                    double each = (double) searches / MOBS / shot.ticks();
                    double found = (double) paths / MOBS / shot.ticks();
                    SlopMobAffixes.LOGGER.info(
                            "Work per mob and tick: {} entity searches, {} paths", each, found);
                    all.forEach(Mob::discard);
                    level.getEntitiesOfClass(
                                    Mob.class, prey.getBoundingBox().inflate(16), mob -> true)
                            .forEach(Mob::discard);
                    helper.assertTrue(
                            shot.part(SlopMobAffixes.MOD_ID, "keywords").calls() > TICKS,
                            "nothing was measured");
                    helper.assertTrue(each < 0.5, each + " entity searches per mob and tick");
                    helper.assertTrue(found < 0.2, found + " paths per mob and tick");
                    helper.succeed();
                });
    }

    private static void place(GameTestHelper helper, Mob mob, int index) {
        Vec3 spot =
                helper.absoluteVec(
                        new Vec3(0.5 + index % 7 * 1.1, HIGH + 1, 0.5 + index / 7 * 1.5));
        mob.moveTo(spot.x, spot.y, spot.z, 0, 0);
    }
}
