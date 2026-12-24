package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Steering;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.behavior.TestExposure;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** The weak state of the evoker boss. */
public final class BloodPriceGameTest implements FabricGameTest {
    // Each test has its own height, so that none reaches into another.
    private static final String BATCH = "blood_price";
    // The state takes nobody in its first 50 ticks, then one a second.
    private static final int FIRST = 50;

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void startsByItselfAfterFiveMoves(GameTestHelper helper) {
        Stage stage = new Stage(helper, 180);
        TestExposure.movesDone(stage.boss, 5);
        helper.runAtTickTime(
                5,
                () -> {
                    helper.assertTrue(Behaviors.isExposed(stage.boss), "it began");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void hasNoWardAndTakesMore(GameTestHelper helper) {
        Stage stage = new Stage(helper, 188);
        float usual = stage.hit(10);
        stage.follower(EntityType.VINDICATOR, 0, 12).setNoAi(true);
        float[] warded = {0};
        helper.runAtTickTime(
                15,
                () -> {
                    warded[0] = stage.hit(10);
                    helper.assertTrue(warded[0] < usual, "warded while a follower lives");
                    stage.begin();
                });
        helper.runAtTickTime(
                30,
                () -> {
                    helper.assertTrue(
                            !stage.boss.hasEffect(MobEffects.DAMAGE_RESISTANCE), "no ward");
                    near(helper, usual * 1.6, stage.hit(10), "x1.6");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void eachSacrificeHealsAndShortens(GameTestHelper helper) {
        Stage stage = new Stage(helper, 196);
        stage.boss.setHealth(stage.boss.getMaxHealth() / 2);
        float health = stage.boss.getHealth();
        float share = stage.boss.getMaxHealth() * 0.04F;
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 1, 0);
        Mob vex = stage.follower(EntityType.VEX, -1, 0);
        vindicator.setNoAi(true);
        vex.setNoAi(true);
        stage.begin();
        stage.bringBack(20, vindicator, vex);
        helper.runAtTickTime(
                FIRST - 5,
                () -> {
                    same(helper, 2, stage.followers(), "none taken at once");
                    near(helper, health, stage.boss.getHealth(), "nor any blood with them near");
                });
        helper.runAtTickTime(
                FIRST + 5,
                () -> {
                    same(helper, 1, stage.followers(), "one at a time");
                    near(helper, health + share, stage.boss.getHealth(), "healed by one");
                });
        helper.runAtTickTime(
                FIRST + 25,
                () -> {
                    same(helper, 0, stage.followers(), "both");
                    stage.nothingDropped();
                });
        // Nine seconds less twice one and a half.
        helper.runAtTickTime(
                110, () -> helper.assertTrue(Behaviors.isExposed(stage.boss), "not over yet"));
        helper.runAtTickTime(
                130,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(stage.boss), "over three seconds soon");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 500)
    public void healingEndsAtAQuarterForAsLongAsHeLives(GameTestHelper helper) {
        Stage stage = new Stage(helper, 204);
        float max = stage.boss.getMaxHealth();
        stage.boss.setHealth(max / 2);
        // One who never arrives, so that he loses no blood of his own.
        stage.follower(EntityType.VINDICATOR, 0, 12).setNoAi(true);
        // Three states of three sacrifices: nine in all, where seven reach the limit.
        for (int i = 0; i < 3; i++) {
            int round = i;
            helper.runAtTickTime(
                    1 + round * 130,
                    () -> {
                        List<Mob> near = new ArrayList<>();
                        for (int x = -1; x <= 1; x++) {
                            near.add(stage.follower(EntityType.VINDICATOR, x, 0));
                        }
                        near.forEach(mob -> mob.setNoAi(true));
                        stage.begin();
                        stage.bringBack(16 + round * 130, near.toArray(Mob[]::new));
                    });
        }
        helper.runAtTickTime(
                390,
                () -> {
                    same(helper, 1, stage.followers(), "all taken but the far one");
                    near(helper, max * 0.75, stage.boss.getHealth(), "a quarter and no more");
                    String saved = stage.boss.saveWithoutId(new CompoundTag()).toString();
                    helper.assertTrue(saved.contains("archsummoner_paid"), "kept with him");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 260)
    public void withNobodyLeftItTakesHisOwnBlood(GameTestHelper helper) {
        Stage stage = new Stage(helper, 212);
        float max = stage.boss.getMaxHealth();
        stage.begin();
        helper.runAtTickTime(30, () -> near(helper, max * 0.99, stage.boss.getHealth(), "one"));
        helper.runAtTickTime(
                200,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(stage.boss), "over");
                    near(helper, max * 0.91, stage.boss.getHealth(), "nine seconds of it");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 260)
    public void hisOwnBloodNeverKillsHim(GameTestHelper helper) {
        Stage stage = new Stage(helper, 220);
        stage.boss.setHealth(5);
        stage.begin();
        helper.runAtTickTime(
                200,
                () -> {
                    helper.assertTrue(stage.boss.isAlive(), "alive");
                    near(helper, 1, stage.boss.getHealth(), "stops at one");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 260)
    public void oneThatCannotReachHimHoldsUpNothingAndFightsOn(GameTestHelper helper) {
        Stage stage = new Stage(helper, 228);
        float max = stage.boss.getMaxHealth();
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 0, 12);
        stage.cage(12, Blocks.GLASS);
        stage.begin();
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(Steering.isHeld(vindicator), "called");
                    helper.assertTrue(vindicator.getTarget() == null, "fights nobody");
                });
        helper.runAtTickTime(
                190,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(stage.boss), "over on time");
                    near(helper, max, stage.boss.getHealth(), "nothing taken while it lives");
                    helper.assertTrue(!Steering.isHeld(vindicator), "let go");
                    same(helper, stage.cow, vindicator.getTarget(), "back to the fight");
                    stage.cage(12, Blocks.AIR);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 200)
    public void vindicatorsAndVexesStopFightingAndWalkToHim(GameTestHelper helper) {
        Stage stage = new Stage(helper, 236);
        stage.boss.setHealth(stage.boss.getMaxHealth() / 2);
        // Far enough that they must travel. The cow is right beside them.
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 0, 9);
        Mob vex = stage.follower(EntityType.VEX, 1, 9);
        stage.moveCow(0, 11);
        stage.begin();
        boolean[] turnedOnSomeone = {false};
        helper.onEachTick(() -> {
            if (helper.getTick() > 2 && Behaviors.isExposed(stage.boss)) {
                turnedOnSomeone[0] |= vindicator.isAlive() && vindicator.getTarget() != null;
                turnedOnSomeone[0] |= vex.isAlive() && vex.getTarget() != null;
            }
        });
        helper.runAtTickTime(
                170,
                () -> {
                    helper.assertTrue(vindicator.isRemoved(), "the vindicator reached him");
                    helper.assertTrue(vex.isRemoved(), "the vex reached him");
                    helper.assertTrue(!turnedOnSomeone[0], "neither fought");
                    stage.nothingDropped();
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void theChainsThrowThoseNearHimAway(GameTestHelper helper) {
        Stage stage = new Stage(helper, 268);
        float max = stage.boss.getMaxHealth();
        Mob left = stage.follower(EntityType.VINDICATOR, -1, 0);
        Mob behind = stage.follower(EntityType.VINDICATOR, 0, 1);
        Mob vex = stage.follower(EntityType.VEX, 1, 0);
        List<Mob> all = List.of(left, behind, vex);
        all.forEach(mob -> mob.setNoAi(true));
        stage.begin();
        helper.runAtTickTime(
                22,
                () ->
                        all.forEach(mob ->
                                helper.assertTrue(
                                        mob.distanceTo(stage.boss) >= 6,
                                        "thrown far, not " + mob.distanceTo(stage.boss))));
        helper.runAtTickTime(
                FIRST - 3,
                () -> {
                    same(helper, 3, stage.followers(), "none sacrificed");
                    near(
                            helper,
                            max,
                            stage.boss.getHealth(),
                            "no healing, and no blood of his own");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void wallsAndDeepDropsStopTheThrow(GameTestHelper helper) {
        Stage stage = new Stage(helper, 276);
        // A wall three blocks to one side of him, and no floor four blocks to the other.
        for (int z = 6; z <= 12; z++) {
            for (int y = 1; y <= 4; y++) {
                stage.set(1, y, z, Blocks.STONE);
            }
        }
        for (int x = 8; x <= 12; x++) {
            for (int z = 6; z <= 12; z++) {
                stage.set(x, 0, z, Blocks.AIR);
            }
        }
        Mob atWall = stage.follower(EntityType.VINDICATOR, -1, 0);
        Mob atDrop = stage.follower(EntityType.VINDICATOR, 1, 0);
        Mob vex = stage.follower(EntityType.VEX, -1, 0.5);
        List.of(atWall, atDrop, vex).forEach(mob -> mob.setNoAi(true));
        stage.begin();
        helper.runAtTickTime(
                22,
                () -> {
                    double x = stage.boss.getX();
                    for (Mob mob : List.of(atWall, vex)) {
                        // The wall is 2.5 away, less half its own width.
                        helper.assertTrue(x - mob.getX() > 1.9, "thrown to the wall");
                        helper.assertTrue(x - mob.getX() < 2.6, "not into it");
                        helper.assertTrue(helper.getLevel().noCollision(mob), "stuck");
                    }
                    helper.assertTrue(atDrop.getX() - x > 3, "thrown to the edge");
                    near(helper, stage.boss.getY(), atDrop.getY(), "still on the floor");
                    for (int z = 6; z <= 12; z++) {
                        for (int y = 1; y <= 4; y++) {
                            stage.set(1, y, z, Blocks.AIR);
                        }
                    }
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void killedFollowersGiveNothing(GameTestHelper helper) {
        Stage stage = new Stage(helper, 244);
        float max = stage.boss.getMaxHealth();
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 1, 0);
        vindicator.setNoAi(true);
        stage.begin();
        helper.runAtTickTime(
                10, () -> vindicator.hurt(helper.getLevel().damageSources().genericKill(), 1000));
        helper.runAtTickTime(
                FIRST + 15,
                () -> {
                    // Three drains, and no healing.
                    near(helper, max * 0.97, stage.boss.getHealth(), "his own blood instead");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void hisDeathLeavesNobodyFrozen(GameTestHelper helper) {
        Stage stage = new Stage(helper, 252);
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 0, 10);
        stage.cage(10, Blocks.GLASS);
        stage.begin();
        helper.runAtTickTime(
                20, () -> stage.boss.hurt(helper.getLevel().damageSources().genericKill(), 10_000));
        helper.runAtTickTime(
                26,
                () -> {
                    helper.assertTrue(!Steering.isHeld(vindicator), "let go");
                    same(helper, stage.cow, vindicator.getTarget(), "fights again");
                    stage.cage(10, Blocks.AIR);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 260)
    public void twoPlayersShareTheFightAndOneMayLeave(GameTestHelper helper) {
        Stage stage = new Stage(helper, 260);
        ServerPlayer first = player(helper, stage.boss.position().add(3, 0, 0));
        ServerPlayer second = player(helper, stage.boss.position().add(-3, 0, 0));
        stage.boss.setTarget(first);
        Mob vindicator = stage.follower(EntityType.VINDICATOR, 0, 12);
        stage.cage(12, Blocks.GLASS);
        float[] health = {0};
        helper.runAtTickTime(
                2,
                () -> {
                    stage.begin();
                    health[0] = stage.boss.getHealth();
                });
        helper.runAtTickTime(
                10,
                () -> {
                    // His armor takes a little off each.
                    stage.hit(first, 10);
                    float one = health[0] - stage.boss.getHealth();
                    helper.assertTrue(one > 0, "the first hurts");
                    stage.hit(second, 10);
                    near(helper, health[0] - 2 * one, stage.boss.getHealth(), "both add up");
                });
        helper.runAtTickTime(20, () -> remove(helper, first));
        helper.runAtTickTime(
                40, () -> helper.assertTrue(Behaviors.isExposed(stage.boss), "it goes on"));
        helper.runAtTickTime(
                200,
                () -> {
                    helper.assertTrue(!Behaviors.isExposed(stage.boss), "over");
                    same(helper, second, vindicator.getTarget(), "after the one who stayed");
                    remove(helper, second);
                    stage.cage(12, Blocks.AIR);
                    stage.end();
                });
    }

    /** A floor high up, with the boss on it and a cow some blocks behind him. */
    private static final class Stage {
        private static final int BOSS_Z = 9;

        private final GameTestHelper helper;
        private final int height;
        private final List<Mob> spawned = new ArrayList<>();
        final Mob boss;
        final Mob cow;

        Stage(GameTestHelper helper, int height) {
            this.helper = helper;
            this.height = height;
            forceChunks();
            floor(Blocks.STONE);
            boss = spawn(helper, EntityType.EVOKER, Tier.NETHERITE, Keywords.ARCHSUMMONER);
            Vec3 start =
                    Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, BOSS_Z)));
            boss.moveTo(start.x, start.y, start.z, 0, 0);
            TestMobs.onlyMoves(boss, Keywords.ARCHSUMMONER);
            cow =
                    helper.spawnWithNoFreeWill(
                            EntityType.COW, new BlockPos(4, height + 1, BOSS_Z - 6));
            cow.setPersistenceRequired();
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            boss.setTarget(cow);
        }

        /** Puts those the chains threw back into the ring, at this tick. */
        void bringBack(int tick, Mob... mobs) {
            helper.runAtTickTime(
                    tick,
                    () -> {
                        for (int i = 0; i < mobs.length; i++) {
                            mobs[i].setPos(boss.getX() + i - 1, boss.getY(), boss.getZ());
                        }
                    });
        }

        /** A block by its place on the floor, one above it being 1. */
        void set(int x, int y, int z, Block block) {
            helper.setBlock(new BlockPos(x, height + y, z), block);
        }

        void moveCow(double x, double z) {
            cow.setPos(boss.getX() + x, boss.getY(), boss.getZ() + z);
        }

        /** One that he called, put this far from him. */
        Mob follower(EntityType<? extends Mob> type, double x, double z) {
            Mob mob =
                    Summons.call(
                                    boss,
                                    type,
                                    1,
                                    8,
                                    called ->
                                            AffixedMobs.assign(
                                                    called, Tier.LEATHER, List.of(), true))
                            .get(0);
            mob.setPersistenceRequired();
            mob.moveTo(boss.getX() + x, boss.getY(), boss.getZ() + z, 180, 0);
            spawned.add(mob);
            return mob;
        }

        /** Walls all round a follower, so that it can't get out. */
        void cage(int z, Block block) {
            for (int x = -1; x <= 1; x++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (x != 0 || dz != 0) {
                        for (int y = 1; y <= 3; y++) {
                            helper.setBlock(
                                    new BlockPos(4 + x, height + y, BOSS_Z + z + dz), block);
                        }
                    }
                }
            }
        }

        int followers() {
            return Summons.of(boss).size();
        }

        void begin() {
            helper.assertTrue(Behaviors.startMove(boss, "vulnerable"), "could not begin");
        }

        float hit(float damage) {
            float before = boss.getHealth();
            boss.invulnerableTime = 0;
            boss.hurt(helper.getLevel().damageSources().generic(), damage);
            return before - boss.getHealth();
        }

        void hit(ServerPlayer player, float damage) {
            boss.invulnerableTime = 0;
            boss.hurt(helper.getLevel().damageSources().playerAttack(player), damage);
        }

        void nothingDropped() {
            AABB around = boss.getBoundingBox().inflate(14, 4, 14);
            same(
                    helper,
                    0,
                    helper.getLevel().getEntitiesOfClass(ItemEntity.class, around).size(),
                    "items");
            same(
                    helper,
                    0,
                    helper.getLevel().getEntitiesOfClass(ExperienceOrb.class, around).size(),
                    "experience");
        }

        void end() {
            spawned.forEach(Mob::discard);
            boss.discard();
            cow.discard();
            floor(Blocks.AIR);
            helper.succeed();
        }

        /** The floor reaches past the structure, and only forced chunks tick their entities. */
        private void forceChunks() {
            ServerLevel level = helper.getLevel();
            ChunkPos from = new ChunkPos(helper.absolutePos(new BlockPos(-4, 0, 0)));
            ChunkPos to = new ChunkPos(helper.absolutePos(new BlockPos(12, 0, 28)));
            for (int x = Math.min(from.x, to.x) - 2; x <= Math.max(from.x, to.x) + 2; x++) {
                for (int z = Math.min(from.z, to.z) - 2; z <= Math.max(from.z, to.z) + 2; z++) {
                    level.getChunk(x, z);
                    level.setChunkForced(x, z, true);
                }
            }
        }

        private void floor(Block block) {
            for (int x = -4; x <= 12; x++) {
                for (int z = 0; z <= 28; z++) {
                    helper.setBlock(new BlockPos(x, height, z), block);
                }
            }
        }
    }

    /** A survival player that the fight can find. */
    private static ServerPlayer player(GameTestHelper helper, Vec3 pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "price-test"), false);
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
        player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
