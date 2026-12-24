package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.projectile.ThrownPotion;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The witch's lesser abilities (#19). */
public final class WitchAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "witch";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int HEX = START + 30;
    private static final int THREAD = START + 30;
    private static final int STEP = START + 10;
    private static final int PLAYER_READY = 65;
    // Above the walls the game puts around a test.
    private static final int HEIGHT = 20;
    private static final BlockPos FEET = new BlockPos(4, HEIGHT + 1, 2);
    // Four drains at Diamond, each worse by the curses before it.
    private static final double THREAD_DAMAGE = 1.5 * 1.4 * (1 + 1.15 + 1.3 + 1.45);

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void curseTouchLaysUpToTwoCurses(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "curse_touch");
        Mob cow = cow(helper, 4);
        float[] first = {0};
        witch.setTarget(cow); // only her foes are cursed
        helper.runAtTickTime(
                START,
                () -> {
                    helper.assertTrue(MobLooks.isMarked(witch, "curse_touch"), "skulls dark");
                    first[0] = harm(witch, cow);
                    splash(helper, witch, cow.position());
                });
        helper.runAtTickTime(
                15,
                () -> {
                    near(helper, first[0] * 1.15, harm(witch, cow), "one curse");
                    splash(helper, witch, cow.position());
                });
        helper.runAtTickTime(25, () -> splash(helper, witch, cow.position()));
        helper.runAtTickTime(
                35,
                () -> {
                    int left = cow.getEffect(MobEffects.UNLUCK).getDuration();
                    helper.assertTrue(left > 160 && left <= 320, "two curses, not " + left);
                    near(helper, first[0] * 1.3, harm(witch, cow), "two curses");
                    cow.removeAllEffects(); // as milk does
                    near(helper, first[0], harm(witch, cow), "washed off");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void aPotionThatMissesDoesNotCurse(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "curse_touch");
        Mob cow = cow(helper, 7);
        witch.setTarget(cow); // only her foes are cursed
        helper.runAtTickTime(START, () -> splash(helper, witch, at(helper, 0, 1)));
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertFalse(cow.hasEffect(MobEffects.UNLUCK), "cursed from afar");
                    finish(helper);
                });
    }

    /** A potion still in the air when she dies lays nothing. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsCurseTouch(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "curse_touch");
        Mob cow = cow(helper, 5);
        witch.setTarget(cow); // only her foes are cursed
        helper.runAtTickTime(
                START,
                () -> {
                    splash(helper, witch, cow.position().add(0, 2, 0));
                    witch.kill();
                });
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertFalse(cow.hasEffect(MobEffects.UNLUCK), "cursed by the dead");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void vanillaWitchesDoNotCurse(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.NONE, null);
        Mob cow = cow(helper, 4);
        witch.setTarget(cow); // only her foes are cursed
        helper.runAtTickTime(START, () -> splash(helper, witch, cow.position()));
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(cow.hasEffect(MobEffects.WEAKNESS), "the potion reached");
                    helper.assertFalse(cow.hasEffect(MobEffects.UNLUCK), "cursed");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void lesserHexHits(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "lesser_hex");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lesser_hex", cow));
        helper.runAtTickTime(HEX - 2, () -> unhurt(helper, cow, "before the strike"));
        helper.runAtTickTime(
                HEX + 5,
                () -> {
                    near(helper, 3 * 1.15, lost(cow), "damage, with the tier's bonus");
                    same(helper, 0, cow.getEffect(MobEffects.WEAKNESS).getAmplifier(), "level");
                    finish(helper);
                });
    }

    /** The circle follows at first, then holds, with time to walk out. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void lesserHexCanBeWalkedOutOf(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "lesser_hex");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lesser_hex", cow));
        helper.runAtTickTime(HEX - 16, () -> move(helper, cow, 3.2, 5));
        helper.runAtTickTime(
                HEX + 5,
                () -> {
                    unhurt(helper, cow, "outside the circle");
                    helper.assertFalse(cow.hasEffect(MobEffects.WEAKNESS), "weakened");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsLesserHex(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "lesser_hex");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lesser_hex", cow));
        helper.runAtTickTime(HEX - 5, witch::kill);
        helper.runAtTickTime(
                HEX + 10,
                () -> {
                    unhurt(helper, cow, "a dead witch casts nothing");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "witch_hex_players")
    public void lesserHexReachesEveryPlayer(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.IRON, "lesser_hex");
        ServerPlayer first = player(helper, at(helper, -1, 5));
        ServerPlayer second = player(helper, at(helper, 1, 5));
        helper.runAtTickTime(PLAYER_READY, () -> use(helper, witch, "lesser_hex", first));
        helper.runAtTickTime(
                PLAYER_READY + 35,
                () -> {
                    helper.assertTrue(first.hasEffect(MobEffects.WEAKNESS), "the first");
                    helper.assertTrue(second.hasEffect(MobEffects.WEAKNESS), "the second");
                    remove(helper, first, second);
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void lanternThreadDrainsAndCurses(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "lantern_thread");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lantern_thread", cow));
        helper.runAtTickTime(THREAD - 2, () -> unhurt(helper, cow, "before it latches"));
        helper.runAtTickTime(
                THREAD + 60,
                () -> {
                    near(helper, THREAD_DAMAGE, lost(cow), "four drains, worse with each curse");
                    int left = cow.getEffect(MobEffects.UNLUCK).getDuration();
                    helper.assertTrue(left > 320 && left <= 480, "three curses, not " + left);
                    helper.assertFalse(Behaviors.isAttacking(witch), "still at it");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void distanceBreaksLanternThread(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "lantern_thread");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lantern_thread", cow));
        helper.runAtTickTime(THREAD + 5, () -> move(helper, cow, 0, 10));
        helper.runAtTickTime(THREAD + 8, () -> move(helper, cow, 0, 5));
        helper.runAtTickTime(
                THREAD + 50,
                () -> {
                    near(helper, 1.5 * 1.4, lost(cow), "only the first drain");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void lanternThreadCannotLatchFromAfar(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "lantern_thread");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lantern_thread", cow));
        helper.runAtTickTime(THREAD - 10, () -> move(helper, cow, 0, 10));
        helper.runAtTickTime(
                THREAD + 30,
                () -> {
                    unhurt(helper, cow, "out of reach");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "witch_thread_wall")
    public void aWallBreaksLanternThread(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "lantern_thread");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lantern_thread", cow));
        helper.runAtTickTime(THREAD - 10, () -> wall(helper, 3, Blocks.BEDROCK));
        helper.runAtTickTime(
                THREAD + 30,
                () -> {
                    unhurt(helper, cow, "behind a wall");
                    wall(helper, 3, Blocks.AIR);
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsLanternThread(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "lantern_thread");
        Mob cow = cow(helper, 5);
        helper.runAtTickTime(START, () -> use(helper, witch, "lantern_thread", cow));
        helper.runAtTickTime(THREAD + 5, witch::kill);
        helper.runAtTickTime(
                THREAD + 50,
                () -> {
                    near(helper, 1.5 * 1.4, lost(cow), "no drain after death");
                    finish(helper);
                });
    }

    /** By itself, when its target is close. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void ashStepGetsAwayFromWhoComesClose(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "ash_step");
        Mob cow = cow(helper, 7);
        // She starts in the middle of the floor, so that there is room behind her.
        Vec3 from = at(helper, 0, 7);
        witch.moveTo(from);
        move(helper, cow, 0, 9);
        helper.runAtTickTime(START, () -> witch.setTarget(cow));
        helper.runAtTickTime(
                STEP + 10,
                () -> {
                    near(helper, 5, witch.position().distanceTo(from), "blocks");
                    helper.assertTrue(witch.distanceTo(cow) > 6, "got away");
                    unhurt(helper, cow, "it does no harm");
                    AABB around = witch.getBoundingBox().inflate(8);
                    helper.assertTrue(
                            helper.getLevel()
                                    .getEntitiesOfClass(AreaEffectCloud.class, around)
                                    .isEmpty(),
                            "no cloud");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void ashStepWaitsUntilSomeoneIsClose(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "ash_step");
        Mob cow = cow(helper, 8);
        Vec3 from = witch.position();
        helper.runAtTickTime(START, () -> witch.setTarget(cow));
        helper.runAtTickTime(
                40,
                () -> {
                    near(helper, 0, witch.position().distanceTo(from), "moved");
                    finish(helper);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsAshStep(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "ash_step");
        witch.moveTo(at(helper, 0, 7));
        Mob cow = cow(helper, 9);
        helper.runAtTickTime(START, () -> use(helper, witch, "ash_step", cow));
        helper.runAtTickTime(STEP - 4, witch::kill);
        helper.runAtTickTime(
                STEP + 5,
                () -> {
                    near(helper, 0, witch.position().distanceTo(at(helper, 0, 7)), "moved");
                    finish(helper);
                });
    }

    /** A drinking witch stays to be struck. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void sheDoesNotVanishWhileDrinking(GameTestHelper helper) {
        Witch witch = witch(helper, Tier.DIAMOND, "ash_step");
        Vec3 from = at(helper, 0, 7);
        witch.moveTo(from);
        Mob cow = cow(helper, 9);
        int[] drinking = {0};
        // On fire she soon drinks against it.
        witch.setRemainingFireTicks(400);
        helper.onEachTick(() -> {
            if (drinking[0] == 0 && witch.isDrinkingPotion()) {
                drinking[0] = 1;
                use(helper, witch, "ash_step", cow);
            } else if (drinking[0] > 0 && ++drinking[0] == 16) {
                near(helper, 0, witch.position().distanceTo(from), "vanished");
                finish(helper);
            }
        });
    }

    /** Her look swings the arm, so it has to know of a throw before the potion is there. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void herLookIsToldOfAThrowBeforeIt(GameTestHelper helper) {
        floor(helper, Blocks.BARRIER);
        Witch witch = spawn(helper, EntityType.WITCH, Tier.LEATHER);
        witch.moveTo(at(helper, 0, 0));
        witch.setNoAi(false);
        Mob cow = cow(helper, 5);
        witch.setTarget(cow);
        AABB around = new AABB(at(helper, -4, -2), at(helper, 4, 9)).expandTowards(0, 4, 0);
        long[] told = {0};
        helper.onEachTick(() -> {
            long now = helper.getLevel().getGameTime();
            if (told[0] == 0 && BossPoses.pose(witch, null).move().equals("attack")) {
                told[0] = now;
            } else if (!helper.getLevel()
                    .getEntitiesOfClass(ThrownPotion.class, around)
                    .isEmpty()) {
                helper.assertTrue(told[0] > 0, "threw without a word");
                // The tick of the warning may be seen before or after the witch has moved.
                helper.assertTrue(Math.abs(now - told[0] - 9) <= 1, "told " + (now - told[0]));
                finish(helper);
            }
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void ashStepNeverComesWithBlinking(GameTestHelper helper) {
        helper.assertTrue(Keywords.conflict(keyword("ash_step"), Keywords.BLINKING), "no conflict");
        helper.succeed();
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    /** On a floor of its own, facing south, without goals. */
    private static Witch witch(GameTestHelper helper, Tier tier, String ability) {
        floor(helper, Blocks.BARRIER);
        Keyword[] keywords = ability == null ? new Keyword[0] : new Keyword[] {keyword(ability)};
        Witch witch = spawn(helper, EntityType.WITCH, tier, keywords);
        witch.moveTo(at(helper, 0, 0));
        witch.setOnGround(true);
        witch.removeAllGoals(goal -> true);
        return witch;
    }

    /** Sturdy, this far in front of where the witch starts. */
    private static Mob cow(GameTestHelper helper, int ahead) {
        Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
        cow.moveTo(at(helper, 0, ahead));
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
        cow.setHealth(400);
        cow.removeAllGoals(goal -> true);
        return cow;
    }

    private static Vec3 at(GameTestHelper helper, double side, double ahead) {
        return Vec3.atBottomCenterOf(helper.absolutePos(FEET)).add(side, 0, ahead);
    }

    private static void move(GameTestHelper helper, Mob mob, double side, double ahead) {
        Vec3 to = at(helper, side, ahead);
        mob.teleportTo(to.x, to.y, to.z);
    }

    private static void use(GameTestHelper helper, Witch witch, String move, LivingEntity target) {
        witch.setTarget(null);
        witch.setTarget(target);
        helper.assertTrue(Behaviors.startMove(witch, move), "starts " + move);
    }

    /** A splash potion of Weakness, which does no damage, breaking by this place. */
    private static void splash(GameTestHelper helper, Witch witch, Vec3 at) {
        ThrownPotion potion = new ThrownPotion(helper.getLevel(), witch);
        potion.setItem(PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WEAKNESS));
        potion.setPos(at.add(0, 1, 0));
        potion.setDeltaMovement(0, -0.5, 0);
        helper.getLevel().addFreshEntity(potion);
    }

    /** What ten damage of hers takes from it. */
    private static float harm(Witch witch, Mob cow) {
        cow.invulnerableTime = 0;
        cow.setHealth(cow.getMaxHealth());
        cow.hurt(witch.damageSources().mobProjectile(witch, witch), 10);
        float taken = lost(cow);
        cow.setHealth(cow.getMaxHealth());
        return taken;
    }

    private static float lost(LivingEntity victim) {
        return victim.getMaxHealth() - victim.getHealth();
    }

    private static void unhurt(GameTestHelper helper, Mob cow, String what) {
        near(helper, 0, lost(cow), what);
    }

    private static void floor(GameTestHelper helper, Block block) {
        for (int x = 0; x < 9; x++) {
            // No further than the next test's place, or one would clear the other's floor.
            for (int z = 0; z < 12; z++) {
                BlockPos pos = new BlockPos(x, HEIGHT, z);
                ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));
                helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                helper.setBlock(pos, block);
            }
        }
    }

    private static void wall(GameTestHelper helper, int ahead, Block block) {
        for (int x = -4; x <= 4; x++) {
            for (int y = 0; y < 3; y++) {
                helper.setBlock(FEET.offset(x, y, ahead), block);
            }
        }
    }

    private static void finish(GameTestHelper helper) {
        AABB around = new AABB(at(helper, -4, -2), at(helper, 4, 9)).expandTowards(0, 4, 0);
        helper.getLevel().getEntitiesOfClass(Mob.class, around).forEach(Mob::discard);
        floor(helper, Blocks.AIR);
        helper.succeed();
    }
}
