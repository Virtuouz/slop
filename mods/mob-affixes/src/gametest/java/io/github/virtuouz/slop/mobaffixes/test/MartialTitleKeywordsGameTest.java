package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Values;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mob.AffixRequest;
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
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class MartialTitleKeywordsGameTest implements FabricGameTest {
    private static final Logger LOGGER =
            LoggerFactory.getLogger(MartialTitleKeywordsGameTest.class);
    // Far enough apart, and above the other tests, that no blast reaches anything else.
    private static final int FALL_HEIGHT = 90;
    private static final int GRIEF_HEIGHT = 120;
    private static final int BOSS_HEIGHT = 40;
    private static final int CHARGED_HEIGHT = 80;
    private static final int UNSTABLE_HEIGHT = 120;
    // Mobs far from every player despawn, so the tests that add one run on their own.
    private static final String PLAYERS = "martial_blasts";
    // A new player can't be hurt for 60 ticks.
    private static final int PLAYER_READY = 65;
    private static final int PULSE_HEIGHT = 150;
    private static final int SAVE_HEIGHT = 60;
    private static final int PLAIN_HEIGHT = 170;
    private static final String CATACLYSM = "move.cataclysm";

    @GameTest(template = EMPTY_STRUCTURE)
    public void titlesBelongToOneMobEach(GameTestHelper helper) {
        refused(helper, EntityType.HUSK, Keywords.GRAVELORD);
        refused(helper, EntityType.STRAY, Keywords.BONE_SOVEREIGN);
        refused(helper, EntityType.ZOMBIE, Keywords.WALKING_CATACLYSM);
        refused(helper, EntityType.CAVE_SPIDER, Keywords.SILK_TYRANT);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 460, batch = PLAYERS)
    public void cataclysmSurvivesItsBlastAndRests(GameTestHelper helper) {
        Creeper boss =
                creeper(
                        helper,
                        BOSS_HEIGHT,
                        Tier.NETHER_STAR,
                        Keywords.WALKING_CATACLYSM,
                        Keywords.MIASMA,
                        Keywords.VENOMOUS);
        ServerPlayer player = tank(helper, boss);
        float[] damage = firstDamage(helper, player);
        helper.runAtTickTime(PLAYER_READY, boss::ignite);
        helper.runAtTickTime(
                PLAYER_READY + 36,
                () -> {
                    near(helper, 0, damage[0], "no damage during the warning");
                    same(helper, 1, boss.getSwellDir(), "flashing for players without the mod");
                });
        helper.runAtTickTime(
                PLAYER_READY + 72,
                () -> {
                    survived(helper, "Walking Cataclysm", player, damage[0]);
                    helper.assertTrue(player.hasEffect(MobEffects.POISON), "Venomous too");
                    helper.assertTrue(boss.isAlive() && !boss.isRemoved(), "the boss stays");
                    near(helper, boss.getMaxHealth(), boss.getHealth(), "boss unhurt");
                    same(helper, 1, clouds(helper, boss).size(), "Miasma clouds");
                    clouds(helper, boss).forEach(AreaEffectCloud::discard);
                    player.removeAllEffects();
                    player.setHealth(player.getMaxHealth());
                });
        helper.runAtTickTime(
                PLAYER_READY + 112,
                () -> {
                    damage[0] = 0;
                    boss.ignite();
                });
        helper.runAtTickTime(
                PLAYER_READY + 162,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "resting");
                    same(helper, 0, clouds(helper, boss).size(), "no blast while resting");
                });
        // Burnt out after the blast, it has no fire to blow up with until then.
        int again = readyAgain(fuse()) + 2;
        helper.runAtTickTime(
                PLAYER_READY + again,
                () -> {
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(
                PLAYER_READY + again + fuse() + 10,
                () -> {
                    same(helper, 1, clouds(helper, boss).size(), "it blows up again");
                    clouds(helper, boss).forEach(AreaEffectCloud::discard);
                    remove(helper, player);
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 270)
    public void bothCreepersFinishEachBlowBeforeResting(GameTestHelper helper) {
        Creeper blood = creeper(helper, BOSS_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        Creeper world = creeper(helper, PULSE_HEIGHT, Tier.NETHER_STAR, Keywords.WALKING_CATACLYSM);
        blood.setNoGravity(true);
        world.setNoGravity(true);
        checkMove(helper, blood, "headbutt", 60, 18, 20);
        checkMove(helper, world, "headbutt", 60, 22, 24);
        checkMove(helper, blood, "enrage", 120, 20, 22);
        checkMove(helper, world, "enrage", 120, 20, 28);
        checkMove(helper, blood, "ember_spit", 180, 20, 28);
        checkMove(helper, world, "ember_spit", 180, 20, 32);
        helper.runAtTickTime(
                240,
                () -> {
                    blood.discard();
                    world.discard();
                    helper.succeed();
                });
    }

    private static void checkMove(
            GameTestHelper helper, Creeper boss, String name, int start, int warning, int tail) {
        helper.runAtTickTime(
                start,
                () -> {
                    helper.assertTrue(Behaviors.startMove(boss, name), name);
                    BossPoses.Pose pose = BossPoses.pose(boss, Keywords.WALKING_CATACLYSM);
                    same(helper, warning, pose.strikeIn(), name + " strike");
                    same(helper, warning, pose.windUp(), name + " warning");
                });
        int end = start + warning + tail;
        helper.runAtTickTime(
                end - 1, () -> helper.assertTrue(Behaviors.isAttacking(boss), name + " recovery"));
        helper.runAtTickTime(
                end + 1, () -> helper.assertTrue(!Behaviors.isAttacking(boss), name + " finished"));
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 110)
    public void onlyGiantCreepersStayForTheirLastBreath(GameTestHelper helper) {
        Creeper ordinary = helper.spawnWithNoFreeWill(EntityType.CREEPER, POS);
        Creeper blood = creeper(helper, BOSS_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        Creeper world = creeper(helper, PULSE_HEIGHT, Tier.NETHER_STAR, Keywords.WALKING_CATACLYSM);
        helper.runAtTickTime(
                2,
                () -> {
                    ordinary.kill();
                    blood.kill();
                    world.kill();
                });
        helper.runAtTickTime(24, () -> helper.assertTrue(ordinary.isRemoved(), "ordinary death"));
        helper.runAtTickTime(
                70, () -> helper.assertTrue(!blood.isRemoved(), "Behemoth still falling"));
        helper.runAtTickTime(
                82,
                () -> {
                    helper.assertTrue(blood.isRemoved(), "Behemoth gone");
                    helper.assertTrue(!world.isRemoved(), "World-Ender still falling");
                });
        helper.runAtTickTime(
                86,
                () -> {
                    helper.assertTrue(world.isRemoved(), "World-Ender gone");
                    helper.succeed();
                });
    }

    /** The main blast and two pulses, each with its own warning. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void enragedCataclysmPulsesTwice(GameTestHelper helper) {
        Creeper boss = creeper(helper, PULSE_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        boss.setHealth(boss.getMaxHealth() * 0.3F);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM, "cataclysm");
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.above(PULSE_HEIGHT).east(2));
        cow.setNoGravity(true);
        sturdy(cow);
        // Or the first blast throws it out of reach of the others.
        cow.getAttribute(Attributes.EXPLOSION_KNOCKBACK_RESISTANCE).setBaseValue(1);
        List<Long> hits = new ArrayList<>();
        float[] health = {cow.getHealth()};
        helper.onEachTick(() -> {
            if (cow.getHealth() < health[0]) {
                hits.add(helper.getTick());
            }
            health[0] = cow.getHealth();
        });
        helper.runAtTickTime(5, boss::ignite);
        helper.runAtTickTime(
                160,
                () -> {
                    same(helper, 3, hits.size(), "blasts at " + hits);
                    for (int i = 1; i < 3; i++) {
                        helper.assertTrue(
                                hits.get(i) - hits.get(i - 1) >= 33, "warning between " + hits);
                    }
                    near(helper, boss.getMaxHealth() * 0.3F, boss.getHealth(), "boss unhurt");
                    boss.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void headbuttHitsAfterItsWindUpAndCanBeDodged(GameTestHelper helper) {
        Creeper boss =
                spawn(
                        helper,
                        EntityType.CREEPER,
                        Tier.NETHERITE,
                        Keywords.WALKING_CATACLYSM,
                        Keywords.VENOMOUS);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM, "headbutt");
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south());
        sturdy(cow);
        float full = cow.getHealth();
        helper.runAtTickTime(2, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                19,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, Keywords.WALKING_CATACLYSM);
                    same(helper, "headbutt", pose.move(), "animation");
                    helper.assertTrue(pose.strikeIn() > 0, "still winding up");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                22,
                () -> {
                    near(helper, full - 38.589, cow.getHealth(), "one melee hit");
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "Venomous too");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        // The second one is dodged: 18 + 20 ticks of the first, then a second of rest.
        helper.onEachTick(() -> {
            if (helper.getTick() > 50 && Behaviors.isAttacking(boss)) {
                cow.setPos(cow.getX(), cow.getY(), helper.absolutePos(POS).getZ() + 3.9);
            }
        });
        helper.runAtTickTime(
                50, () -> helper.assertTrue(!Behaviors.isAttacking(boss), "a second between"));
        helper.runAtTickTime(
                87,
                () -> {
                    helper.assertTrue(cow.getZ() > helper.absolutePos(POS).getZ() + 3, "moved");
                    near(helper, full, cow.getHealth(), "dodged");
                    boss.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void cinderLungeLeapsAtDistantTargets(GameTestHelper helper) {
        floor(helper);
        Creeper boss =
                spawn(helper, EntityType.CREEPER, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        Vec3 from = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 2, 0)));
        boss.setPos(from);
        boss.setNoAi(false);
        TestMobs.onlyMoves(boss, Keywords.WALKING_CATACLYSM, "lunge");
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(6, 2, 6));
        sturdy(cow);
        float full = cow.getHealth();
        helper.runAtTickTime(5, () -> boss.setTarget(cow));
        helper.runAtTickTime(
                30,
                () -> {
                    same(
                            helper,
                            "lunge",
                            BossPoses.pose(boss, Keywords.WALKING_CATACLYSM).move(),
                            "animation");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                    helper.assertTrue(boss.distanceTo(cow) > 5, "stands still");
                });
        helper.runAtTickTime(
                52,
                () -> {
                    helper.assertTrue(cow.getHealth() <= full - 30, "hit once, then burned");
                    helper.assertTrue(cow.getHealth() > full - 40, "hit only once");
                    helper.assertTrue(cow.isOnFire(), "set on fire");
                    boss.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    /** An attack in progress isn't saved, so nothing strikes right after a restart. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void savingMidMoveDropsTheMove(GameTestHelper helper) {
        Creeper boss =
                TestMobs.spawnFullSize(
                        helper, EntityType.CREEPER, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        boss.setPos(boss.getX(), boss.getY() + SAVE_HEIGHT, boss.getZ());
        helper.runAtTickTime(2, boss::ignite);
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "winding up");
                    near(helper, 1.7 * 2.2, boss.getBbHeight(), "hitbox fits the model");
                    CompoundTag tag = new CompoundTag();
                    boss.save(tag);
                    boss.discard();
                    Mob loaded =
                            (Mob)
                                    EntityType.loadEntityRecursive(
                                            tag,
                                            helper.getLevel(),
                                            entity -> {
                                                helper.getLevel().addFreshEntity(entity);
                                                return entity;
                                            });
                    helper.assertTrue(!Behaviors.isAttacking(loaded), "dropped");
                    helper.runAfterDelay(
                            45,
                            () -> {
                                helper.assertTrue(loaded.isAlive(), "still there");
                                helper.assertTrue(!Behaviors.isAttacking(loaded), "calm");
                                near(helper, 1.7 * 2.2, loaded.getBbHeight(), "same size");
                                loaded.discard();
                                helper.succeed();
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void otherCreepersStillBlowUpTheNormalWay(GameTestHelper helper) {
        Creeper plain = creeper(helper, PLAIN_HEIGHT, Tier.NONE);
        Creeper untitled = creeper(helper, PLAIN_HEIGHT + 20, Tier.NETHERITE, Keywords.DEVOURER);
        for (Creeper creeper : List.of(plain, untitled)) {
            helper.assertTrue(!Behaviors.hasOwnMoves(creeper), "no moves");
            // Size goes by mob and tier, so a creeper boss without its title is as large.
            double size = creeper == plain ? 1 : 2.2;
            near(helper, 1.7 * size, creeper.getBbHeight(), "size of its tier");
            helper.runAtTickTime(2, creeper::ignite);
            helper.runAtTickTime(28, () -> helper.assertTrue(creeper.isAlive(), "its fuse"));
        }
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(plain.isRemoved() && untitled.isRemoved(), "gone");
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 210, batch = PLAYERS)
    public void chargedCataclysmLeavesNetheriteStanding(GameTestHelper helper) {
        Creeper boss =
                creeper(helper, CHARGED_HEIGHT, Tier.NETHER_STAR, Keywords.WALKING_CATACLYSM);
        charge(helper, boss);
        // As long as it takes to walk out of a blast of twice the radius.
        blastTank(helper, boss, "charged Walking Cataclysm", 118);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = PLAYERS)
    public void unstableBrutalCreeperLeavesNetheriteStanding(GameTestHelper helper) {
        Creeper creeper =
                creeper(helper, UNSTABLE_HEIGHT, Tier.DIAMOND, Keywords.UNSTABLE, Keywords.BRUTAL);
        blastTank(helper, creeper, "Unstable Brutal Diamond creeper", 18);
    }

    private static void blastTank(GameTestHelper helper, Creeper creeper, String name, int fuse) {
        ServerPlayer player = tank(helper, creeper);
        float[] damage = firstDamage(helper, player);
        helper.runAtTickTime(PLAYER_READY, creeper::ignite);
        helper.runAtTickTime(
                PLAYER_READY + fuse + 8,
                () -> {
                    survived(helper, name, player, damage[0]);
                    remove(helper, player);
                    creeper.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260)
    public void fallingDoesNotShortenTheWarningAndDeathCancelsIt(GameTestHelper helper) {
        Creeper boss =
                creeper(
                        helper,
                        FALL_HEIGHT,
                        Tier.NETHERITE,
                        Keywords.WALKING_CATACLYSM,
                        Keywords.MIASMA);
        ServerLevel level = helper.getLevel();
        for (int x = 2; x <= 6; x++) {
            for (int z = 2; z <= 6; z++) {
                helper.setBlock(x, FALL_HEIGHT, z, Blocks.STONE);
            }
        }
        // A real fall, partway through the fuse.
        boss.setPos(boss.getX(), boss.getY() + 8, boss.getZ());
        boss.setNoAi(false);
        helper.runAtTickTime(2, boss::ignite);
        helper.runAtTickTime(
                60,
                () -> {
                    helper.assertTrue(
                            boss.getHealth() < boss.getMaxHealth() && boss.onGround(), "it fell");
                    same(helper, 0, clouds(helper, boss).size(), "full warning after a fall");
                    // Or it strolls away from its cloud, and in the end off the floor.
                    boss.setNoAi(true);
                });
        helper.runAtTickTime(
                72,
                () -> {
                    same(helper, 1, clouds(helper, boss).size(), "then it blows up");
                    clouds(helper, boss).forEach(AreaEffectCloud::discard);
                });
        helper.runAtTickTime(
                152,
                () -> {
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(172, () -> boss.hurt(level.damageSources().generic(), 10000));
        helper.runAtTickTime(
                230,
                () -> {
                    helper.assertTrue(!boss.isAlive(), "dead");
                    same(helper, 0, clouds(helper, boss).size(), "a dead boss doesn't explode");
                    boss.discard();
                    helper.succeed();
                });
    }

    /** Alone in its batch, because the rule counts for the whole world. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 380, batch = "martial_griefing")
    public void cataclysmBlastFollowsMobGriefing(GameTestHelper helper) {
        Creeper boss = creeper(helper, GRIEF_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        BlockPos block = POS.above(GRIEF_HEIGHT).east();
        helper.setBlock(block, Blocks.DIRT);
        ServerLevel level = helper.getLevel();
        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean before = rule.get();
        rule.set(false, level.getServer());
        helper.runAtTickTime(2, boss::ignite);
        int lit = readyAgain(2 + fuse()) + 4;
        helper.runAtTickTime(
                lit,
                () -> {
                    boolean kept = !level.getBlockState(helper.absolutePos(block)).isAir();
                    rule.set(true, level.getServer());
                    helper.assertTrue(kept, "block kept with mob griefing off");
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(
                lit + fuse() + 10,
                () -> {
                    rule.set(before, level.getServer());
                    helper.assertTrue(
                            level.getBlockState(helper.absolutePos(block)).isAir(),
                            "block broken with mob griefing on");
                    helper.assertTrue(boss.isAlive() && !boss.isRemoved(), "the boss stays");
                    boss.discard();
                    helper.succeed();
                });
    }

    /** The Cataclysm's warning, which is as long as it takes to walk out of the blast. */
    private static int fuse() {
        return new Values(Keywords.WALKING_CATACLYSM).ticks("cataclysm_windup_seconds");
    }

    /**
     * When it may blow up again after a blast due at this tick: it is burnt out from 8 ticks later
     * at the latest, and pauses once that is over.
     */
    private static int readyAgain(int blast) {
        Values values = new Values(Keywords.WALKING_CATACLYSM);
        return blast
                + 8
                + values.ticks("vulnerable_seconds")
                + Math.max(20, values.ticks("pause_seconds"));
    }

    /** A miniboss's hit would kill most mobs outright. */
    private static void sturdy(Mob mob) {
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.setHealth(200);
    }

    private static void floor(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                helper.setBlock(x, 1, z, Blocks.STONE);
            }
        }
    }

    private static void refused(GameTestHelper helper, EntityType<?> type, Keyword title) {
        try {
            AffixRequest.parse(EntityType.getKey(type), title.id());
        } catch (AffixRequest.InvalidRequestException expected) {
            return;
        }
        helper.fail(title.id() + " was accepted on " + type.toShortString());
    }

    private static Creeper creeper(
            GameTestHelper helper, int height, Tier tier, Keyword... keywords) {
        Creeper creeper = spawn(helper, EntityType.CREEPER, tier, keywords);
        creeper.setPersistenceRequired();
        creeper.setPos(creeper.getX(), creeper.getY() + height, creeper.getZ());
        return creeper;
    }

    private static void charge(GameTestHelper helper, Creeper creeper) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(helper.getLevel());
        creeper.thunderHit(helper.getLevel(), bolt);
        creeper.clearFire();
        creeper.setHealth(creeper.getMaxHealth());
        helper.assertTrue(creeper.isPowered(), "charged");
    }

    private static List<AreaEffectCloud> clouds(GameTestHelper helper, Mob at) {
        return helper.getLevel()
                .getEntitiesOfClass(AreaEffectCloud.class, new AABB(at.blockPosition()).inflate(3));
    }

    /** A survival player next to the creeper, in netherite with Protection IV. */
    private static ServerPlayer tank(GameTestHelper helper, Creeper creeper) {
        ServerLevel level = helper.getLevel();
        same(helper, Difficulty.NORMAL, level.getDifficulty(), "difficulty");
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "martial-test"),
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
        player.teleportTo(level, creeper.getX() + 1, creeper.getY(), creeper.getZ(), 0, 0);

        Holder<Enchantment> protection =
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        player.teleportTo(level, creeper.getX() + 1, creeper.getY(), creeper.getZ(), 0, 0);
        player.setHealth(player.getMaxHealth());
        same(helper, 20, player.getArmorValue(), "armor");
        return player;
    }

    private static void wear(
            ServerPlayer player, EquipmentSlot slot, Item item, Holder<Enchantment> protection) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(protection, 4);
        player.setItemSlot(slot, stack);
    }

    /** Catches the health lost the first tick the player has less. */
    private static float[] firstDamage(GameTestHelper helper, ServerPlayer player) {
        float[] damage = {0};
        helper.onEachTick(() -> {
            if (damage[0] == 0) {
                damage[0] = player.getMaxHealth() - player.getHealth();
            }
        });
        return damage;
    }

    private static void survived(
            GameTestHelper helper, String name, ServerPlayer player, float damage) {
        LOGGER.info("{} did {} damage through Protection IV netherite", name, damage);
        helper.assertTrue(damage > 0, name + " did no damage");
        helper.assertTrue(player.isAlive() && damage < player.getMaxHealth(), "survives " + name);
    }

    private static void remove(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }
}
