package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class BoneSovereignGameTest implements FabricGameTest {
    // Where the cow stands, three blocks south of the boss.
    private static final BlockPos AHEAD = POS.south(3);
    // Out of the way of everything the boss does.
    private static final BlockPos AWAY = new BlockPos(0, 2, 0);
    private static final int SEED = 7;

    @GameTest(template = EMPTY_STRUCTURE)
    public void sovereignHasItsFiveMoves(GameTestHelper helper) {
        same(
                helper,
                "[aimed_arrow, royal_guard, arrow_rain, soul_lance, bone_prison]",
                Behaviors.moveNames(Keywords.BONE_SOVEREIGN).toString(),
                "moves");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void aimedArrowFliesAtItsStrike(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "aimed_arrow");
        helper.runAtTickTime(
                21,
                () -> {
                    same(helper, 0, arrows(helper), "no arrow yet");
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before");
                });
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "hit");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void aimedArrowCanBeDodged(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "aimed_arrow");
        // The aim has stopped following by now.
        helper.runAtTickTime(19, () -> move(helper, cow, AHEAD.west(3)));
        helper.runAtTickTime(
                23, () -> same(helper, 1, arrows(helper), "one arrow, past where it stood"));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "dodged");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void enragedSovereignFiresThreeArrows(GameTestHelper helper) {
        Mob boss = boss(helper);
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, AHEAD);
        // The roar comes first.
        helper.runAtTickTime(70, () -> start(helper, boss, "aimed_arrow", cow));
        helper.runAtTickTime(87, () -> move(helper, cow, AWAY));
        helper.runAtTickTime(
                91,
                () -> {
                    same(helper, 3, arrows(helper), "arrows");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 180)
    public void royalGuardIsCalledUpToItsLimit(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, POS.south(2));
        // The guards go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        helper.onEachTick(() -> Summons.of(boss).forEach(Mob::setPersistenceRequired));
        start(helper, boss, cow, "royal_guard");
        helper.runAtTickTime(38, () -> same(helper, 0, Summons.of(boss).size(), "warning first"));
        helper.runAtTickTime(
                50,
                () -> {
                    same(helper, 3, Summons.of(boss).size(), "first call");
                    for (Mob guard : Summons.of(boss)) {
                        same(helper, EntityType.SKELETON, guard.getType(), "guard");
                        same(helper, Items.BOW, guard.getMainHandItem().getItem(), "weapon");
                        same(
                                helper,
                                Items.IRON_HELMET,
                                guard.getItemBySlot(EquipmentSlot.HEAD).getItem(),
                                "helmet");
                        CompoundTag tag = new CompoundTag();
                        guard.saveWithoutId(tag);
                        // Only the helmet: the bow drops as usual.
                        near(
                                helper,
                                0,
                                tag.getList("ArmorDropChances", 5)
                                        .getFloat(EquipmentSlot.HEAD.getIndex()),
                                "drop chance");
                        guard.setNoAi(true);
                    }
                });
        helper.runAtTickTime(80, () -> again(helper, boss, "royal_guard"));
        helper.runAtTickTime(
                125,
                () -> {
                    same(helper, 6, Summons.of(boss).size(), "second call");
                    Summons.of(boss).forEach(guard -> guard.setNoAi(true));
                    Cooldowns.start(boss, "move.royal_guard", 0);
                });
        helper.runAtTickTime(
                160,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "not at the limit");
                    same(helper, 6, Summons.of(boss).size(), "at the limit");
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void arrowRainHitsTheMarkedCircle(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        helper.runAtTickTime(
                38, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                75,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "rained on");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void arrowRainCanBeLeftOrSheltered(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        // The mark has stopped following by now, and a roof goes up over it.
        helper.runAtTickTime(
                24,
                () -> {
                    for (int x = -1; x <= 1; x++) {
                        for (int z = -1; z <= 1; z++) {
                            helper.setBlock(AHEAD.offset(x, 3, z), Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                48,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "sheltered");
                    move(helper, cow, AWAY);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "gone");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void soulLanceHitsOnceAndSlows(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        float[] health = {0};
        helper.runAtTickTime(
                31, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                34,
                () -> {
                    health[0] = cow.getHealth();
                    helper.assertTrue(health[0] < cow.getMaxHealth() - 20, "hit hard");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                });
        helper.runAtTickTime(
                60,
                () -> {
                    near(helper, health[0], cow.getHealth(), "one shot, not a beam");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void soulLanceLineLocksBeforeTheShot(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        // Half a second before the shot the line stays where it is.
        helper.runAtTickTime(25, () -> move(helper, cow, AHEAD.west(2)));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "stepped out of the line");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void guardsWardOffProjectiles(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "royal_guard");
        helper.runAtTickTime(
                50,
                () -> {
                    float full = boss.getHealth();
                    Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                    arrow.setPos(boss.position().add(0, 1, 1));
                    DamageSources sources = helper.getLevel().damageSources();
                    boss.hurt(sources.arrow(arrow, cow), 10);
                    boss.hurt(sources.thrown(arrow, cow), 10);
                    near(helper, full, boss.getHealth(), "shatters on the ward");
                    boss.invulnerableTime = 0;
                    boss.hurt(sources.mobAttack(cow), 10);
                    helper.assertTrue(boss.getHealth() < full, "melee gets through");
                    boss.setHealth(full);
                    Summons.of(boss).forEach(Mob::kill);
                });
        helper.runAtTickTime(
                55,
                () -> {
                    float full = boss.getHealth();
                    Arrow arrow = EntityType.ARROW.create(helper.getLevel());
                    arrow.setPos(boss.position().add(0, 1, 1));
                    boss.invulnerableTime = 0;
                    boss.hurt(helper.getLevel().damageSources().arrow(arrow, cow), 10);
                    helper.assertTrue(boss.getHealth() < full, "no guards, no ward");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120)
    public void guardsAreKeptClose(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        move(helper, boss, new BlockPos(0, 2, 0));
        Mob cow = cow(helper, new BlockPos(1, 2, 1));
        cow.setInvulnerable(true);
        start(helper, boss, cow, "royal_guard");
        Vec3 far = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(7, 2, 7)));
        helper.runAtTickTime(
                50,
                () ->
                        Summons.of(boss)
                                .forEach(guard -> {
                                    guard.setPersistenceRequired();
                                    // Their keywords are random, and a blinking one that is hit
                                    // by a stray arrow can end up where no thread gets it back.
                                    guard.setInvulnerable(true);
                                    guard.setPos(far);
                                }));
        helper.runAtTickTime(
                110,
                () -> {
                    for (Mob guard : Summons.of(boss)) {
                        helper.assertTrue(
                                guard.distanceTo(boss) < 7.5,
                                "stayed " + guard.distanceTo(boss) + " away");
                    }
                    Summons.of(boss).forEach(Mob::discard);
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void bonePrisonIsOnlyForThoseWhoComeClose(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.SKELETON, Tier.NETHERITE, Keywords.BONE_SOVEREIGN);
        TestMobs.onlyMoves(boss, Keywords.BONE_SOVEREIGN, "bone_prison");
        move(helper, boss, new BlockPos(1, 2, 1));
        Mob cow = cow(helper, new BlockPos(6, 2, 6));
        helper.runAtTickTime(2, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "too far");
                    move(helper, cow, new BlockPos(3, 2, 3));
                });
        helper.runAtTickTime(
                25,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "close enough");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void heStepsBackFromHisPrison(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, POS.south(2));
        start(helper, boss, cow, "bone_prison");
        Vec3 from = boss.position();
        helper.runAtTickTime(28, () -> near(helper, 0, boss.position().distanceTo(from), "stays"));
        helper.runAtTickTime(
                35,
                () -> {
                    helper.assertTrue(boss.distanceTo(cow) > 4.5, "stepped back");
                    helper.assertTrue(helper.getLevel().noCollision(boss), "not stuck in a wall");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 80)
    public void coverStopsTheSoulLance(GameTestHelper helper) {
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "soul_lance");
        // Ducking behind a wall works even after the line has locked.
        helper.runAtTickTime(
                27,
                () -> {
                    for (int x = 2; x <= 6; x++) {
                        for (int y = 2; y <= 5; y++) {
                            helper.setBlock(x, y, POS.getZ() + 2, Blocks.STONE);
                        }
                    }
                });
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "behind the wall");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonHoldsThenSnapsShut(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        float[] health = {cow.getMaxHealth()};
        helper.runAtTickTime(
                28, () -> near(helper, cow.getMaxHealth(), cow.getHealth(), "no damage before"));
        helper.runAtTickTime(
                36,
                () -> {
                    near(helper, health[0], cow.getHealth(), "inside the ring is only slowed");
                    helper.assertTrue(cow.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed");
                    // Walking into the ribs gets pushed back.
                    onRing(helper, cow, gap + Math.PI, 2.9);
                });
        helper.runAtTickTime(
                38,
                () -> {
                    Vec3 push = cow.getDeltaMovement();
                    double out =
                            push.x * Math.cos(gap + Math.PI) + push.z * Math.sin(gap + Math.PI);
                    helper.assertTrue(out < 0, "held in: " + push);
                    move(helper, cow, AHEAD);
                });
        helper.runAtTickTime(
                95,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "snapped shut");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonHurtsOnTheRing(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        helper.runAtTickTime(29, () -> onRing(helper, cow, gap + Math.PI, 3));
        helper.runAtTickTime(
                33,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "speared");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 160)
    public void enragedPrisonHasANarrowerGap(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        Mob cow = cow(helper, AHEAD);
        // The roar comes first.
        helper.runAtTickTime(
                70,
                () -> {
                    boss.getRandom().setSeed(SEED);
                    start(helper, boss, "bone_prison", cow);
                });
        double gap = RandomSource.create(SEED).nextDouble() * Math.PI * 2;
        // 35 degrees off the middle of the gap is inside the calm one, outside this one.
        helper.runAtTickTime(97, () -> onRing(helper, cow, gap + Math.toRadians(35), 3));
        helper.runAtTickTime(
                102,
                () -> {
                    helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), "speared");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void bonePrisonCanBeLeftByItsGap(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        double gap = prison(helper, boss, cow);
        helper.runAtTickTime(29, () -> onRing(helper, cow, gap, 3));
        helper.runAtTickTime(36, () -> onRing(helper, cow, gap, 4.5));
        helper.runAtTickTime(
                95,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "walked out");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 140)
    public void dyingCancelsMovesAndWhatTheyLeft(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        prison(helper, boss, cow);
        helper.runAtTickTime(40, () -> boss.kill());
        helper.runAtTickTime(
                100,
                () -> {
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "nothing snaps shut");
                    done(helper, boss, cow);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingMidWindUpFiresNothing(GameTestHelper helper) {
        floor(helper);
        Mob boss = boss(helper);
        Mob cow = cow(helper, AHEAD);
        start(helper, boss, cow, "arrow_rain");
        helper.runAtTickTime(15, () -> boss.kill());
        helper.runAtTickTime(
                70,
                () -> {
                    same(helper, 0, arrows(helper), "arrows");
                    near(helper, cow.getMaxHealth(), cow.getHealth(), "unhurt");
                    done(helper, boss, cow);
                });
    }

    /** A boss that only does what the test tells it to. */
    private static Mob boss(GameTestHelper helper) {
        Mob boss = spawn(helper, EntityType.SKELETON, Tier.NETHERITE, Keywords.BONE_SOVEREIGN);
        TestMobs.onlyMoves(boss, Keywords.BONE_SOVEREIGN, "enrage");
        return boss;
    }

    private static Mob cow(GameTestHelper helper, BlockPos at) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, at);
        // A miniboss's hit would kill most mobs outright.
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        cow.setHealth(200);
        cow.setNoGravity(true);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        return cow;
    }

    private static void start(GameTestHelper helper, Mob boss, Mob cow, String move) {
        helper.runAtTickTime(2, () -> start(helper, boss, move, cow));
    }

    private static void start(GameTestHelper helper, Mob boss, String move, Mob cow) {
        boss.setTarget(cow);
        helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
    }

    private static void again(GameTestHelper helper, Mob boss, String move) {
        Cooldowns.start(boss, "move." + move, 0);
        helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
    }

    /** Starts a prison around the cow and says at which angle its gap will be. */
    private static double prison(GameTestHelper helper, Mob boss, Mob cow) {
        helper.runAtTickTime(
                2,
                () -> {
                    boss.getRandom().setSeed(SEED);
                    start(helper, boss, "bone_prison", cow);
                });
        return RandomSource.create(SEED).nextDouble() * Math.PI * 2;
    }

    /** Puts the cow at an angle and distance from where it first stood. */
    private static void onRing(GameTestHelper helper, Mob cow, double angle, double distance) {
        Vec3 center = Vec3.atBottomCenterOf(helper.absolutePos(AHEAD));
        cow.setPos(center.add(Math.cos(angle) * distance, 0, Math.sin(angle) * distance));
        cow.setDeltaMovement(Vec3.ZERO);
    }

    private static void move(GameTestHelper helper, Mob mob, BlockPos to) {
        mob.setPos(Vec3.atBottomCenterOf(helper.absolutePos(to)));
        mob.setDeltaMovement(Vec3.ZERO);
    }

    /** Those inside this test's own space. */
    private static int arrows(GameTestHelper helper) {
        AABB inside =
                new AABB(
                        Vec3.atLowerCornerOf(helper.absolutePos(BlockPos.ZERO)),
                        Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(8, 8, 8))));
        return helper.getLevel().getEntitiesOfClass(Arrow.class, inside).size();
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static void done(GameTestHelper helper, Mob boss, Mob cow) {
        boss.discard();
        cow.discard();
        helper.succeed();
    }
}
