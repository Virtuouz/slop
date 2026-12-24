package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The creeper's lesser abilities (#14). */
public final class CreeperAbilityGameTest implements FabricGameTest {
    // A move used at this tick strikes a wind-up later.
    private static final int START = 2;
    private static final int SPIT = START + 20;
    private static final int LEAP = START + 30;
    private static final int STAMP = START + 30;
    private static final int FUSE = 30;
    private static final int BURNT_OUT = 80;
    // Blasts happen high up, where they reach no other test.
    private static final int HIGH = 40;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void cinderSpitLandsAndLeavesAPool(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, 7, "cinder_spit");
        float[] health = {0};
        helper.runAtTickTime(SPIT - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                SPIT + 30,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "the glob landed on it");
                    helper.assertTrue(scene.cow.isOnFire(), "set on fire");
                });
        // It burns for three seconds from when it lands, about 24 ticks after the strike.
        helper.runAtTickTime(SPIT + 95, () -> scene.cow.clearFire());
        helper.runAtTickTime(SPIT + 96, () -> health[0] = scene.cow.getHealth());
        helper.runAtTickTime(
                SPIT + 130,
                () -> {
                    near(helper, health[0], scene.cow.getHealth(), "the pool is gone");
                    scene.finish();
                });
    }

    /**
     * The balance test can't see burning, and its player is knocked out of the pool. Here one in
     * full iron stays in it, and burns.
     */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "creeper_spit_player")
    public void cinderSpitStaysWithinTheIronLimit(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, 7, null, keyword("cinder_spit"));
        // Or it finds the player and spits by itself first, which may land late enough to count.
        scene.creeper.setNoAi(true);
        scene.cow.discard();
        ServerPlayer player = player(helper, scene.at(0, 7));
        List<Item> iron =
                List.of(
                        Items.IRON_BOOTS,
                        Items.IRON_LEGGINGS,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_HELMET);
        for (int i = 0; i < iron.size(); i++) {
            player.getInventory().armor.set(i, new ItemStack(iron.get(i)));
        }
        Vec3 stand = player.position();
        float[] lost = {0};
        helper.onEachTick(() -> {
            // Nothing else ticks a test player: this burns it and counts down its safety.
            player.doTick();
            player.setPos(stand);
            player.setDeltaMovement(Vec3.ZERO);
            if (helper.getTick() > 65) {
                lost[0] += player.getMaxHealth() - player.getHealth();
            }
            player.setHealth(player.getMaxHealth());
        });
        helper.runAtTickTime(
                65,
                () -> {
                    scene.creeper.setNoAi(false);
                    scene.creeper.setTarget(player);
                    helper.assertTrue(Behaviors.startMove(scene.creeper, "cinder_spit"), "starts");
                });
        helper.runAtTickTime(
                200,
                () -> {
                    // More than the glob alone, so the pool was felt, and at most a quarter.
                    helper.assertTrue(lost[0] > 3 && lost[0] <= 5, "lost " + lost[0]);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void cinderSpitCanBeSidestepped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, 7, "cinder_spit");
        // After the mark has stopped following.
        helper.runAtTickTime(SPIT - 6, () -> scene.move(2.5, 7));
        helper.runAtTickTime(
                SPIT + 60,
                () -> {
                    scene.unhurt("beside the mark");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingStopsCinderSpit(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, 7, "cinder_spit");
        helper.runAtTickTime(SPIT - 5, scene.creeper::kill);
        helper.runAtTickTime(
                SPIT + 60,
                () -> {
                    scene.unhurt("a dead creeper spits nothing");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void itChoosesToSpitByItself(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, 2, 7, null, keyword("cinder_spit"));
        helper.runAtTickTime(START, () -> scene.creeper.setTarget(scene.cow));
        helper.runAtTickTime(
                START + 3,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(scene.creeper), "not spitting");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "creeper_dash_hit")
    public void cinderDashLandsThenLightsItsFuse(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, HIGH, 6, "cinder_dash");
        helper.runAtTickTime(
                LEAP - 2,
                () -> {
                    scene.unhurt("no damage before the leap");
                    same(helper, -1, scene.creeper.getSwellDir(), "fuse before the leap");
                });
        helper.runAtTickTime(
                LEAP + 16,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "hit where it landed");
                    same(helper, 1, scene.creeper.getSwellDir(), "fuse after landing");
                });
        helper.runAtTickTime(
                LEAP + 16 + FUSE,
                () -> {
                    helper.assertFalse(scene.creeper.isAlive(), "the fuse never ran out");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "creeper_dash_miss")
    public void cinderDashAndItsFuseCanBeEscaped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, HIGH, 6, "cinder_dash");
        helper.runAtTickTime(LEAP - 5, () -> scene.move(3, 6));
        // Out of the fuse's reach once it has landed.
        helper.runAtTickTime(LEAP + 14, () -> scene.move(0, 16));
        helper.runAtTickTime(
                LEAP + 70,
                () -> {
                    scene.unhurt("never where it was");
                    helper.assertTrue(scene.creeper.isAlive(), "it blew up all the same");
                    same(helper, -1, scene.creeper.getSwellDir(), "the fuse went out");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "creeper_dash_death")
    public void dyingStopsCinderDash(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.IRON, HIGH, 6, "cinder_dash");
        helper.runAtTickTime(LEAP - 5, scene.creeper::kill);
        helper.runAtTickTime(
                LEAP + 30,
                () -> {
                    scene.unhurt("a dead creeper leaps nowhere");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void lesserFissureErupts(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 2, 5, "lesser_fissure");
        // It can be thrown.
        scene.cow.setNoAi(false);
        scene.cow.removeAllGoals(goal -> true);
        double floor = scene.cow.getY();
        double[] top = {floor};
        helper.onEachTick(() -> top[0] = Math.max(top[0], scene.cow.getY()));
        helper.runAtTickTime(STAMP - 2, () -> scene.unhurt("no damage before the strike"));
        helper.runAtTickTime(
                STAMP + 30,
                () -> {
                    // 6 damage with the tier's bonus, once.
                    near(helper, 6 * 1.4, scene.lost(), "damage");
                    helper.assertTrue(top[0] > floor + 0.5, "not thrown up");
                    scene.finish();
                });
    }

    /** One crack: beside it is safe, also where the boss's forks would run. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void lesserFissureCanBeSidestepped(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 2, 5, "lesser_fissure");
        helper.runAtTickTime(STAMP - 6, () -> scene.move(2.25, 3.9));
        helper.runAtTickTime(
                STAMP + 30,
                () -> {
                    scene.unhurt("beside the crack");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingStopsLesserFissure(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 2, 5, "lesser_fissure");
        helper.runAtTickTime(STAMP - 5, scene.creeper::kill);
        helper.runAtTickTime(
                STAMP + 30,
                () -> {
                    scene.unhurt("a dead creeper cracks nothing");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "creeper_fissure_end")
    public void lesserFissureIsEightBlocksLong(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, HIGH, 8, "lesser_fissure");
        Mob far = scene.cow(10);
        helper.runAtTickTime(
                STAMP + 30,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "at its end");
                    near(helper, far.getMaxHealth(), far.getHealth(), "beyond its end");
                    far.discard();
                    scene.finish();
                });
    }

    /** New players can't be hurt for 60 ticks, so this one starts late. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "creeper_fissure_players")
    public void lesserFissureReachesEveryPlayer(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.DIAMOND, 2, 6, null, keyword("lesser_fissure"));
        ServerPlayer first = player(helper, scene.at(0, 3));
        ServerPlayer second = player(helper, scene.at(0, 6));
        scene.cow.discard();
        helper.runAtTickTime(
                65,
                () -> {
                    scene.creeper.setTarget(second);
                    helper.assertTrue(
                            Behaviors.startMove(scene.creeper, "lesser_fissure"), "starts");
                });
        helper.runAtTickTime(
                65 + 50,
                () -> {
                    helper.assertTrue(first.getHealth() < first.getMaxHealth(), "the first");
                    helper.assertTrue(second.getHealth() < second.getMaxHealth(), "the second");
                    for (ServerPlayer player : List.of(first, second)) {
                        helper.getLevel().getServer().getPlayerList().remove(player);
                    }
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 250, batch = "creeper_fuse_flint")
    public void secondFuseSurvivesFlintAndSteelOnce(GameTestHelper helper) {
        Scene scene = secondFuse(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT_AND_STEEL));
        Creeper creeper = scene.creeper;
        Runnable light = () -> creeper.interact(player, InteractionHand.MAIN_HAND);
        helper.runAtTickTime(START, light);
        int blast = START + FUSE;
        helper.runAtTickTime(
                blast - 4,
                () -> {
                    near(helper, 10, damageFrom(helper, creeper, 10), "not burnt out yet");
                    scene.unhurt("no blast yet");
                });
        helper.runAtTickTime(
                blast + 5,
                () -> {
                    helper.assertTrue(creeper.isAlive(), "died in its first blast");
                    helper.assertTrue(scene.lost() > 0, "there was no blast");
                    near(helper, creeper.getMaxHealth() * 0.3, creeper.getHealth(), "health left");
                    near(helper, 15, damageFrom(helper, creeper, 10), "burnt out");
                    helper.assertTrue(MobLooks.isMarked(creeper, "burnt_out"), "not shown");
                    helper.assertTrue(
                            MobLooks.isMarked(creeper, "second_fuse_used"), "core still whole");
                    helper.assertTrue(Behaviors.isImmobile(creeper), "not standing still");
                    helper.assertFalse(creeper.isIgnited(), "still lit");
                    light.run();
                });
        helper.runAtTickTime(
                blast + BURNT_OUT - 5,
                () -> {
                    helper.assertTrue(creeper.isAlive(), "relit while burnt out");
                    helper.assertTrue(Behaviors.isImmobile(creeper), "up too early");
                });
        helper.runAtTickTime(
                blast + BURNT_OUT + 5,
                () -> {
                    helper.assertFalse(MobLooks.isMarked(creeper, "burnt_out"), "still shown");
                    near(helper, 10, damageFrom(helper, creeper, 10), "no longer burnt out");
                    helper.assertFalse(Behaviors.isImmobile(creeper), "still standing");
                    // The mark is saved, so a reload doesn't give it another.
                    CompoundTag saved = creeper.saveWithoutId(new CompoundTag());
                    creeper.load(saved);
                    // Marks aren't saved: forget it as a reload would.
                    MobLooks.mark(creeper, "second_fuse_used", false);
                    light.run();
                });
        helper.runAtTickTime(
                blast + BURNT_OUT + 7,
                () ->
                        helper.assertTrue(
                                MobLooks.isMarked(creeper, "second_fuse_used"),
                                "the spent core is not shown"));
        helper.runAtTickTime(
                blast + BURNT_OUT + FUSE + 12,
                () -> {
                    helper.assertFalse(creeper.isAlive(), "survived a second blast");
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "creeper_fuse_charged")
    public void secondFuseSurvivesAChargedBlast(GameTestHelper helper) {
        Scene scene = secondFuse(helper);
        CompoundTag tag = scene.creeper.saveWithoutId(new CompoundTag());
        tag.putBoolean("powered", true);
        scene.creeper.load(tag);
        // Seven blocks away: only a charged blast, twice as large, reaches that far.
        scene.move(0, 7);
        helper.runAtTickTime(START, scene.creeper::ignite);
        helper.runAtTickTime(
                START + FUSE + 5,
                () -> {
                    helper.assertTrue(scene.creeper.isAlive(), "died in its first blast");
                    helper.assertTrue(scene.creeper.isPowered(), "lost its charge");
                    helper.assertTrue(scene.lost() > 0, "the blast was not a charged one");
                    scene.finish();
                });
    }

    /** Unstable shortens the fuse, and Miasma leaves its cloud after the first blast too. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = "creeper_fuse_keywords")
    public void secondFuseKeepsTheBlastKeywords(GameTestHelper helper) {
        Scene scene = secondFuse(helper, Keywords.UNSTABLE, Keywords.MIASMA);
        helper.runAtTickTime(START, scene.creeper::ignite);
        // An Unstable fuse is 18 ticks, not 30.
        helper.runAtTickTime(START + 14, () -> scene.unhurt("too early"));
        helper.runAtTickTime(
                START + 22,
                () -> {
                    helper.assertTrue(scene.lost() > 0, "the short fuse did not run out");
                    helper.assertTrue(scene.creeper.isAlive(), "died in its first blast");
                    AABB around = scene.creeper.getBoundingBox().inflate(1);
                    helper.assertFalse(
                            helper.getLevel()
                                    .getEntitiesOfClass(AreaEffectCloud.class, around)
                                    .isEmpty(),
                            "no cloud");
                });
        helper.runAtTickTime(
                START + 60,
                () -> {
                    helper.assertFalse(
                            scene.creeper.hasEffect(MobEffects.POISON), "poisoned itself");
                    helper.getLevel()
                            .getEntitiesOfClass(
                                    AreaEffectCloud.class,
                                    scene.creeper.getBoundingBox().inflate(4))
                            .forEach(AreaEffectCloud::discard);
                    scene.finish();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100, batch = "creeper_fuse_vanilla")
    public void vanillaCreepersStillDieInTheirBlast(GameTestHelper helper) {
        Scene scene = Scene.of(helper, Tier.NONE, HIGH, 2, null);
        helper.runAtTickTime(START, scene.creeper::ignite);
        helper.runAtTickTime(
                START + FUSE + 5,
                () -> {
                    helper.assertFalse(scene.creeper.isAlive(), "still alive");
                    scene.finish();
                });
    }

    private static Keyword keyword(String id) {
        return Keywords.get(id).orElseThrow();
    }

    private static Scene secondFuse(GameTestHelper helper, Keyword... others) {
        List<Keyword> keywords = new ArrayList<>(Arrays.asList(others));
        keywords.add(keyword("second_fuse"));
        return Scene.of(helper, Tier.DIAMOND, HIGH, 2, null, keywords.toArray(Keyword[]::new));
    }

    /** Health lost to magic, which armor doesn't stop. */
    private static float damageFrom(GameTestHelper helper, Mob mob, float amount) {
        mob.invulnerableTime = 0;
        float before = mob.getHealth();
        mob.hurt(helper.getLevel().damageSources().magic(), amount);
        float lost = before - mob.getHealth();
        mob.setHealth(before);
        return lost;
    }

    private static ServerPlayer player(GameTestHelper helper, Vec3 at) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "creeper-test"),
                        false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(),
                        level,
                        cookie.gameProfile(),
                        cookie.clientInformation()) {
                    @Override
                    public boolean isSpectator() {
                        return false;
                    }

                    @Override
                    public boolean isCreative() {
                        return false;
                    }
                };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        return player;
    }

    /**
     * A creeper at one end of a strip of bedrock and a sturdy cow in front of it. It can walk and
     * leap, but has no goals of its own except the one that lights its fuse.
     */
    private record Scene(
            GameTestHelper helper, Creeper creeper, Mob cow, BlockPos start, float full) {
        /**
         * @param ahead how far in front of the creeper the cow stands
         * @param move an ability to use at {@link #START}, at the cow, or null
         */
        static Scene of(
                GameTestHelper helper,
                Tier tier,
                int height,
                int ahead,
                String move,
                Keyword... keywords) {
            floor(helper, height, true);
            if (move != null && keywords.length == 0) {
                keywords = new Keyword[] {keyword(move)};
            }
            Creeper creeper = spawn(helper, EntityType.CREEPER, tier, keywords);
            BlockPos start = new BlockPos(4, height + 1, 0);
            creeper.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(start)));
            creeper.setOnGround(true);
            creeper.removeAllGoals(goal -> !goal.getClass().getSimpleName().equals("SwellGoal"));
            creeper.setNoAi(false);
            Mob cow = cow(helper, start.south(ahead));
            Scene scene = new Scene(helper, creeper, cow, start, cow.getHealth());
            if (move != null) {
                helper.runAtTickTime(
                        START,
                        () -> {
                            creeper.setTarget(cow);
                            Behaviors.startMove(creeper, move);
                            helper.assertTrue(Behaviors.isAttacking(creeper), "starts " + move);
                        });
            }
            return scene;
        }

        private static Mob cow(GameTestHelper helper, BlockPos pos) {
            Mob cow = spawn(helper, EntityType.COW, Tier.NONE);
            cow.moveTo(Vec3.atBottomCenterOf(helper.absolutePos(pos)));
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(400);
            cow.setHealth(400);
            return cow;
        }

        Mob cow(int ahead) {
            return cow(helper, start.south(ahead));
        }

        Vec3 at(double side, double ahead) {
            return Vec3.atBottomCenterOf(helper.absolutePos(start)).add(side, 0, ahead);
        }

        /** Puts the cow this far to the side of the creeper's start and in front of it. */
        void move(double side, double ahead) {
            Vec3 to = at(side, ahead);
            cow.teleportTo(to.x, to.y, to.z);
        }

        float lost() {
            return full - cow.getHealth();
        }

        void unhurt(String what) {
            near(helper, full, cow.getHealth(), what);
        }

        void finish() {
            creeper.discard();
            cow.discard();
            floor(helper, start.getY() - 1, false);
            helper.succeed();
        }

        private static void floor(GameTestHelper helper, int height, boolean there) {
            for (int x = 0; x < 9; x++) {
                for (int z = -1; z < 18; z++) {
                    BlockPos pos = new BlockPos(x, height, z);
                    ChunkPos chunk = new ChunkPos(helper.absolutePos(pos));
                    helper.getLevel().setChunkForced(chunk.x, chunk.z, true);
                    helper.setBlock(pos, there ? Blocks.BEDROCK : Blocks.AIR);
                }
            }
        }
    }
}
