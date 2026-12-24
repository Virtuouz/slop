package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Vex;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.projectile.EvokerFangs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ArchsummonerGameTest implements FabricGameTest {
    // A new player can't be hurt for this long.
    private static final int PLAYER_READY = 65;
    // Each test has its own height, so that none reaches into another.
    private static final String BATCH = "archsummoner";

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void fangRowsBiteAfterTheirStrike(GameTestHelper helper) {
        Stage stage = new Stage(helper, 40, 5, "fang_line");
        stage.use("fang_line");
        helper.runAtTickTime(
                18,
                () -> {
                    same(helper, 0, stage.fangs().size(), "fangs before the strike");
                    stage.unhurt("during the warning");
                });
        helper.runAtTickTime(
                50,
                () -> {
                    stage.hurt("bitten");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void thereIsRoomBetweenTheFangRows(GameTestHelper helper) {
        Stage stage = new Stage(helper, 48, 5, "fang_line");
        stage.use("fang_line");
        // The rows have stopped following by now.
        helper.runAtTickTime(15, () -> stage.move(stage.cow, 1.1, 0));
        helper.runAtTickTime(
                50,
                () -> {
                    stage.unhurt("between two rows");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 120)
    public void enragedFangsTurnIntoRingsWithRoomBetween(GameTestHelper helper) {
        Stage stage = new Stage(helper, 56, 3, "fang_line");
        stage.boss.setHealth(stage.boss.getMaxHealth() * 0.3F);
        // How far behind him a fang was ever seen. Rows never go there.
        double[] behind = {0};
        helper.onEachTick(() ->
                stage.fangs()
                        .forEach(fang ->
                                behind[0] = Math.max(behind[0], stage.boss.getZ() - fang.getZ())));
        stage.boss.setTarget(null);
        helper.runAtTickTime(
                2,
                () -> {
                    stage.boss.setTarget(stage.cow);
                    stage.use("fang_line");
                });
        helper.runAtTickTime(
                50,
                () -> {
                    helper.assertTrue(behind[0] < 1, "rows first");
                    // Between the ring at 3 and the one at 6.
                    stage.cow.setPos(stage.boss.getX(), stage.boss.getY(), stage.boss.getZ() + 4.5);
                    stage.cow.setHealth(stage.cow.getMaxHealth());
                    stage.use("fang_line");
                });
        helper.runAtTickTime(
                100,
                () -> {
                    helper.assertTrue(behind[0] > 5, "then rings around him");
                    stage.unhurt("between two rings");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 140)
    public void theTwoHandsOfTheVerdictComeRound(GameTestHelper helper) {
        Stage stage = new Stage(helper, 64, 6, "crimson_verdict");
        ServerPlayer behind = player(helper, stage.boss.position().add(0, 0, -6));
        float full = behind.getHealth();
        stage.use("crimson_verdict");
        // The hands start beside their marks and need two seconds to reach them.
        helper.runAtTickTime(
                55,
                () -> {
                    stage.unhurt("before the hand comes round");
                    near(helper, full, behind.getHealth(), "nor the one behind him");
                });
        helper.runAtTickTime(
                115,
                () -> {
                    stage.hurt("the front hand passed");
                    helper.assertTrue(behind.getHealth() < full, "the back hand passed");
                    remove(helper, behind);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 140)
    public void wallsStopTheVerdict(GameTestHelper helper) {
        Stage stage = new Stage(helper, 72, 6, "crimson_verdict");
        stage.use("crimson_verdict");
        helper.runAtTickTime(20, () -> stage.wall(Blocks.STONE));
        helper.runAtTickTime(
                115,
                () -> {
                    stage.unhurt("behind a wall");
                    stage.wall(Blocks.AIR);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 120)
    public void theSecondFanOfPagesFillsTheGaps(GameTestHelper helper) {
        Stage stage = new Stage(helper, 80, 8, "grimoire_pages");
        List<Long> hits = stage.watchHits();
        stage.use("grimoire_pages");
        helper.runAtTickTime(18, () -> stage.unhurt("before the throw"));
        // Standing still in the middle: the first fan hits, the second goes past.
        helper.runAtTickTime(
                70,
                () -> {
                    same(helper, 1, hits.size(), "fans that hit");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 120)
    public void steppingAsideAndBackDodgesBothFans(GameTestHelper helper) {
        Stage stage = new Stage(helper, 88, 8, "grimoire_pages");
        stage.use("grimoire_pages");
        // Into the gap of the first fan, then back to where the second has its gap.
        helper.runAtTickTime(15, () -> stage.move(stage.cow, 0.98, 0));
        helper.runAtTickTime(34, () -> stage.move(stage.cow, -0.98, 0));
        helper.runAtTickTime(
                70,
                () -> {
                    stage.unhurt("stepped between the fans");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 120)
    public void enragedPagesComeInThreeFans(GameTestHelper helper) {
        Stage stage = new Stage(helper, 96, 8, "grimoire_pages");
        stage.boss.setHealth(stage.boss.getMaxHealth() * 0.3F);
        List<Long> hits = stage.watchHits();
        stage.boss.setTarget(null);
        helper.runAtTickTime(
                2,
                () -> {
                    stage.boss.setTarget(stage.cow);
                    stage.use("grimoire_pages");
                });
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, 2, hits.size(), "the first and third fan");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void wallsStopThePages(GameTestHelper helper) {
        Stage stage = new Stage(helper, 104, 8, "grimoire_pages");
        stage.use("grimoire_pages");
        helper.runAtTickTime(10, () -> stage.wall(Blocks.STONE));
        helper.runAtTickTime(
                70,
                () -> {
                    stage.unhurt("behind a wall");
                    stage.wall(Blocks.AIR);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 180)
    public void ironHaloThrowsBackOnlyThoseClose(GameTestHelper helper) {
        Stage stage = new Stage(helper, 112, 2, "iron_halo");
        ServerPlayer far = player(helper, stage.boss.position().add(0, 0, 6));
        float full = far.getHealth();
        stage.boss.setTarget(null);
        double start = stage.cow.getZ();
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    stage.boss.setTarget(stage.cow);
                    stage.use("iron_halo");
                });
        helper.runAtTickTime(PLAYER_READY + 18, () -> stage.unhurt("before the burst"));
        helper.runAtTickTime(
                PLAYER_READY + 35,
                () -> {
                    stage.hurt("caught by the halo");
                    helper.assertTrue(stage.cow.getZ() > start + 0.5, "knocked back");
                    near(helper, full, far.getHealth(), "out of reach");
                    remove(helper, far);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 180)
    public void theSigilBurnsItsLinesAndSparesTheSpaces(GameTestHelper helper) {
        Stage stage = new Stage(helper, 120, 3, "blood_sigil");
        stage.boss.setHealth(stage.boss.getMaxHealth() / 2);
        float health = stage.boss.getHealth();
        Vec3 middle = stage.boss.position();
        stage.boss.setTarget(null);
        double step = Math.PI / 5;
        // The way the move turns its star follows from the tick it starts on.
        double turn = Math.toRadians((helper.getLevel().getGameTime() + PLAYER_READY) * 37 % 72);
        ServerPlayer inCentre = player(helper, around(middle, 1.3, turn));
        ServerPlayer inPoint = player(helper, around(middle, 4.5, turn));
        ServerPlayer onRing = player(helper, around(middle, 7, turn + step));
        // In the best armor, to see that the pillar can be survived.
        armor(helper, onRing);
        float full = inCentre.getHealth();
        // The middle of one of the five chords.
        Vec3 chord = around(middle, 7 * Math.cos(2 * step), turn + 2 * step);
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    stage.boss.setTarget(stage.cow);
                    stage.use("blood_sigil");
                    stage.cow.setPos(chord.x, chord.y, chord.z);
                });
        helper.runAtTickTime(PLAYER_READY + 38, () -> stage.unhurt("before it erupts"));
        helper.runAtTickTime(
                PLAYER_READY + 60,
                () -> {
                    stage.hurt("on a line");
                    helper.assertTrue(onRing.getHealth() < full, "on the ring");
                    helper.assertTrue(onRing.isAlive(), "survives it");
                    near(helper, full, inCentre.getHealth(), "in the middle");
                    near(helper, full, inPoint.getHealth(), "inside a point");
                    near(helper, health, stage.boss.getHealth(), "he takes nothing from it");
                    remove(helper, inCentre, inPoint, onRing);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 320)
    public void darkCongregationWardsHimAndHasALimit(GameTestHelper helper) {
        Stage stage = new Stage(helper, 128, 4, "dark_congregation");
        stage.cow.setInvulnerable(true);
        // Keeps the called mobs from despawning when other tests' players are far away.
        ServerPlayer onlooker = player(helper, stage.boss.position().add(0, 6, 0));
        onlooker.setInvulnerable(true);
        stage.use("dark_congregation");
        helper.runAtTickTime(45, () -> same(helper, 0, flock(stage).size(), "while he calls"));
        helper.runAtTickTime(65, () -> wave(helper, stage, 2, 2));
        helper.runAtTickTime(75, () -> warded(helper, stage, true));
        helper.runAtTickTime(100, () -> stage.use("dark_congregation"));
        helper.runAtTickTime(165, () -> wave(helper, stage, 4, 4));
        helper.runAtTickTime(200, () -> stage.use("dark_congregation"));
        helper.runAtTickTime(
                265,
                () -> {
                    wave(helper, stage, 4, 4);
                    Summons.of(stage.boss).forEach(Mob::discard);
                });
        helper.runAtTickTime(
                295,
                () -> {
                    warded(helper, stage, false);
                    remove(helper, onlooker);
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void dyingDuringTheCallingCallsNobody(GameTestHelper helper) {
        Stage stage = new Stage(helper, 136, 4, "dark_congregation");
        stage.use("dark_congregation");
        helper.runAtTickTime(30, stage::kill);
        helper.runAtTickTime(
                80,
                () -> {
                    same(helper, 0, flock(stage).size(), "called by a dead man");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void dyingStopsTheFangs(GameTestHelper helper) {
        Stage stage = new Stage(helper, 144, 6, "fang_line");
        stage.use("fang_line");
        // The first bite has opened, the one at the cow has not.
        helper.runAtTickTime(21, stage::kill);
        helper.runAtTickTime(
                60,
                () -> {
                    stage.unhurt("his fangs stopped with him");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH, timeoutTicks = 140)
    public void dyingEndsTheVerdict(GameTestHelper helper) {
        Stage stage = new Stage(helper, 152, 6, "crimson_verdict");
        stage.use("crimson_verdict");
        helper.runAtTickTime(40, stage::kill);
        helper.runAtTickTime(
                115,
                () -> {
                    stage.unhurt("no beam from a corpse");
                    stage.end();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = BATCH)
    public void walksCloserToATargetOutOfRange(GameTestHelper helper) {
        Stage stage = new Stage(helper, 160, 18, "none");
        stage.boss.setNoAi(false);
        double start = stage.boss.distanceTo(stage.cow);
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(
                            stage.boss.distanceTo(stage.cow) < start - 3, "it came closer");
                    stage.end();
                });
    }

    private static Vec3 around(Vec3 center, double radius, double angle) {
        return center.add(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    private static List<Mob> flock(Stage stage) {
        return Summons.of(stage.boss);
    }

    private static void warded(GameTestHelper helper, Stage stage, boolean expected) {
        same(helper, expected, stage.boss.hasEffect(MobEffects.DAMAGE_RESISTANCE), "warded");
    }

    /** Checks the called mobs, and keeps them where they are. */
    private static void wave(GameTestHelper helper, Stage stage, int vindicators, int vexes) {
        List<Mob> called = flock(stage);
        called.forEach(mob -> mob.setNoAi(true));
        same(
                helper,
                vindicators,
                (int) called.stream().filter(mob -> mob instanceof Vindicator).count(),
                "vindicators");
        same(
                helper,
                vexes,
                (int) called.stream().filter(mob -> mob instanceof Vex).count(),
                "vexes");
        for (Mob mob : called) {
            same(helper, Tier.LEATHER, AffixedMobs.get(mob).tier(), "called mob's tier");
            same(helper, 1, AffixedMobs.get(mob).keywords().size(), "called mob's keywords");
            if (mob instanceof Vex vex) {
                same(helper, stage.boss, vex.getOwner(), "vex owner");
                helper.assertTrue(vex.getBoundOrigin() != null, "vex origin");
            }
        }
    }

    /** A floor high up, with the boss on it and a cow some blocks south of him. */
    private static final class Stage {
        private static final int BOSS_Z = 9;

        private final GameTestHelper helper;
        private final int height;
        final Mob boss;
        final Mob cow;

        Stage(GameTestHelper helper, int height, int distance, String move) {
            this.helper = helper;
            this.height = height;
            forceChunks();
            floor(Blocks.STONE);
            boss = spawn(helper, EntityType.EVOKER, Tier.NETHERITE, Keywords.ARCHSUMMONER);
            Vec3 start =
                    Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, BOSS_Z)));
            boss.moveTo(start.x, start.y, start.z, 0, 0);
            TestMobs.onlyMoves(boss, Keywords.ARCHSUMMONER, move);
            // Sturdy enough to outlast every move, and it stays where it is put.
            cow =
                    helper.spawnWithNoFreeWill(
                            EntityType.COW, new BlockPos(4, height + 1, BOSS_Z + distance));
            cow.setPersistenceRequired();
            cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
            cow.setHealth(1000);
            boss.setTarget(cow);
        }

        void use(String move) {
            helper.assertTrue(Behaviors.startMove(boss, move), "could not start " + move);
        }

        void move(LivingEntity who, double x, double z) {
            who.setPos(who.getX() + x, who.getY(), who.getZ() + z);
        }

        void kill() {
            boss.hurt(helper.getLevel().damageSources().genericKill(), 10_000);
        }

        /** The ticks on which the cow lost health. */
        List<Long> watchHits() {
            List<Long> hits = new ArrayList<>();
            float[] health = {cow.getHealth()};
            helper.onEachTick(() -> {
                if (cow.getHealth() < health[0]) {
                    hits.add(helper.getTick());
                }
                health[0] = cow.getHealth();
            });
            return hits;
        }

        List<EvokerFangs> fangs() {
            return helper.getLevel()
                    .getEntitiesOfClass(
                            EvokerFangs.class,
                            new AABB(boss.position(), boss.position()).inflate(20, 2, 20),
                            fang -> fang.getOwner() == boss);
        }

        /** Across the way from him to the cow. */
        void wall(Block block) {
            for (int x = 1; x <= 7; x++) {
                for (int y = 1; y <= 4; y++) {
                    helper.setBlock(new BlockPos(x, height + y, BOSS_Z + 3), block);
                }
            }
        }

        void unhurt(String when) {
            near(helper, cow.getMaxHealth(), cow.getHealth(), when);
        }

        void hurt(String what) {
            helper.assertTrue(cow.getHealth() < cow.getMaxHealth(), what);
        }

        void end() {
            boss.discard();
            cow.discard();
            floor(Blocks.AIR);
            helper.succeed();
        }

        /**
         * The floor reaches past the structure, and only forced chunks tick their entities. The
         * test server doesn't wait for chunks between ticks, so they and their neighbors are loaded
         * here.
         */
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

    /** A survival player that area attacks can find. */
    private static ServerPlayer player(GameTestHelper helper, Vec3 pos) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "summoner-test"),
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
        player.teleportTo(level, pos.x, pos.y, pos.z, 0, 0);
        return player;
    }

    /** Netherite with Protection IV. */
    private static void armor(GameTestHelper helper, ServerPlayer player) {
        Holder<Enchantment> protection =
                helper.getLevel()
                        .registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        Vec3 at = player.position();
        player.doTick();
        player.teleportTo(helper.getLevel(), at.x, at.y, at.z, 0, 0);
        player.setHealth(player.getMaxHealth());
        same(helper, 20, player.getArmorValue(), "armor");
    }

    private static void wear(
            ServerPlayer player, EquipmentSlot slot, Item item, Holder<Enchantment> protection) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(protection, 4);
        player.setItemSlot(slot, stack);
    }

    private static void remove(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            helper.getLevel().getServer().getPlayerList().remove(player);
        }
    }
}
