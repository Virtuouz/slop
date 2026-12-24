package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Evoker;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The evoker's lesser abilities (#20). */
public final class EvokerAbilityGameTest implements FabricGameTest {
    // Not the default batch, where they would move other classes' tests about.
    private static final String BATCH = "evoker";
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int CROSS = START + 24;
    private static final int HALO = START + 20;
    private static final int VERDICT = START + 30;
    private static final int VERDICT_OVER = VERDICT + 60;
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;
    private static final double OTHER_DAMAGE_IRON = 1.15;
    private static final double OTHER_DAMAGE_DIAMOND = 1.4;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void fangCrossHits(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "fang_cross");
        helper.runAtTickTime(CROSS + 2, () -> scene.unhurt("the fangs have yet to close"));
        helper.runAtTickTime(
                CROSS + 25,
                () -> {
                    near(helper, 4 * OTHER_DAMAGE_IRON, scene.lost(), "damage");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void fangCrossIsSafeBetweenItsLines(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "fang_cross");
        helper.runAtTickTime(CROSS - 5, () -> scene.move(2.2, 2.2));
        helper.runAtTickTime(
                CROSS + 25,
                () -> {
                    scene.unhurt("between two lines");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsFangCross(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, "fang_cross");
        helper.runAtTickTime(CROSS - 5, scene.evoker::kill);
        helper.runAtTickTime(
                CROSS + 25,
                () -> {
                    scene.unhurt("a dead evoker calls no fangs");
                    scene.finish();
                });
    }

    /** Only the cross's fangs are weaker. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void itsOwnFangsAreUnchanged(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, null, keyword("fang_cross"));
        Vec3 at = scene.at(0, 3);
        helper.runAtTickTime(
                START,
                () ->
                        helper.getLevel()
                                .addFreshEntity(
                                        new EvokerFangs(
                                                helper.getLevel(),
                                                at.x,
                                                at.y,
                                                at.z,
                                                0,
                                                0,
                                                scene.evoker)));
        helper.runAtTickTime(
                START + 25,
                () -> {
                    near(helper, 6 * OTHER_DAMAGE_IRON, scene.lost(), "damage");
                    scene.finish();
                });
    }

    /** All four lines, on several players, and none between them. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "evoker_cross_players")
    public void fangCrossGoesFourWays(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 3, null, keyword("fang_cross"));
        scene.cow.discard();
        List<ServerPlayer> arms = new ArrayList<>();
        for (Vec3 at : List.of(scene.at(0, 3), scene.at(3, 0), scene.at(-3, 0), scene.at(0, -3))) {
            arms.add(ZombieAbilityGameTest.player(helper, at));
        }
        ServerPlayer between = ZombieAbilityGameTest.player(helper, scene.at(2.2, 2.2));
        helper.runAtTickTime(PLAYER_READY, () -> scene.use("fang_cross", arms.get(0)));
        helper.runAtTickTime(
                PLAYER_READY + 50,
                () -> {
                    for (ServerPlayer player : arms) {
                        near(
                                helper,
                                player.getMaxHealth() - 4 * OTHER_DAMAGE_IRON,
                                player.getHealth(),
                                "on a line at " + player.position());
                    }
                    near(helper, between.getMaxHealth(), between.getHealth(), "between");
                    ZombieAbilityGameTest.remove(helper, arms.toArray(ServerPlayer[]::new));
                    ZombieAbilityGameTest.remove(helper, between);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void rustedHaloThrowsBack(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "rusted_halo");
        helper.runAtTickTime(HALO - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                HALO + 8,
                () -> {
                    near(helper, 2 * OTHER_DAMAGE_IRON, scene.lost(), "damage");
                    double away = scene.cow.getZ() - scene.at(0, 2).z;
                    helper.assertTrue(away > 1, "thrown " + away);
                    scene.finish();
                });
    }

    /** Its reach is 3 from the edge of its body to the edge of the target's. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void rustedHaloCanBeWalkedOutOf(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "rusted_halo");
        double edges = (scene.evoker.getBbWidth() + scene.cow.getBbWidth()) / 2;
        helper.runAtTickTime(HALO - 8, () -> scene.move(0, edges + 3.2));
        helper.runAtTickTime(
                HALO + 8,
                () -> {
                    scene.unhurt("out of reach");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "evoker_halo_shield")
    public void aShieldStopsRustedHalo(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, null, keyword("rusted_halo"));
        scene.cow.discard();
        ServerPlayer player = ZombieAbilityGameTest.player(helper, scene.at(0, 2));
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, scene.evoker.getEyePosition());
                    player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                    player.startUsingItem(InteractionHand.OFF_HAND);
                    // Nobody ticks a test player, and a shield needs a moment.
                    for (int i = 0; i < 8; i++) {
                        player.doTick();
                    }
                    player.teleportTo(scene.at(0, 2).x, scene.at(0, 2).y, scene.at(0, 2).z);
                    player.lookAt(EntityAnchorArgument.Anchor.EYES, scene.evoker.getEyePosition());
                    helper.assertTrue(player.isBlocking(), "blocking");
                    scene.use("rusted_halo", player);
                });
        helper.runAtTickTime(
                PLAYER_READY + 26,
                () -> {
                    near(helper, player.getMaxHealth(), player.getHealth(), "behind the shield");
                    ZombieAbilityGameTest.remove(helper, player);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void dyingStopsRustedHalo(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, "rusted_halo");
        helper.runAtTickTime(HALO - 5, scene.evoker::kill);
        helper.runAtTickTime(
                HALO + 8,
                () -> {
                    scene.unhurt("a dead evoker throws nobody");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void bloodWardHoldsWhileItsVexLives(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 3, null, keyword("blood_ward"));
        Evoker evoker = scene.evoker;
        helper.runAtTickTime(
                START,
                () -> {
                    float full = damage(evoker, scene.cow, 10);
                    Vex stranger = spawn(helper, EntityType.VEX, Tier.NONE);
                    near(helper, full, damage(evoker, scene.cow, 10), "another's vex");
                    Vex vex = spawn(helper, EntityType.VEX, Tier.NONE);
                    vex.setOwner(evoker);
                    near(helper, full * 0.8, damage(evoker, scene.cow, 10), "warded");
                    vex.kill();
                    near(helper, full, damage(evoker, scene.cow, 10), "the vex is dead");
                    stranger.discard();
                    vex.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = BATCH)
    public void bloodWardIsMarkedForItsLook(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 3, null, keyword("blood_ward"));
        Evoker evoker = scene.evoker;
        Vex vex = spawn(helper, EntityType.VEX, Tier.NONE);
        vex.setOwner(evoker);
        // It looks for its vexes a few times a second.
        helper.runAtTickTime(
                START + 6,
                () -> {
                    helper.assertTrue(MobLooks.isMarked(evoker, "blood_ward"), "no threads");
                    vex.kill();
                });
        helper.runAtTickTime(
                START + 12,
                () -> {
                    helper.assertFalse(MobLooks.isMarked(evoker, "blood_ward"), "threads left");
                    vex.discard();
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void singleVerdictComesRound(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "single_verdict");
        helper.runAtTickTime(VERDICT + 3, () -> scene.unhurt("it starts to one side"));
        helper.runAtTickTime(
                VERDICT_OVER + 5,
                () -> {
                    near(helper, 4 * OTHER_DAMAGE_DIAMOND, scene.lost(), "one touch");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void singleVerdictHasNothingBehindIt(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "single_verdict");
        helper.runAtTickTime(VERDICT - 5, () -> scene.move(0, -4));
        helper.runAtTickTime(
                VERDICT_OVER + 5,
                () -> {
                    scene.unhurt("behind it");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "evoker_verdict_wall")
    public void coverStopsSingleVerdict(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "single_verdict");
        helper.runAtTickTime(START + 5, () -> scene.wall(3, Blocks.BEDROCK));
        helper.runAtTickTime(
                VERDICT_OVER + 5,
                () -> {
                    scene.unhurt("behind a wall");
                    scene.wall(3, Blocks.AIR);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = BATCH)
    public void dyingStopsSingleVerdict(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 5, "single_verdict");
        helper.runAtTickTime(VERDICT + 5, scene.evoker::kill);
        helper.runAtTickTime(
                VERDICT_OVER + 5,
                () -> {
                    scene.unhurt("the beam died with it");
                    scene.finish();
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    private static float damage(Mob mob, Mob from, float amount) {
        mob.setHealth(mob.getMaxHealth());
        mob.invulnerableTime = 0;
        mob.hurt(mob.damageSources().mobAttack(from), amount);
        return mob.getMaxHealth() - mob.getHealth();
    }

    private record Scene(
            GameTestHelper helper, Evoker evoker, Mob cow, BlockPos start, float full) {
        // Above the walls the game puts around a test.
        private static final int HEIGHT = 20;

        /**
         * @param ahead how far in front of the evoker the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper, Tier tier, int ahead, String move, Keyword... keywords) {
            floor(helper, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Evoker evoker = spawn(helper, EntityType.EVOKER, tier, keywords);
            BlockPos start = new BlockPos(4, HEIGHT + 1, 4);
            evoker.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            evoker.setOnGround(true);
            evoker.removeAllGoals(goal -> true);
            // Abilities stop for a mob without it, so it has to be on.
            evoker.setNoAi(false);
            // Only the tests decide when it uses one: it would go for a test player by itself.
            for (Keyword keyword : keywords) {
                Cooldowns.start(evoker, "move." + keyword.id(), 1_000_000);
            }
            Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
            cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start.south(ahead))));
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            // It can be pushed.
            cow.removeAllGoals(goal -> true);
            cow.setNoAi(false);
            Scene scene = new Scene(helper, evoker, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(START, () -> scene.use(move, cow));
            }
            return scene;
        }

        void use(String move, LivingEntity target) {
            evoker.setTarget(null);
            evoker.setTarget(target);
            helper.assertTrue(Behaviors.startMove(evoker, move), "starts " + move);
        }

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        /** Puts the cow this far to the side of the evoker's start and in front of it. */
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
            same(helper, true, cow.isAlive(), "the cow");
        }

        void finish() {
            AABB around = new AABB(at(0, 0), at(0, 0)).inflate(12);
            helper.getLevel()
                    .getEntitiesOfClass(EvokerFangs.class, around)
                    .forEach(EvokerFangs::discard);
            evoker.discard();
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
