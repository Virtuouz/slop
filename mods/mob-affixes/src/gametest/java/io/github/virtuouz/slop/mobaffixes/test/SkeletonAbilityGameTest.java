package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The skeleton's lesser abilities (#16). */
public final class SkeletonAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "skeleton";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int ARROW = START + 32;
    // The arrow holds still and the mark stops following this long before the shot.
    private static final int ARROW_LOCK = ARROW - 10;
    private static final int CIRCLE = START + 30;
    // The ring has closed this long after it was cast.
    private static final int CLOSED = CIRCLE + 40;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void lastBonesHaveTimeToSettle(GameTestHelper helper) {
        Skeleton king =
                TestMobs.spawnFullSize(
                        helper, EntityType.SKELETON, Tier.NETHERITE, Keywords.BONE_SOVEREIGN);
        Skeleton beast =
                TestMobs.spawnFullSize(
                        helper, EntityType.SKELETON, Tier.NETHER_STAR, Keywords.BONE_SOVEREIGN);
        Skeleton lesser = spawn(helper, EntityType.SKELETON, Tier.IRON);
        helper.runAtTickTime(
                2,
                () -> {
                    king.kill();
                    beast.kill();
                    lesser.kill();
                });
        helper.runAtTickTime(
                24, () -> helper.assertTrue(lesser.isRemoved(), "ordinary skeleton lingered"));
        helper.runAtTickTime(
                77,
                () -> {
                    for (Skeleton boss : List.of(king, beast)) {
                        helper.assertTrue(
                                boss.isDeadOrDying() && !boss.isRemoved() && boss.deathTime >= 74,
                                "lost the last bones");
                    }
                });
        helper.runAtTickTime(
                83,
                () -> {
                    helper.assertTrue(
                            king.isRemoved() && beast.isRemoved(), "the bones stayed behind");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void runeArrowHangsAndThenHits(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "rune_arrow");
        helper.runAtTickTime(
                START + 5,
                () -> {
                    helper.assertTrue(scene.skeleton.isUsingItem(), "not drawing its bow");
                    helper.assertTrue(scene.skeleton.isAggressive(), "bow not raised");
                });
        helper.runAtTickTime(ARROW - 2, () -> scene.unhurt("no damage while it hangs"));
        helper.runAtTickTime(
                ARROW + 10,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void runeArrowFollowsUntilItLocks(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "rune_arrow");
        helper.runAtTickTime(START + 8, () -> scene.move(2, 6));
        helper.runAtTickTime(
                ARROW + 10,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "followed");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void runeArrowCanBeSteppedAwayFrom(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "rune_arrow");
        helper.runAtTickTime(ARROW_LOCK + 2, () -> scene.move(1.5, 6));
        helper.runAtTickTime(
                ARROW + 10,
                () -> {
                    scene.unhurt("off the mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "skeleton_wall")
    public void aBlockStopsRuneArrow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "rune_arrow");
        helper.runAtTickTime(ARROW_LOCK + 2, () -> scene.wall(4, Blocks.BEDROCK));
        helper.runAtTickTime(
                ARROW + 10,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(4, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsRuneArrow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "rune_arrow");
        helper.runAtTickTime(ARROW - 5, scene.skeleton::kill);
        helper.runAtTickTime(
                ARROW + 20,
                () -> {
                    scene.unhurt("the arrow falls with him");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void unsteadyMagicBackfiresWhenHitMidDraw(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 4, null, keyword("unsteady_magic"));
        Skeleton skeleton = scene.skeleton;
        DamageSource blow = skeleton.damageSources().mobAttack(scene.cow);
        float[] calm = new float[1];
        helper.runAtTickTime(
                START,
                () -> {
                    skeleton.setTarget(scene.cow);
                    calm[0] = damage(skeleton, blow);
                    helper.assertFalse(Behaviors.isImmobile(skeleton), "staggered at rest");
                    skeleton.startUsingItem(InteractionHand.MAIN_HAND);
                });
        helper.runAtTickTime(
                START + 8,
                () -> {
                    near(helper, calm[0] * 1.5, damage(skeleton, blow), "mid-draw");
                    helper.assertFalse(skeleton.isUsingItem(), "still drawing");
                    helper.assertTrue(Behaviors.isImmobile(skeleton), "not staggered");
                    helper.assertTrue(
                            BossPoses.pose(skeleton, null).move().equals("unsteady_magic"),
                            "no backfire to see");
                });
        helper.runAtTickTime(
                START + 45,
                () -> {
                    helper.assertFalse(Behaviors.isImmobile(skeleton), "still staggered");
                    // Not again so soon.
                    skeleton.startUsingItem(InteractionHand.MAIN_HAND);
                    near(helper, calm[0], damage(skeleton, blow), "again at once");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void unsteadyMagicStrengthensArrows(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 4, null, keyword("unsteady_magic"));
        helper.runAtTickTime(
                START,
                () -> {
                    Arrow arrow =
                            new Arrow(
                                    helper.getLevel(),
                                    scene.skeleton,
                                    new ItemStack(Items.ARROW),
                                    null);
                    scene.cow.hurt(scene.skeleton.damageSources().arrow(arrow, scene.skeleton), 10);
                    // Times the tier's bonus for what isn't melee.
                    near(helper, 10 * 1.15 * 1.2, scene.lost(), "arrow");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void runeCircleClosesOnWhoStays(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "rune_circle");
        helper.runAtTickTime(
                START + 5,
                () -> helper.assertFalse(scene.skeleton.isUsingItem(), "casts without the bow"));
        helper.runAtTickTime(CIRCLE + 5, () -> scene.unhurt("the ring is still far"));
        helper.runAtTickTime(
                CLOSED + 5,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void runeCircleCanBeLeftBeforeItCloses(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 4, "rune_circle");
        helper.runAtTickTime(CIRCLE - 6, () -> scene.move(0, 9));
        helper.runAtTickTime(
                CLOSED + 5,
                () -> {
                    scene.unhurt("outside the ring");
                    scene.finish();
                });
    }

    /** Twelve players around its middle: those on the open side are passed by. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "skeleton_circle_players")
    public void runeCircleReachesEveryPlayerButThoseInItsGap(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("rune_circle"));
        List<ServerPlayer> players = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            double angle = Math.PI * 2 * i / 12;
            players.add(player(helper, scene.at(2 * Math.cos(angle), 6 + 2 * Math.sin(angle))));
        }
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("rune_circle", scene.cow));
        helper.runAtTickTime(
                PLAYER_READY + 75,
                () -> {
                    long spared =
                            players.stream()
                                    .filter(player -> player.getHealth() == player.getMaxHealth())
                                    .count();
                    helper.assertTrue(spared >= 2 && spared <= 3, "spared " + spared);
                    players.forEach(player -> remove(helper, player));
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsRuneCircle(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "rune_circle");
        helper.runAtTickTime(CIRCLE + 8, scene.skeleton::kill);
        helper.runAtTickTime(
                CLOSED + 5,
                () -> {
                    scene.unhurt("the shards fall with him");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void eachSpellCostsFleshAndQuickensHim(GameTestHelper helper) {
        Scene scene =
                Scene.of(
                        helper,
                        Tier.DIAMOND,
                        6,
                        "rune_circle",
                        keyword("rune_circle"),
                        keyword("flesh_price"));
        Skeleton skeleton = scene.skeleton;
        double speed = skeleton.getAttributeValue(Attributes.MOVEMENT_SPEED);
        helper.runAtTickTime(
                CIRCLE - 2,
                () -> near(helper, skeleton.getMaxHealth(), skeleton.getHealth(), "not cast yet"));
        helper.runAtTickTime(
                CIRCLE + 3,
                () -> {
                    near(helper, skeleton.getMaxHealth() * 0.92, skeleton.getHealth(), "health");
                    near(
                            helper,
                            speed * 1.1,
                            skeleton.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            "speed");
                    helper.assertTrue(MobLooks.isMarked(skeleton, "flesh_price_1"), "whole");
                    helper.assertFalse(MobLooks.isMarked(skeleton, "flesh_price_2"), "two gone");
                });
        // Nearly spent, it still doesn't kill him.
        helper.runAtTickTime(CLOSED, () -> skeleton.setHealth(2));
        helper.runAtTickTime(CLOSED + 2, () -> scene.use("rune_circle", scene.cow));
        helper.runAtTickTime(
                CLOSED + 36,
                () -> {
                    near(helper, 1, skeleton.getHealth(), "health");
                    near(
                            helper,
                            speed * 1.2,
                            skeleton.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            "speed after two");
                    helper.assertTrue(MobLooks.isMarked(skeleton, "flesh_price_2"), "one gone");
                    scene.finish();
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    private static float damage(Mob mob, DamageSource source) {
        mob.invulnerableTime = 0;
        mob.setHealth(mob.getMaxHealth());
        mob.hurt(source, 10);
        return mob.getMaxHealth() - mob.getHealth();
    }

    /**
     * A skeleton with a bow on a floor of barriers, facing a sturdy cow. It has no goals of its own
     * and no AI.
     */
    private record Scene(
            GameTestHelper helper, Skeleton skeleton, Mob cow, BlockPos start, float full) {
        // Above the walls the game puts around a test.
        private static final int HEIGHT = 20;

        /**
         * @param ahead how far in front of the skeleton the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper, Tier tier, int ahead, String move, Keyword... keywords) {
            floor(helper, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Skeleton skeleton = spawn(helper, EntityType.SKELETON, tier, keywords);
            // The sun doesn't matter here.
            skeleton.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, -1));
            skeleton.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
            BlockPos start = new BlockPos(4, HEIGHT + 1, 2);
            skeleton.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            skeleton.setOnGround(true);
            skeleton.removeAllGoals(goal -> true);
            Mob cow = cow(helper, start.south(ahead));
            Scene scene = new Scene(helper, skeleton, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(START, () -> scene.use(move, cow));
            }
            return scene;
        }

        void use(String move, LivingEntity target) {
            skeleton.setTarget(null);
            skeleton.setTarget(target);
            helper.assertTrue(Behaviors.startMove(skeleton, move), "starts " + move);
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

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        /** Puts the cow this far to the side of the skeleton's start and in front of it. */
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
            skeleton.discard();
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
