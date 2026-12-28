package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.AffixConfig;
import io.github.virtuouz.slop.mobaffixes.config.SizeRules;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Sizes;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.LockSupport;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** How a miniboss makes room to appear. */
public final class BreakthroughGameTest implements FabricGameTest {
    private static final int ARENAS = 200;
    // Arenas in a new place take a moment to tick.
    private static final int APPEARED = 160;
    private static final Tier[] GIANTS = {Tier.NETHERITE, Tier.NETHER_STAR};

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void opensAStoneCaveAndStandsFree(GameTestHelper helper) {
        List<Arena> arenas = new ArrayList<>();
        List<Mob> mobs = new ArrayList<>();
        List<EntityType<? extends Mob>> types = new ArrayList<>();
        Arena.Boss.ALL.forEach(boss -> types.add(boss.type()));
        for (int i = 0; i < types.size() * 2; i++) {
            Arena arena = stone(helper, ARENAS + i);
            // Room for an enderman at vanilla size, which would teleport out of a tighter one.
            arena.fill(0, 1, 0, 0, 3, 0, Blocks.AIR);
            arenas.add(arena);
            mobs.add(appear(arena, types.get(i / 2), GIANTS[i % 2], 0.5, 0.5));
        }
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    for (int i = 0; i < mobs.size(); i++) {
                        Mob mob = mobs.get(i);
                        Arena arena = arenas.get(i);
                        String who = mob.getType().toShortString() + " " + GIANTS[i % 2];
                        same(helper, GIANTS[i % 2], AffixedMobs.get(mob).tier(), who);
                        helper.assertTrue(free(mob), "not free: " + who);
                        for (int x = -6; x <= 6; x++) {
                            for (int z = -6; z <= 6; z++) {
                                helper.assertFalse(
                                        state(arena, x, 0, z).isAir(), "floor gone: " + who);
                            }
                        }
                        helper.assertTrue(state(arena, 9, 2, 0).is(Blocks.STONE), "far " + who);
                        helper.assertTrue(drops(arena).isEmpty(), "drops: " + who);
                        arena.close(mob);
                    }
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void keepsWhatItMayNotBreakAndMovesAside(GameTestHelper helper) {
        Arena arena = stone(helper, ARENAS + 20);
        arena.fill(0, 1, 0, 0, 2, 0, Blocks.AIR);
        arena.fill(1, 1, 0, 1, 1, 0, Blocks.CHEST);
        arena.fill(-1, 2, 0, -1, 2, 0, Blocks.OBSIDIAN);
        Mob mob = appear(arena, EntityType.CREEPER, Tier.NETHER_STAR, 0.5, 0.5);
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    same(helper, Tier.NETHER_STAR, AffixedMobs.get(mob).tier(), "tier");
                    helper.assertTrue(state(arena, 1, 1, 0).is(Blocks.CHEST), "chest");
                    helper.assertTrue(state(arena, -1, 2, 0).is(Blocks.OBSIDIAN), "obsidian");
                    helper.assertTrue(free(mob), "free");
                    arena.close(mob);
                    helper.succeed();
                });
    }

    /** With nowhere to move to either. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void isADiamondWhereNothingMayBeBroken(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 21, 16);
        arena.fill(-12, 1, -12, 12, 9, 12, Blocks.OBSIDIAN);
        arena.fill(0, 1, 0, 0, 2, 0, Blocks.AIR);
        Mob mob = appear(arena, EntityType.ZOMBIE, Tier.NETHERITE, 0.5, 0.5);
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    same(helper, Tier.DIAMOND, AffixedMobs.get(mob).tier(), "tier");
                    helper.assertTrue(state(arena, 1, 1, 0).is(Blocks.OBSIDIAN), "untouched");
                    arena.close(mob);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lesserMobsBreakNothing(GameTestHelper helper) {
        Arena arena = stone(helper, ARENAS + 22);
        arena.fill(0, 1, 0, 0, 2, 0, Blocks.AIR);
        int before = count(arena, Blocks.STONE);
        Mob mob = EntityType.CREEPER.create(helper.getLevel());
        mob.moveTo(arena.spot(0.5, 0.5));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        AffixedMobs.assign(mob, Tier.DIAMOND, List.of(), false);
        helper.getLevel().addFreshEntity(mob);
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    same(helper, before, count(arena, Blocks.STONE), "stone");
                    arena.close(mob);
                    helper.succeed();
                });
    }

    /** A tall column of vines on a block that is torn away, more than the cap lets it take. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "break_loose_cap")
    public void stopsFollowingLooseBlocksAtTheCap(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 30, 16);
        arena.fill(0, 3, 0, 0, 3, 0, Blocks.STONE);
        arena.fill(0, 4, 0, 0, 43, 0, Blocks.TWISTING_VINES_PLANT);
        arena.fill(0, 44, 0, 0, 44, 0, Blocks.TWISTING_VINES);
        Mob mob = EntityType.ZOMBIE.create(level);
        mob.moveTo(arena.spot(0.5, 0.5));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        AffixedMobs.assign(mob, Tier.NETHER_STAR, List.of(), false);
        level.addFreshEntity(mob);
        AffixConfig was = SlopMobAffixes.CONFIG.get();
        SizeRules sizes = was.sizes();
        SlopMobAffixes.CONFIG.save(
                with(was, new SizeRules(true, sizes.blastResistanceLimit(), 16, sizes.mobs())));
        try {
            AffixedMobs.breakOut(level, mob);
        } finally {
            SlopMobAffixes.CONFIG.save(was);
        }
        int left = 0;
        for (int y = 4; y <= 44; y++) {
            left += state(arena, 0, y, 0).isAir() ? 0 : 1;
        }
        same(helper, 41 - 16, left, "vines left at once");
        // The game takes them from there, one a tick.
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertTrue(state(arena, 0, 44, 0).isAir(), "the rest gave way");
                    arena.close(mob);
                    helper.succeed();
                });
    }

    /** Torches go without dropping, and sand over the opening falls. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void looseThingsFollowWithoutDrops(GameTestHelper helper) {
        Arena arena = Arena.at(helper.getLevel(), ARENAS + 23, 16);
        arena.fill(-1, 1, -1, 1, 1, -1, Blocks.STONE);
        arena.fill(-1, 2, -1, 1, 2, -1, Blocks.TORCH);
        arena.fill(1, 0, 1, 1, 0, 1, Blocks.DIRT);
        arena.fill(1, 1, 1, 1, 1, 1, Blocks.DANDELION);
        // Inside the body, which always gives way. Above it only most blocks do.
        arena.fill(0, 4, 0, 0, 5, 0, Blocks.STONE);
        arena.fill(0, 6, 0, 0, 6, 0, Blocks.SAND);
        Mob mob = appear(arena, EntityType.ZOMBIE, Tier.NETHER_STAR, 0.5, 0.5);
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    helper.assertTrue(state(arena, 0, 2, -1).isAir(), "torch");
                    helper.assertTrue(state(arena, 0, 5, 0).isAir(), "stone overhead");
                    helper.assertFalse(state(arena, 0, 6, 0).is(Blocks.SAND), "sand hangs");
                    helper.assertTrue(drops(arena).isEmpty(), "drops " + drops(arena));
                    arena.close(mob);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void breaksOutOfAMansionRoom(GameTestHelper helper) {
        List<Arena> arenas = new ArrayList<>();
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < GIANTS.length; i++) {
            Arena arena = Arena.at(helper.getLevel(), ARENAS + 24 + i, 16);
            arena.fill(-5, 1, -5, 5, 5, 5, Blocks.DARK_OAK_PLANKS);
            arena.fill(-4, 1, -4, 4, 4, 4, Blocks.AIR);
            arena.fill(-4, 1, -4, 4, 1, 4, Blocks.RED_CARPET);
            arena.fill(4, 1, -4, 4, 3, 4, Blocks.BOOKSHELF);
            arenas.add(arena);
            mobs.add(appear(arena, EntityType.EVOKER, GIANTS[i], 0.5, 0.5));
        }
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    for (int i = 0; i < mobs.size(); i++) {
                        same(helper, GIANTS[i], AffixedMobs.get(mobs.get(i)).tier(), "tier");
                        helper.assertTrue(free(mobs.get(i)), "free");
                        helper.assertTrue(drops(arenas.get(i)).isEmpty(), "drops");
                        arenas.get(i).close(mobs.get(i));
                    }
                    helper.succeed();
                });
    }

    /** As for a mob that a structure places before the chunks around it are loaded. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void keepsItsTierUntilItAppears(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 26, 16);
        Mob rolled = EntityType.EVOKER.create(level);
        AffixedMobs.pend(rolled, Tier.NETHER_STAR);
        AffixedMobs.rollIfNew(rolled, false);
        same(helper, Tier.NONE, AffixedMobs.get(rolled).tier(), "not yet");
        // Saved and loaded in between.
        CompoundTag saved = rolled.saveWithoutId(new CompoundTag());
        Mob mob = EntityType.EVOKER.create(level);
        mob.load(saved);
        mob.moveTo(arena.spot(0.5, 0.5));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        helper.runAtTickTime(
                APPEARED,
                () -> {
                    same(helper, Tier.NETHER_STAR, AffixedMobs.get(mob).tier(), "tier");
                    arena.close(mob);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "break_no_griefing")
    public void breaksNothingWithoutMobGriefing(GameTestHelper helper) {
        GameRules.BooleanValue rule =
                helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        rule.set(false, helper.getLevel().getServer());
        searchesInstead(helper, ARENAS + 27, () -> rule.set(true, helper.getLevel().getServer()));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 1200, batch = "break_turned_off")
    public void breaksNothingWhenTurnedOff(GameTestHelper helper) {
        AffixConfig was = SlopMobAffixes.CONFIG.get();
        SizeRules sizes = was.sizes();
        SizeRules off =
                new SizeRules(
                        false,
                        sizes.blastResistanceLimit(),
                        sizes.looseBlocksPerSpawn(),
                        sizes.mobs());
        SlopMobAffixes.CONFIG.save(with(was, off));
        searchesInstead(helper, ARENAS + 28, () -> SlopMobAffixes.CONFIG.save(was));
    }

    private static AffixConfig with(AffixConfig c, SizeRules sizes) {
        return new AffixConfig(
                c.version(),
                c.enabled(),
                c.specificKeywordChance(),
                c.excludedEntities(),
                c.excludedMods(),
                c.maxBlastDamage(),
                c.unlocks(),
                c.minibosses(),
                c.cosmetics(),
                c.aggro(),
                c.tiers(),
                c.rewards(),
                c.keywords(),
                sizes,
                c.giants(),
                c.bodies(),
                c.farmLimit());
    }

    /** It moves to where it fits, and leaves the walls around it alone. */
    private static void searchesInstead(GameTestHelper helper, int number, Runnable undo) {
        Arena arena = Arena.at(helper.getLevel(), number, 40);
        arena.fill(-3, 1, -3, 3, 7, 3, Blocks.STONE);
        arena.fill(0, 1, 0, 0, 2, 0, Blocks.AIR);
        // Ground to spawn on, and dark enough for it anywhere around.
        arena.fill(-40, 0, -40, 40, 0, 40, Blocks.STONE);
        arena.fill(-40, 10, -40, 40, 10, 40, Blocks.STONE);
        int before = count(arena, Blocks.STONE);
        List<Mob> mobs = new ArrayList<>();
        // The light is worked out beside the ticks, which fly by in tests, so each tick of waiting
        // takes real time. The limit of 20 seconds is there so that a hall that stays light fails
        // below, where the rule or config is put back.
        helper.startSequence()
                .thenWaitUntil(() -> {
                    if (lightest(arena) > 0 && helper.getTick() <= 1000) {
                        LockSupport.parkNanos(20_000_000);
                        helper.fail("still light");
                    }
                })
                .thenExecute(() ->
                        mobs.add(appear(arena, EntityType.EVOKER, Tier.NETHER_STAR, 0.5, 0.5)))
                .thenIdle(APPEARED)
                .thenExecute(() -> {
                    Mob mob = mobs.getFirst();
                    int light = lightest(arena);
                    try {
                        same(
                                helper,
                                Tier.NETHER_STAR,
                                AffixedMobs.get(mob).tier(),
                                "tier in light " + light);
                        helper.assertTrue(free(mob), "free");
                        same(helper, before, count(arena, Blocks.STONE), "stone");
                    } finally {
                        undo.run();
                        arena.fill(-40, 10, -40, 40, 10, 40, Blocks.AIR);
                        arena.close(mob);
                    }
                })
                .thenSucceed();
    }

    /** The most light anywhere on the floor that a miniboss may be moved to. */
    private static int lightest(Arena arena) {
        int most = 0;
        for (int x = -24; x <= 24; x += 6) {
            for (int z = -24; z <= 24; z += 6) {
                BlockPos pos = arena.floor().offset(x, 1, z);
                most = Math.max(most, arena.level().getMaxLocalRawBrightness(pos));
            }
        }
        return most;
    }

    /** Steps of one block and leaves are no obstacle to a boss that may not break anything. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theSearchAllowsStepsAndLeaves(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Arena arena = Arena.at(level, ARENAS + 29, 16);
        arena.fill(1, 1, -8, 8, 1, 8, Blocks.STONE);
        arena.fill(-8, 5, -8, 8, 5, 8, Blocks.OAK_LEAVES);
        Mob mob = EntityType.EVOKER.create(level);
        mob.moveTo(arena.spot(0.5, 0.5));
        helper.assertTrue(Sizes.settle(level, mob, Tier.NETHER_STAR), "fits");
        near(helper, arena.spot(0.5, 0.5).y + 1, mob.getY());
        near(helper, arena.spot(0.5, 0.5).x, mob.getX());
        arena.close();
        helper.succeed();
    }

    private static void near(GameTestHelper helper, double expected, double actual) {
        TestMobs.near(helper, expected, actual, "place");
    }

    private static Arena stone(GameTestHelper helper, int number) {
        Arena arena = Arena.at(helper.getLevel(), number, 16);
        arena.fill(-12, 0, -12, 12, 0, 12, Blocks.STONE);
        arena.fill(-12, 1, -12, 12, 12, 12, Blocks.STONE);
        return arena;
    }

    /** As if it had rolled this tier as it spawned here. */
    private static Mob appear(
            Arena arena, EntityType<? extends Mob> type, Tier tier, double x, double z) {
        Mob mob = type.create(arena.level());
        mob.moveTo(arena.spot(x, z));
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        AffixedMobs.pend(mob, tier);
        arena.level().addFreshEntity(mob);
        return mob;
    }

    /** No block reaches into its body. */
    private static boolean free(Mob mob) {
        AABB body = mob.getBoundingBox().deflate(0.01);
        return !mob.level().getBlockCollisions(mob, body).iterator().hasNext();
    }

    private static BlockState state(Arena arena, int x, int y, int z) {
        return arena.level().getBlockState(arena.floor().offset(x, y, z));
    }

    private static int count(Arena arena, Block block) {
        int count = 0;
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        arena.floor().offset(-12, 1, -12), arena.floor().offset(12, 12, 12))) {
            if (arena.level().getBlockState(pos).is(block)) {
                count++;
            }
        }
        return count;
    }

    private static List<ItemEntity> drops(Arena arena) {
        AABB around = new AABB(arena.floor()).inflate(14, 14, 14);
        return arena.level().getEntitiesOfClass(ItemEntity.class, around);
    }
}
