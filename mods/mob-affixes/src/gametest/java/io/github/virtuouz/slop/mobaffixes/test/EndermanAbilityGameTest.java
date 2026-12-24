package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.player;
import static io.github.virtuouz.slop.mobaffixes.test.ZombieAbilityGameTest.remove;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** The enderman's lesser abilities (#18). */
public final class EndermanAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "enderman";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int STEP = START + 30;
    private static final int ORB = START + 20;
    private static final int GLANCE = START + 30;
    private static final int PULL = START + 30;
    // With the tier's bonus.
    private static final double GLANCE_HIT = 3 * 1.4;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void riftStepStrikesFromBehind(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 4, "rift_step");
        scene.look(180);
        helper.runAtTickTime(STEP - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                STEP + 3,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit");
                    helper.assertTrue(
                            scene.mob.getZ() > scene.cow.getZ() + 1, "not behind its target");
                    helper.assertFalse(scene.cow.hasEffect(MobEffects.BLINDNESS), "blinded");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void riftStepCanBeWalkedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 4, "rift_step");
        scene.look(180);
        // After the mark has stopped following.
        helper.runAtTickTime(STEP - 10, () -> scene.move(2.5, 4));
        helper.runAtTickTime(
                STEP + 5,
                () -> {
                    scene.unhurt("out of the mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsRiftStep(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 4, "rift_step");
        scene.look(180);
        helper.runAtTickTime(STEP - 5, scene.mob::kill);
        helper.runAtTickTime(
                STEP + 10,
                () -> {
                    scene.unhurt("a dead enderman steps nowhere");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void strayOrbHitsAndFloatsNobody(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 7, "stray_orb");
        helper.runAtTickTime(ORB - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                ORB + 60,
                () -> {
                    near(helper, 4 * 1.15, scene.lost(), "damage, with the tier's bonus");
                    helper.assertFalse(scene.cow.hasEffect(MobEffects.LEVITATION), "levitating");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "enderman_orb_wall")
    public void aWallStopsTheStrayOrb(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 7, "stray_orb");
        helper.runAtTickTime(ORB + 2, () -> scene.wall(4, Blocks.BEDROCK));
        helper.runAtTickTime(
                ORB + 80,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(4, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void aShieldStopsTheStrayOrb(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 7, null, keyword("stray_orb"));
        Mob husk = spawn(helper, EntityType.HUSK, Tier.NONE);
        husk.moveTo(scene.at(0, 7));
        husk.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        husk.startUsingItem(InteractionHand.OFF_HAND);
        scene.cow.discard();
        float health = husk.getHealth();
        helper.onEachTick(() -> {
            husk.setYRot(180);
            husk.setYHeadRot(180);
            husk.setYBodyRot(180);
        });
        helper.runAtTickTime(10, () -> scene.use("stray_orb", husk));
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertTrue(husk.isBlocking(), "holding its shield up");
                    near(helper, health, husk.getHealth(), "behind a shield");
                    husk.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingTakesTheStrayOrbWithIt(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 7, "stray_orb");
        helper.runAtTickTime(ORB + 5, scene.mob::kill);
        helper.runAtTickTime(
                ORB + 60,
                () -> {
                    scene.unhurt("its orb went with it");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void glanceBurnsTwiceThoseWhoLook(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "glance");
        scene.look(180);
        helper.runAtTickTime(GLANCE - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                GLANCE + 30,
                () -> {
                    near(helper, 2 * GLANCE_HIT, scene.lost(), "damage");
                    helper.assertFalse(scene.cow.hasEffect(MobEffects.DARKNESS), "darkness");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void lookingAwayEscapesTheGlance(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "glance");
        scene.look(0);
        helper.runAtTickTime(
                GLANCE + 30,
                () -> {
                    scene.unhurt("looking away");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsTheGlance(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, "glance");
        scene.look(180);
        helper.runAtTickTime(GLANCE + 3, scene.mob::kill);
        helper.runAtTickTime(
                GLANCE + 30,
                () -> {
                    near(helper, GLANCE_HIT, scene.lost(), "only the hit before it died");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "enderman_glance_players")
    public void glanceReachesEveryPlayerWhoLooks(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 6, null, keyword("glance"));
        scene.cow.discard();
        ServerPlayer first = player(helper, scene.at(-1, 6));
        ServerPlayer second = player(helper, scene.at(1, 6));
        ServerPlayer away = player(helper, scene.at(0, 8));
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    face(first, 180);
                    face(second, 180);
                    face(away, 0);
                    scene.use("glance", first);
                });
        helper.runAtTickTime(
                PLAYER_READY + 45,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(second.getHealth() < second.getMaxHealth(), "the second");
                    near(helper, away.getMaxHealth(), away.getHealth(), "who looks away");
                    remove(helper, first, second, away);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void undertowDragsWithoutHurting(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "undertow");
        helper.runAtTickTime(
                PULL - 2,
                () -> helper.assertTrue(scene.aside() < 0.2, "dragged before the strike"));
        helper.runAtTickTime(
                PULL + 40,
                () -> {
                    helper.assertTrue(scene.aside() > 1.5, "only dragged " + scene.aside());
                    scene.unhurt("it does no damage");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void undertowDoesNotReachFar(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "undertow");
        // After the hole has been placed, more than five blocks from either side of it.
        helper.runAtTickTime(PULL - 5, () -> scene.move(0, -1));
        helper.runAtTickTime(
                PULL + 40,
                () -> {
                    helper.assertTrue(scene.aside() < 0.2, "dragged " + scene.aside());
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsTheUndertow(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "undertow");
        helper.runAtTickTime(PULL - 5, scene.mob::kill);
        helper.runAtTickTime(
                PULL + 40,
                () -> {
                    helper.assertTrue(scene.aside() < 0.2, "dragged " + scene.aside());
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "enderman_neutral")
    public void anUnprovokedEndermanUsesNothing(GameTestHelper helper) {
        Scene scene =
                Scene.of(helper, Tier.DIAMOND, 6, null, keyword("glance"), keyword("undertow"));
        scene.cow.discard();
        ServerPlayer player = player(helper, scene.at(0, 6));
        scene.mob.setNoAi(false);
        ((EnderMan) scene.mob).setCarriedBlock(Blocks.DIRT.defaultBlockState());
        helper.onEachTick(() -> {
            // Or it would be provoked the vanilla way.
            face(player, 0);
            helper.assertFalse(Behaviors.isAttacking(scene.mob), "used an ability");
        });
        helper.runAtTickTime(
                200,
                () -> {
                    helper.assertTrue(scene.mob.getTarget() == null, "has a target");
                    remove(helper, player);
                    scene.finish();
                });
    }

    private static void face(LivingEntity entity, float yaw) {
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
        entity.setYBodyRot(yaw);
        entity.setXRot(0);
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    /**
     * An enderman on a floor of its own, facing a sturdy cow. It has no goals of its own, and no AI
     * unless a test gives it back.
     */
    private record Scene(GameTestHelper helper, Mob mob, Mob cow, BlockPos start, float full) {
        // Above the walls the game puts around a test.
        private static final int HEIGHT = 20;

        /**
         * @param ahead how far in front of the enderman the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper, Tier tier, int ahead, String move, Keyword... keywords) {
            floor(helper, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Mob mob = spawn(helper, EntityType.ENDERMAN, tier, keywords);
            BlockPos start = new BlockPos(4, HEIGHT + 1, 2);
            mob.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            mob.setOnGround(true);
            mob.removeAllGoals(goal -> true);
            Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
            cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start.south(ahead))));
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            // It can be dragged.
            cow.removeAllGoals(goal -> true);
            cow.setNoAi(false);
            Scene scene = new Scene(helper, mob, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(START, () -> scene.use(move, cow));
            }
            return scene;
        }

        void use(String move, LivingEntity target) {
            mob.setTarget(null);
            mob.setTarget(target);
            helper.assertTrue(Behaviors.startMove(mob, move), "starts " + move);
        }

        /** Turns the cow. 180 faces the enderman, 0 faces away. */
        void look(float yaw) {
            face(cow, yaw);
        }

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        void move(double side, double ahead) {
            Vec3 to = at(side, ahead);
            cow.teleportTo(to.x, to.y, to.z);
        }

        /** How far the cow is from the line it started on. */
        double aside() {
            return Math.abs(cow.getX() - at(0, 0).x);
        }

        void wall(int ahead, Block block) {
            for (int x = -4; x <= 4; x++) {
                for (int y = 0; y < 4; y++) {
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
            mob.discard();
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
