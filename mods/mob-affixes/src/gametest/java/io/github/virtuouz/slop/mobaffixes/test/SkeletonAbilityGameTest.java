package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Skeleton;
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
    private static final int LANCE = START + 20;
    private static final int SNARE = START + 24;
    // The ribs snap shut this long after they rose.
    private static final int SHUT = SNARE + 24;
    private static final int RAIN = START + 30;
    private static final int SQUIRE = START + 30;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void piercingArrowHitsAfterADrawnBow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 5, "piercing_arrow");
        helper.runAtTickTime(
                START + 8,
                () -> {
                    helper.assertTrue(scene.skeleton.isUsingItem(), "not drawing its bow");
                    helper.assertTrue(scene.skeleton.isAggressive(), "bow not raised");
                });
        helper.runAtTickTime(LANCE - 2, () -> scene.unhurt("no damage before the shot"));
        helper.runAtTickTime(
                LANCE + 3,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    helper.assertFalse(scene.skeleton.isUsingItem(), "still drawing");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "skeleton_lance_players")
    public void piercingArrowGoesThroughEveryPlayerOnItsLine(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 5, null, keyword("piercing_arrow"));
        scene.cow.discard();
        ServerPlayer first = player(helper, scene.at(0, 5));
        ServerPlayer behind = player(helper, scene.at(0, 7));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("piercing_arrow", first));
        helper.runAtTickTime(
                PLAYER_READY + 30,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(behind.getHealth() < behind.getMaxHealth(), "behind them");
                    remove(helper, first, behind);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void piercingArrowFollowsUntilItLocks(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "piercing_arrow");
        helper.runAtTickTime(START + 8, () -> scene.move(2, 6));
        helper.runAtTickTime(
                LANCE + 3,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "followed");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void piercingArrowCanBeSidestepped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "piercing_arrow");
        // It locks 6 ticks before the shot.
        helper.runAtTickTime(LANCE - 4, () -> scene.move(1.5, 6));
        helper.runAtTickTime(
                LANCE + 3,
                () -> {
                    scene.unhurt("beside the line");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "skeleton_wall")
    public void aBlockStopsPiercingArrow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "piercing_arrow");
        helper.runAtTickTime(LANCE - 4, () -> scene.wall(3, Blocks.BEDROCK));
        helper.runAtTickTime(
                LANCE + 3,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(3, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsPiercingArrow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 6, "piercing_arrow");
        helper.runAtTickTime(LANCE - 3, scene.skeleton::kill);
        helper.runAtTickTime(
                LANCE + 20,
                () -> {
                    scene.unhurt("a dead skeleton shoots nothing");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void ribSnareHurtsWhoStaysUntilItShuts(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "rib_snare");
        helper.runAtTickTime(SHUT - 4, () -> scene.unhurt("no damage before it shuts"));
        helper.runAtTickTime(
                SHUT + 4,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void ribSnareCanBeSteppedOutOfBeforeItRises(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "rib_snare");
        helper.runAtTickTime(SNARE - 5, () -> scene.move(3, 3));
        helper.runAtTickTime(
                SHUT + 4,
                () -> {
                    scene.unhurt("out of the ring");
                    scene.finish();
                });
    }

    /** Some sides hold whoever is inside back, and one doesn't: that way out is safe. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void ribSnareHasOneOpenSide(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "rib_snare");
        Mob cow = scene.cow;
        List<Double> open = new ArrayList<>();
        int sides = 12;
        for (int i = 0; i <= sides; i++) {
            int side = i;
            helper.runAtTickTime(
                    SNARE + 2 + side,
                    () -> {
                        if (side > 0 && cow.getDeltaMovement().horizontalDistance() < 0.01) {
                            open.add(Math.PI * 2 * (side - 1) / sides);
                        }
                        if (side < sides) {
                            cow.setNoAi(true);
                            double angle = Math.PI * 2 * side / sides;
                            scene.move(1.5 * Math.cos(angle), 3 + 1.5 * Math.sin(angle));
                            cow.setDeltaMovement(Vec3.ZERO);
                        }
                    });
        }
        helper.runAtTickTime(
                SNARE + 4 + sides,
                () -> {
                    helper.assertTrue(
                            open.size() >= 2 && open.size() <= 3, "open sides: " + open.size());
                    double angle = open.get(0);
                    scene.move(2.6 * Math.cos(angle), 3 + 2.6 * Math.sin(angle));
                });
        helper.runAtTickTime(
                SHUT + 4,
                () -> {
                    scene.unhurt("left through the gap");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsRibSnare(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "rib_snare");
        helper.runAtTickTime(SNARE + 8, scene.skeleton::kill);
        helper.runAtTickTime(
                SHUT + 10,
                () -> {
                    scene.unhurt("its ribs fall with it");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void lesserRainFallsOnItsMark(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "lesser_rain");
        helper.runAtTickTime(RAIN + 6, () -> scene.unhurt("nothing has landed yet"));
        helper.runAtTickTime(
                RAIN + 50,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void lesserRainCanBeWalkedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "lesser_rain");
        helper.runAtTickTime(RAIN - 6, () -> scene.move(3.5, 8));
        helper.runAtTickTime(
                RAIN + 50,
                () -> {
                    scene.unhurt("outside the circle");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "skeleton_roof")
    public void aRoofSheltersFromLesserRain(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "lesser_rain");
        helper.runAtTickTime(RAIN - 4, () -> scene.roof(8, Blocks.BEDROCK));
        helper.runAtTickTime(
                RAIN + 50,
                () -> {
                    scene.unhurt("under a roof");
                    scene.roof(8, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsLesserRainBeforeTheShot(GameTestHelper helper) {
        dyingStopsLesserRain(helper, RAIN - 10);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsTheFallingRain(GameTestHelper helper) {
        dyingStopsLesserRain(helper, RAIN + 5);
    }

    private static void dyingStopsLesserRain(GameTestHelper helper, int when) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "lesser_rain");
        helper.runAtTickTime(when, scene.skeleton::kill);
        helper.runAtTickTime(
                RAIN + 50,
                () -> {
                    scene.unhurt("no rain without the archer");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "skeleton_rain_players")
    public void lesserRainReachesEveryPlayer(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, null, keyword("lesser_rain"));
        scene.cow.discard();
        ServerPlayer first = player(helper, scene.at(-0.7, 8));
        ServerPlayer second = player(helper, scene.at(0.7, 8));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("lesser_rain", first));
        helper.runAtTickTime(
                PLAYER_READY + 80,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(second.getHealth() < second.getMaxHealth(), "the second");
                    remove(helper, first, second);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "skeleton_squire")
    public void boneSquireWardsItAgainstShotsWhileItLives(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "bone_squire");
        Skeleton knight = scene.skeleton;
        DamageSource shot = knight.damageSources().mobProjectile(scene.cow, scene.cow);
        DamageSource blow = knight.damageSources().mobAttack(scene.cow);
        float[] full = new float[2];
        helper.runAtTickTime(
                START + 5,
                () -> {
                    full[0] = damage(knight, shot);
                    full[1] = damage(knight, blow);
                });
        helper.runAtTickTime(
                SQUIRE + 5,
                () -> {
                    List<Mob> squires = Summons.of(knight);
                    same(helper, 1, squires.size(), "squires");
                    Mob squire = squires.get(0);
                    same(helper, Tier.NONE, AffixedMobs.get(squire).tier(), "a plain skeleton");
                    helper.assertTrue(
                            squire.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET),
                            "no helmet against the sun");
                    near(helper, full[0] / 2, damage(knight, shot), "a shot");
                    near(helper, full[1], damage(knight, blow), "a blow");
                });
        helper.runAtTickTime(SQUIRE + 30, () -> scene.use("bone_squire", scene.cow));
        helper.runAtTickTime(
                SQUIRE + 70,
                () -> {
                    same(helper, 1, Summons.of(knight).size(), "never more than one");
                    Summons.of(knight).forEach(Mob::kill);
                    near(helper, full[0], damage(knight, shot), "without its squire");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsBoneSquire(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 8, "bone_squire");
        helper.runAtTickTime(SQUIRE - 5, scene.skeleton::kill);
        helper.runAtTickTime(
                SQUIRE + 20,
                () -> {
                    same(helper, 0, Summons.of(scene.skeleton).size(), "squires");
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
     * A skeleton with a bow on a floor of barriers, facing a sturdy cow. It has no goals of its
     * own and no AI.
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

        void roof(int ahead, Block block) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    helper.setBlock(start.offset(x, 2, ahead + z), block);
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
            Summons.of(skeleton).forEach(Mob::discard);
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
