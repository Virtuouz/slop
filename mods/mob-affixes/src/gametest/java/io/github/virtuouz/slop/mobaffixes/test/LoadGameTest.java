package io.github.virtuouz.slop.mobaffixes.test;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.TestAbilities;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRoller;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.List;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** How much tick time the keywords of 100 mobs cost. */
public final class LoadGameTest implements FabricGameTest {
    static {
        TestAbilities.register();
    }

    private static final Logger LOG = LoggerFactory.getLogger("slop_mob_affixes_test");
    // Far above every other test, so nothing these mobs do reaches one.
    private static final int HIGH = 150;
    private static final int PER_SIDE = 10;
    // Crowded, because only the plot's own chunks are sure to tick.
    private static final double SPACING = 0.75;
    private static final int SIZE = 8;
    private static final int WARMUP_TICKS = 20;
    private static final int MEASURED_TICKS = 200;

    // Endermen and others that could leave the platform are left out.
    private static final List<EntityType<? extends Mob>> TYPES =
            List.of(
                    EntityType.ZOMBIE,
                    EntityType.HUSK,
                    EntityType.SKELETON,
                    EntityType.STRAY,
                    EntityType.CREEPER,
                    EntityType.SPIDER,
                    EntityType.WITCH,
                    EntityType.VINDICATOR,
                    EntityType.PILLAGER,
                    EntityType.BLAZE);

    private static final ResourceLocation BEFORE = SlopMobAffixes.id("load_test_before");
    private static final ResourceLocation AFTER = SlopMobAffixes.id("load_test_after");
    private static ServerLevel measured;
    private static long startedAt;
    private static long total;
    private static int ticks;

    static {
        // The mod ticks its keywords in the default phase, so these two go around that work.
        var event = ServerTickEvents.END_WORLD_TICK;
        event.addPhaseOrdering(BEFORE, net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE);
        event.addPhaseOrdering(net.fabricmc.fabric.api.event.Event.DEFAULT_PHASE, AFTER);
        event.register(
                BEFORE,
                level -> {
                    if (level == measured) {
                        startedAt = ServerCpu.now();
                    }
                });
        event.register(
                AFTER,
                level -> {
                    if (level == measured && startedAt != 0) {
                        total += ServerCpu.now() - startedAt;
                        ticks++;
                        startedAt = 0;
                    }
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "load_keywords")
    public void aHundredKeywordedMobsStayCheap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, true);
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), level.getRandom());
        List<Mob> mobs = new java.util.ArrayList<>();
        for (int i = 0; i < PER_SIDE * PER_SIDE; i++) {
            Mob mob = TYPES.get(i % TYPES.size()).create(level);
            Vec3 spot =
                    helper.absoluteVec(
                            new Vec3(
                                    0.5 + i % PER_SIDE * SPACING,
                                    HIGH + 1,
                                    0.5 + i / PER_SIDE * SPACING));
            mob.moveTo(spot.x, spot.y, spot.z, 0, 0);
            // Another test's player would otherwise be far enough away to despawn it.
            mob.setPersistenceRequired();
            // A diamond mob rolls four keywords.
            AffixedMobs.assign(
                    mob,
                    Tier.DIAMOND,
                    roller.rollKeywords(Tier.DIAMOND, AffixedMobs.typeOf(mob), false),
                    false);
            level.addFreshEntity(mob);
            mobs.add(mob);
        }
        measure(helper, "Keyword load", mobs, () -> {});
    }

    // Creepers would blow up their targets, and endermen would leave the platform.
    private static final List<EntityType<? extends Mob>> ABILITY_TYPES =
            List.of(
                    EntityType.ZOMBIE,
                    EntityType.SKELETON,
                    EntityType.SPIDER,
                    EntityType.WITCH,
                    EntityType.EVOKER,
                    EntityType.ENDERMITE);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "load_abilities")
    public void aHundredMobsWithAbilitiesStayCheap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        platform(helper, true);
        AffixRoller roller = new AffixRoller(SlopMobAffixes.CONFIG.get(), level.getRandom());
        // Targets to use them on, too healthy to die of it.
        List<Mob> cows = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            Mob cow = EntityType.COW.create(level);
            Vec3 spot = helper.absoluteVec(new Vec3(1.5 + i % 2 * 4, HIGH + 1, 1.5 + i / 2 * 4));
            cow.moveTo(spot.x, spot.y, spot.z, 0, 0);
            cow.setNoAi(true);
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
            cow.setHealth(1024);
            level.addFreshEntity(cow);
            cows.add(cow);
        }
        List<Mob> mobs = new java.util.ArrayList<>();
        for (int i = 0; i < PER_SIDE * PER_SIDE; i++) {
            Mob mob = ABILITY_TYPES.get(i % ABILITY_TYPES.size()).create(level);
            Vec3 spot =
                    helper.absoluteVec(
                            new Vec3(
                                    0.5 + i % PER_SIDE * SPACING,
                                    HIGH + 1,
                                    0.5 + i / PER_SIDE * SPACING));
            mob.moveTo(spot.x, spot.y, spot.z, 0, 0);
            mob.setPersistenceRequired();
            Tier tier = i % 2 == 0 ? Tier.IRON : Tier.DIAMOND;
            List<Keyword> keywords =
                    new java.util.ArrayList<>(
                            roller.rollKeywords(tier, AffixedMobs.typeOf(mob), false));
            // Mobs that have no abilities of their own yet borrow the test ones.
            if (keywords.stream().noneMatch(k -> k.kind() == Keyword.Kind.ABILITY)) {
                keywords.add(Keywords.get("test_jab").orElseThrow());
                keywords.add(Keywords.get("test_burst").orElseThrow());
            }
            AffixedMobs.assign(mob, tier, keywords, false);
            level.addFreshEntity(mob);
            mob.setTarget(cows.get(i % cows.size()));
            mobs.add(mob);
        }
        measure(
                helper,
                "Ability load",
                mobs,
                () ->
                        helper.assertTrue(
                                mobs.stream().anyMatch(mob -> !TestAbilities.seen(mob).isEmpty()),
                                "no ability was used"));
    }

    private static void measure(
            GameTestHelper helper, String what, List<Mob> mobs, Runnable check) {
        ServerLevel level = helper.getLevel();
        long[] before = new long[1];
        ServerCpu.inTicks();
        helper.runAtTickTime(
                WARMUP_TICKS,
                () -> {
                    before[0] = ServerCpu.inTicks();
                    total = 0;
                    ticks = 0;
                    startedAt = 0;
                    measured = level;
                });
        helper.runAtTickTime(
                WARMUP_TICKS + MEASURED_TICKS,
                () -> {
                    measured = null;
                    long ticking =
                            mobs.stream()
                                    .filter(mob -> mob.isAlive() && !mob.isRemoved())
                                    .filter(mob ->
                                            level.isPositionEntityTicking(mob.blockPosition()))
                                    .count();
                    double millis = total / 1e6 / Math.max(ticks, 1);
                    // Everything else in the same ticks, most of it the game running these mobs.
                    double rest = (ServerCpu.inTicks() - before[0]) / 1e6 / MEASURED_TICKS - millis;
                    LOG.info(
                            "{}: {} of {} mobs ticking, {} ms of processor time per tick of mod"
                                    + " end-of-tick work over {} ticks, {} ms of everything else",
                            what,
                            ticking,
                            mobs.size(),
                            String.format("%.3f", millis),
                            ticks,
                            String.format("%.3f", rest));
                    check.run();
                    clear(helper);
                    helper.assertTrue(ticks > 0, "nothing was measured");
                    helper.assertTrue(
                            millis < rest,
                            what + " took " + millis + " ms, everything else " + rest + " ms");
                    helper.succeed();
                });
    }

    /** A floor with walls and a roof, which keeps mobs in and daylight off them. */
    private static void platform(GameTestHelper helper, boolean build) {
        for (int x = -1; x <= SIZE; x++) {
            for (int z = -1; z <= SIZE; z++) {
                boolean wall = x == -1 || z == -1 || x == SIZE || z == SIZE;
                for (int y = HIGH; y <= HIGH + 5; y++) {
                    boolean solid = wall || y == HIGH || y == HIGH + 5;
                    if (solid || !build) {
                        helper.setBlock(new BlockPos(x, y, z), build ? Blocks.STONE : Blocks.AIR);
                    }
                }
            }
        }
    }

    /** Removes the mobs, whatever they called, dropped or placed, and the platform. */
    private static void clear(GameTestHelper helper) {
        Vec3 low = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(-1, HIGH, -1)));
        Vec3 high = Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(SIZE, HIGH + 5, SIZE)));
        AABB area = new AABB(low, high).inflate(16);
        for (Entity entity :
                helper.getLevel()
                        .getEntitiesOfClass(
                                Entity.class, area, entity -> !(entity instanceof Player))) {
            entity.discard();
        }
        platform(helper, false);
    }
}
