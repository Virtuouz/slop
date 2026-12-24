package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Spider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The spider's lesser abilities (#17). */
public final class SpiderAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "spider";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int STRAND = START + 20;
    private static final int LEAP = START + 30;
    private static final int LEAP_LANDS = LEAP + 12;
    private static final int CLIMBED = START + 30;
    // Hidden for a second, then half a second of following and 0.7 s locked.
    private static final int LOCKED = CLIMBED + 36;
    private static final int DROPPED = CLIMBED + 50;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void silkStrandHitsAndSlows(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 8, "silk_strand");
        helper.runAtTickTime(STRAND - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                STRAND + 15,
                () -> {
                    near(helper, 2 * 1.15, scene.lost(), "damage, with the tier's bonus");
                    MobEffectInstance slow = scene.cow.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
                    helper.assertTrue(slow != null && slow.getAmplifier() == 1, "Slowness II");
                    helper.assertTrue(slow.getDuration() <= 60, "for 3 s");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void silkStrandCanBeSidestepped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 8, "silk_strand");
        helper.runAtTickTime(STRAND - 4, () -> scene.move(3, 8));
        helper.runAtTickTime(
                STRAND + 25,
                () -> {
                    scene.unhurt("beside the strand");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "spider_strand_wall")
    public void silkStrandIsStoppedByCover(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 8, "silk_strand");
        helper.runAtTickTime(STRAND - 4, () -> scene.wall(5, Blocks.BEDROCK));
        helper.runAtTickTime(
                STRAND + 25,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(5, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "spider_strand_shield")
    public void aShieldStopsSilkStrand(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 8, null, keyword("silk_strand"));
        scene.cow.discard();
        ServerPlayer blocker = player(helper, scene.at(0, 8));
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    Vec3 at = scene.at(0, 8);
                    blocker.moveTo(at.x, at.y, at.z, 180, 0);
                    blocker.setYHeadRot(180);
                    blocker.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    blocker.startUsingItem(InteractionHand.OFF_HAND);
                    for (int i = 0; i < 8; i++) {
                        blocker.doTick();
                    }
                    helper.assertTrue(blocker.isBlocking(), "blocking");
                    scene.use("silk_strand", blocker);
                });
        helper.runAtTickTime(
                PLAYER_READY + 35,
                () -> {
                    near(helper, blocker.getMaxHealth(), blocker.getHealth(), "blocked");
                    helper.assertFalse(
                            blocker.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "slowed anyway");
                    remove(helper, blocker);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsSilkStrand(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 8, "silk_strand");
        helper.runAtTickTime(STRAND - 5, scene.spider::kill);
        helper.runAtTickTime(
                STRAND + 25,
                () -> {
                    scene.unhurt("a dead spider spits nothing");
                    scene.finish();
                });
    }

    /** x1.25 for whoever its strand slowed or a web holds, and for nobody else. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void itsBitesHurtTheCaughtMore(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "silk_strand");
        Mob other = scene.cow(3);
        helper.runAtTickTime(
                START,
                () -> {
                    float plain = bite(scene, other);
                    other.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100));
                    near(helper, plain, bite(scene, other), "slowed by something else");
                    other.removeAllEffects();
                    BlockPos feet = other.blockPosition();
                    helper.getLevel().setBlockAndUpdate(feet, Blocks.COBWEB.defaultBlockState());
                    near(helper, plain * 1.25, bite(scene, other), "in a web");
                    helper.getLevel().setBlockAndUpdate(feet, Blocks.AIR.defaultBlockState());
                });
        helper.runAtTickTime(
                STRAND + 15,
                () -> {
                    float caught = bite(scene, scene.cow);
                    float plain = bite(scene, other);
                    near(helper, plain * 1.25, caught, "slowed by its strand");
                    scene.cow.removeAllEffects();
                    near(helper, plain, bite(scene, scene.cow), "after milk");
                    other.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void snareLeapHitsAndLeavesAWebForAWhile(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "snare_leap");
        BlockPos feet = BlockPos.containing(scene.at(0, 6));
        helper.runAtTickTime(LEAP_LANDS - 3, () -> scene.unhurt("no damage before it lands"));
        helper.runAtTickTime(
                LEAP_LANDS + 3,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    helper.assertTrue(
                            helper.getLevel().getBlockState(feet).is(Blocks.COBWEB), "no web");
                    helper.assertTrue(
                            scene.spider.position().distanceTo(scene.at(0, 6)) < 2,
                            "landed " + scene.spider.position().distanceTo(scene.at(0, 6)));
                });
        helper.runAtTickTime(
                LEAP + 65,
                () -> {
                    helper.assertTrue(
                            helper.getLevel().getBlockState(feet).isAir(), "the web stayed");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void snareLeapCanBeSteppedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "snare_leap");
        helper.runAtTickTime(LEAP - 8, () -> scene.move(3.5, 6));
        helper.runAtTickTime(
                LEAP_LANDS + 10,
                () -> {
                    scene.unhurt("off the mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsSnareLeap(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "snare_leap");
        BlockPos feet = BlockPos.containing(scene.at(0, 6));
        helper.runAtTickTime(LEAP - 5, scene.spider::kill);
        helper.runAtTickTime(
                LEAP_LANDS + 10,
                () -> {
                    scene.unhurt("a dead spider leaps nowhere");
                    helper.assertTrue(helper.getLevel().getBlockState(feet).isAir(), "a web");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void ceilingDropGoesUpAndComesDownOnItsTarget(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "ceiling_drop");
        double floor = scene.at(0, 0).y;
        helper.runAtTickTime(
                CLIMBED - 2,
                () -> helper.assertTrue(scene.spider.getY() > floor + 4, "not up its thread"));
        helper.runAtTickTime(
                CLIMBED + 10, () -> helper.assertTrue(scene.spider.isInvisible(), "not gone"));
        // The mark is still following.
        helper.runAtTickTime(CLIMBED + 24, () -> scene.move(3, 6));
        helper.runAtTickTime(DROPPED - 2, () -> scene.unhurt("no damage before it lands"));
        helper.runAtTickTime(
                DROPPED + 3,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit where it went");
                    helper.assertFalse(scene.spider.isInvisible(), "still unseen");
                    near(helper, floor, scene.spider.getY(), "on the ground");
                    helper.assertTrue(
                            Math.abs(scene.spider.getX() - scene.at(3, 6).x) < 0.3, "off mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void ceilingDropCanBeSteppedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "ceiling_drop");
        helper.runAtTickTime(LOCKED + 3, () -> scene.move(3, 6));
        helper.runAtTickTime(
                DROPPED + 10,
                () -> {
                    scene.unhurt("off the mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void dyingStopsCeilingDrop(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "ceiling_drop");
        helper.runAtTickTime(CLIMBED + 10, scene.spider::kill);
        helper.runAtTickTime(
                DROPPED + 10,
                () -> {
                    scene.unhurt("a dead spider drops on nobody");
                    helper.assertFalse(scene.spider.isInvisible(), "left unseen");
                    scene.finish();
                });
    }

    /** It lands on every player on the mark. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "spider_drop_players")
    public void ceilingDropReachesEveryPlayer(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("ceiling_drop"));
        scene.cow.discard();
        ServerPlayer first = player(helper, scene.at(-0.6, 6));
        ServerPlayer second = player(helper, scene.at(0.6, 6));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("ceiling_drop", first));
        helper.runAtTickTime(
                PLAYER_READY + DROPPED + 5,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(second.getHealth() < second.getMaxHealth(), "the second");
                    remove(helper, first, second);
                    scene.finish();
                });
    }

    /** The mark ends with the one it was for, and it comes back down where it went up. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 300, batch = "spider_drop_gone")
    public void ceilingDropForgetsAPlayerWhoIsGone(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("ceiling_drop"));
        scene.cow.discard();
        ServerPlayer target = player(helper, scene.at(0, 7));
        ServerPlayer other = player(helper, scene.at(2.5, 7));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("ceiling_drop", target));
        helper.runAtTickTime(PLAYER_READY + CLIMBED + 24, () -> remove(helper, target));
        helper.runAtTickTime(
                PLAYER_READY + DROPPED + 5,
                () -> {
                    near(helper, scene.at(0, 0).z, scene.spider.getZ(), "back where it was");
                    near(helper, other.getMaxHealth(), other.getHealth(), "the other");
                    remove(helper, other);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void broodWrapHealsOnce(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("brood_wrap"));
        Spider spider = scene.spider;
        helper.runAtTickTime(START, () -> spider.setHealth(spider.getMaxHealth() * 0.45F));
        helper.runAtTickTime(
                START + 3,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(spider), "too early");
                    spider.setHealth(spider.getMaxHealth() * 0.3F);
                });
        helper.runAtTickTime(
                START + 6,
                () -> {
                    helper.assertTrue(Behaviors.isImmobile(spider), "not wrapped");
                    helper.assertTrue(MobLooks.isMarked(spider, "brood_wrap"), "wrap not shown");
                    helper.assertFalse(MobLooks.isMarked(spider, "wrap_torn"), "rags early");
                });
        helper.runAtTickTime(
                START + 70,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(spider), "still wrapped");
                    near(helper, spider.getMaxHealth() * 0.45, spider.getHealth(), "3 x 5%");
                    helper.assertFalse(MobLooks.isMarked(spider, "brood_wrap"), "wrap still shown");
                    helper.assertTrue(MobLooks.isMarked(spider, "wrap_torn"), "no rags");
                    spider.setHealth(spider.getMaxHealth() * 0.3F);
                });
        helper.runAtTickTime(
                START + 80,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(spider), "wrapped twice");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = BATCH)
    public void aHardHitTearsBroodWrapOpen(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("brood_wrap"));
        Spider spider = scene.spider;
        float[] left = {0};
        helper.runAtTickTime(START, () -> spider.setHealth(spider.getMaxHealth() * 0.3F));
        helper.runAtTickTime(
                START + 5,
                () -> {
                    spider.hurt(spider.damageSources().magic(), 3);
                    helper.assertTrue(Behaviors.isImmobile(spider), "torn by 3");
                    spider.invulnerableTime = 0;
                    spider.hurt(spider.damageSources().magic(), 4);
                    helper.assertFalse(Behaviors.isImmobile(spider), "not torn by 4");
                    helper.assertFalse(MobLooks.isMarked(spider, "brood_wrap"), "wrap still shown");
                    helper.assertTrue(MobLooks.isMarked(spider, "wrap_torn"), "no rags");
                    left[0] = spider.getHealth();
                });
        helper.runAtTickTime(
                START + 70,
                () -> {
                    near(helper, left[0], spider.getHealth(), "healed after being torn");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsBroodWrap(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("brood_wrap"));
        Spider spider = scene.spider;
        helper.runAtTickTime(START, () -> spider.setHealth(spider.getMaxHealth() * 0.3F));
        helper.runAtTickTime(START + 10, spider::kill);
        helper.runAtTickTime(
                START + 30,
                () -> {
                    helper.assertTrue(spider.getHealth() <= 0, "healed when dead");
                    helper.assertFalse(MobLooks.isMarked(spider, "brood_wrap"), "wrap on the dead");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void broodWrapNeverRollsWithBlinking(GameTestHelper helper) {
        helper.assertTrue(Keywords.conflict(keyword("brood_wrap"), Keywords.BLINKING), "no clash");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void vanillaSpidersDoNothingNew(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.NONE, 6, null);
        Spider spider = scene.spider;
        helper.runAtTickTime(START, () -> spider.setHealth(spider.getMaxHealth() * 0.3F));
        helper.runAtTickTime(
                START + 30,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(spider), "held");
                    near(helper, spider.getMaxHealth() * 0.3, spider.getHealth(), "health");
                    helper.assertFalse(
                            Behaviors.startMove(spider, "ceiling_drop"), "has an ability");
                    scene.finish();
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    /** What a bite of 10 takes from it. */
    private static float bite(Scene scene, Mob victim) {
        victim.invulnerableTime = 0;
        victim.setHealth(victim.getMaxHealth());
        victim.hurt(scene.spider.damageSources().mobAttack(scene.spider), 10);
        float lost = victim.getMaxHealth() - victim.getHealth();
        victim.setHealth(victim.getMaxHealth());
        return lost;
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }

    /**
     * A spider on a strip of barriers, facing a sturdy cow. It has no goals of its own, and no AI
     * until it uses an ability, which it needs to leap.
     */
    private record Scene(
            GameTestHelper helper, Spider spider, Mob cow, BlockPos start, float full) {
        // Above the walls the game puts around a test.
        private static final int HEIGHT = 20;

        /**
         * @param ahead how far in front of the spider the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper, Tier tier, int ahead, String move, Keyword... keywords) {
            floor(helper, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Spider spider = spawn(helper, EntityType.SPIDER, tier, keywords);
            BlockPos start = new BlockPos(4, HEIGHT + 1, 2);
            spider.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            spider.setOnGround(true);
            spider.removeAllGoals(goal -> true);
            Mob cow = cow(helper, start.south(ahead));
            Scene scene = new Scene(helper, spider, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(START, () -> scene.use(move, cow));
            }
            return scene;
        }

        void use(String move, LivingEntity target) {
            // Only from here, or it would pick a player and start by itself.
            spider.setNoAi(false);
            spider.setTarget(null);
            spider.setTarget(target);
            helper.assertTrue(Behaviors.startMove(spider, move), "starts " + move);
        }

        private static Mob cow(GameTestHelper helper, BlockPos pos) {
            Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
            cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            cow.removeAllGoals(goal -> true);
            cow.setNoAi(false);
            return cow;
        }

        Mob cow(int ahead) {
            return cow(helper, start.south(ahead));
        }

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        /** Puts the cow this far to the side of the spider's start and in front of it. */
        void move(double side, double ahead) {
            Vec3 to = at(side, ahead);
            cow.teleportTo(to.x, to.y, to.z);
        }

        void wall(int ahead, Block block) {
            for (int x = -4; x <= 4; x++) {
                for (int y = 0; y < 3; y++) {
                    helper.setBlock(start.offset(x, y, ahead), block);
                }
            }
        }

        float lost() {
            return full - cow.getHealth();
        }

        void unhurt(String what) {
            near(helper, full, cow.getHealth(), what);
        }

        void finish() {
            spider.discard();
            cow.discard();
            floor(helper, false);
            helper.succeed();
        }

        private static void floor(GameTestHelper helper, boolean there) {
            for (int x = 0; x < 9; x++) {
                // No further than the next test's place, or one would clear the other's floor.
                for (int z = 0; z < 12; z++) {
                    BlockPos pos = new BlockPos(x, HEIGHT, z);
                    ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));
                    helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                    // Barriers, which shade nothing: other tests below need the sun.
                    helper.setBlock(pos, there ? Blocks.BARRIER : Blocks.AIR);
                }
            }
        }
    }
}
