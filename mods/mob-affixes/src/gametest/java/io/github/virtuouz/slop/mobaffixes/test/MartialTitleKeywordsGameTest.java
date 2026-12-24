package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.POS;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.near;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;
import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.spawn;

import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.Summons;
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
import net.minecraft.nbt.ListTag;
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void gravelordRaisesArmoredZombies(GameTestHelper helper) {
        List<Item> iron =
                List.of(
                        Items.IRON_BOOTS,
                        Items.IRON_LEGGINGS,
                        Items.IRON_CHESTPLATE,
                        Items.IRON_HELMET);
        court(
                helper,
                EntityType.ZOMBIE,
                Keywords.GRAVELORD,
                4,
                8,
                guard -> {
                    int slot = 0;
                    for (ItemStack armor : guard.getArmorSlots()) {
                        same(helper, iron.get(slot++), armor.getItem(), "armor");
                    }
                    noDrops(helper, guard, 4);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void boneSovereignCallsArcherGuards(GameTestHelper helper) {
        court(
                helper,
                EntityType.SKELETON,
                Keywords.BONE_SOVEREIGN,
                3,
                6,
                guard -> {
                    same(helper, Items.BOW, guard.getMainHandItem().getItem(), "weapon");
                    same(
                            helper,
                            Items.IRON_HELMET,
                            guard.getItemBySlot(EquipmentSlot.HEAD).getItem(),
                            "helmet");
                    // Only the helmet: the bow drops as usual.
                    ListTag chances = saved(guard).getList("ArmorDropChances", 5);
                    same(
                            helper,
                            0F,
                            chances.getFloat(EquipmentSlot.HEAD.getIndex()),
                            "drop chance");
                });
    }

    private interface GuardCheck {
        void check(Mob guard);
    }

    private static void court(
            GameTestHelper helper,
            EntityType<? extends Mob> type,
            Keyword title,
            int count,
            int max,
            GuardCheck check) {
        floor(helper);
        Mob boss = spawn(helper, type, Tier.NETHERITE, title, Keywords.VENOMOUS);
        // It would despawn if another test's player were far away.
        boss.setPersistenceRequired();
        helper.onEachTick(() -> Summons.of(boss).forEach(Mob::setPersistenceRequired));
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));
        // The guards go after it, and it has to stay alive.
        cow.setInvulnerable(true);
        helper.runAtTickTime(
                25,
                () -> {
                    same(helper, 0, Summons.of(boss).size(), "without a target");
                    boss.setTarget(cow);
                });
        helper.runAtTickTime(
                50,
                () -> {
                    same(helper, count, Summons.of(boss).size(), "first call");
                    for (Mob guard : Summons.of(boss)) {
                        same(helper, type, guard.getType(), "guard");
                        check.check(guard);
                        guard.setNoAi(true);
                    }
                    Cooldowns.start(boss, title.id(), 0);
                });
        helper.runAtTickTime(
                75,
                () -> {
                    same(helper, max, Summons.of(boss).size(), "second call");
                    Summons.of(boss).forEach(guard -> guard.setNoAi(true));
                    Cooldowns.start(boss, title.id(), 0);
                });
        helper.runAtTickTime(
                100,
                () -> {
                    same(helper, max, Summons.of(boss).size(), "at the limit");
                    Mob victim = helper.spawnWithNoFreeWill(EntityType.PIG, POS.east(2));
                    sturdy(victim);
                    boss.doHurtTarget(victim);
                    helper.assertTrue(victim.hasEffect(MobEffects.POISON), "Venomous too");
                    Summons.of(boss).forEach(Mob::discard);
                    victim.discard();
                    cow.discard();
                    boss.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 260, batch = PLAYERS)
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
                PLAYER_READY + 50,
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
                PLAYER_READY + 90,
                () -> {
                    damage[0] = 0;
                    boss.ignite();
                });
        helper.runAtTickTime(
                PLAYER_READY + 140,
                () -> {
                    helper.assertTrue(!Behaviors.isAttacking(boss), "resting");
                    same(helper, 0, clouds(helper, boss).size(), "no blast while resting");
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(
                PLAYER_READY + 190,
                () -> {
                    same(helper, 1, clouds(helper, boss).size(), "it blows up again");
                    clouds(helper, boss).forEach(AreaEffectCloud::discard);
                    remove(helper, player);
                    boss.discard();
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
                130,
                () -> {
                    same(helper, 3, hits.size(), "blasts at " + hits);
                    for (int i = 1; i < 3; i++) {
                        helper.assertTrue(
                                hits.get(i) - hits.get(i - 1) >= 29, "warning between " + hits);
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
                9,
                () -> {
                    BossPoses.Pose pose = BossPoses.pose(boss, Keywords.WALKING_CATACLYSM);
                    same(helper, "headbutt", pose.move(), "animation");
                    helper.assertTrue(pose.strikeIn() > 0, "still winding up");
                    near(helper, full, cow.getHealth(), "no damage before the strike");
                });
        helper.runAtTickTime(
                16,
                () -> {
                    near(helper, full - 30, cow.getHealth(), "one melee hit");
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "Venomous too");
                    cow.removeAllEffects();
                    cow.setHealth(full);
                });
        // The second one is dodged: 10 + 9 ticks of the first, then a second of rest.
        helper.onEachTick(() -> {
            if (helper.getTick() > 25 && Behaviors.isAttacking(boss)) {
                cow.setPos(cow.getX(), cow.getY(), helper.absolutePos(POS).getZ() + 3.9);
            }
        });
        helper.runAtTickTime(
                30, () -> helper.assertTrue(!Behaviors.isAttacking(boss), "a second between"));
        helper.runAtTickTime(
                65,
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
        Creeper boss = creeper(helper, SAVE_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        helper.runAtTickTime(2, boss::ignite);
        helper.runAtTickTime(
                20,
                () -> {
                    helper.assertTrue(Behaviors.isAttacking(boss), "winding up");
                    near(helper, 1.7 * 1.15, boss.getBbHeight(), "hitbox fits the model");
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
                                near(helper, 1.7 * 1.15, loaded.getBbHeight(), "same size");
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
            near(helper, 1.7, creeper.getBbHeight(), "normal size");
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150, batch = PLAYERS)
    public void chargedCataclysmLeavesNetheriteStanding(GameTestHelper helper) {
        Creeper boss =
                creeper(helper, CHARGED_HEIGHT, Tier.NETHER_STAR, Keywords.WALKING_CATACLYSM);
        charge(helper, boss);
        blastTank(helper, boss, "charged Walking Cataclysm", 40);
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 220)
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
                38,
                () -> {
                    helper.assertTrue(
                            boss.getHealth() < boss.getMaxHealth() && boss.onGround(), "it fell");
                    same(helper, 0, clouds(helper, boss).size(), "full warning after a fall");
                });
        helper.runAtTickTime(
                50,
                () -> {
                    same(helper, 1, clouds(helper, boss).size(), "then it blows up");
                    clouds(helper, boss).forEach(AreaEffectCloud::discard);
                });
        helper.runAtTickTime(
                130,
                () -> {
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(150, () -> boss.hurt(level.damageSources().generic(), 10000));
        helper.runAtTickTime(
                190,
                () -> {
                    helper.assertTrue(!boss.isAlive(), "dead");
                    same(helper, 0, clouds(helper, boss).size(), "a dead boss doesn't explode");
                    boss.discard();
                    helper.succeed();
                });
    }

    /** Alone in its batch, because the rule counts for the whole world. */
    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200, batch = "martial_griefing")
    public void cataclysmBlastFollowsMobGriefing(GameTestHelper helper) {
        Creeper boss = creeper(helper, GRIEF_HEIGHT, Tier.NETHERITE, Keywords.WALKING_CATACLYSM);
        BlockPos block = POS.above(GRIEF_HEIGHT).east();
        helper.setBlock(block, Blocks.DIRT);
        ServerLevel level = helper.getLevel();
        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean before = rule.get();
        rule.set(false, level.getServer());
        helper.runAtTickTime(2, boss::ignite);
        helper.runAtTickTime(
                130,
                () -> {
                    boolean kept = !level.getBlockState(helper.absolutePos(block)).isAir();
                    rule.set(true, level.getServer());
                    helper.assertTrue(kept, "block kept with mob griefing off");
                    Cooldowns.start(boss, CATACLYSM, 0);
                    boss.ignite();
                });
        helper.runAtTickTime(
                180,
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

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void silkTyrantWebsTheMarkedSpotAndPounces(GameTestHelper helper) {
        floor(helper);
        Mob boss =
                spawn(
                        helper,
                        EntityType.SPIDER,
                        Tier.NETHERITE,
                        Keywords.SILK_TYRANT,
                        Keywords.VENOMOUS);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));
        sturdy(cow);
        helper.runAtTickTime(2, () -> boss.setTarget(cow));
        helper.runAtTickTime(25, () -> same(helper, 0, webs(helper).size(), "warning first"));
        helper.runAtTickTime(
                36,
                () -> {
                    same(helper, 5, webs(helper).size(), "webs");
                    helper.assertTrue(webs(helper).contains(POS.south(2)), "web on the target");
                    Vec3 leap = boss.getDeltaMovement();
                    helper.assertTrue(leap.y > 0 && leap.z > 0, "pounce: " + leap);
                    boss.setDeltaMovement(Vec3.ZERO);
                    boss.doHurtTarget(cow);
                    helper.assertTrue(cow.hasEffect(MobEffects.POISON), "Venomous too");
                });
        helper.runAtTickTime(
                145,
                () -> {
                    same(helper, 0, webs(helper).size(), "webs gone, and cooling down");
                    boss.discard();
                    cow.discard();
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 150)
    public void silkTyrantAttackCanBeEscapedOrCancelled(GameTestHelper helper) {
        floor(helper);
        Mob boss = spawn(helper, EntityType.SPIDER, Tier.NETHERITE, Keywords.SILK_TYRANT);
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, POS.south(2));
        helper.runAtTickTime(2, () -> boss.setTarget(cow));
        BlockPos away = new BlockPos(1, 2, 1);
        helper.runAtTickTime(
                10,
                () -> {
                    Vec3 to = Vec3.atBottomCenterOf(helper.absolutePos(away));
                    cow.teleportTo(to.x, to.y, to.z);
                });
        helper.runAtTickTime(
                40,
                () -> {
                    helper.assertTrue(webs(helper).contains(POS.south(2)), "web on the mark");
                    helper.assertTrue(!webs(helper).contains(away), "escaped");
                    webs(helper).forEach(pos -> helper.setBlock(pos, Blocks.AIR));
                    Cooldowns.start(boss, Keywords.SILK_TYRANT.id(), 0);
                });
        helper.runAtTickTime(
                50, () -> boss.hurt(helper.getLevel().damageSources().generic(), 10000));
        helper.runAtTickTime(
                90,
                () -> {
                    same(helper, 0, webs(helper).size(), "cancelled by death");
                    cow.discard();
                    boss.discard();
                    helper.succeed();
                });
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

    private static List<BlockPos> webs(GameTestHelper helper) {
        return BlockPos.betweenClosedStream(0, 1, 0, 7, 4, 7)
                .filter(pos ->
                        helper.getLevel().getBlockState(helper.absolutePos(pos)).is(Blocks.COBWEB))
                .map(BlockPos::immutable)
                .toList();
    }

    private static void refused(GameTestHelper helper, EntityType<?> type, Keyword title) {
        try {
            AffixRequest.parse(EntityType.getKey(type), title.id());
        } catch (AffixRequest.InvalidRequestException expected) {
            return;
        }
        helper.fail(title.id() + " was accepted on " + type.toShortString());
    }

    private static CompoundTag saved(Mob mob) {
        CompoundTag tag = new CompoundTag();
        mob.saveWithoutId(tag);
        return tag;
    }

    private static void noDrops(GameTestHelper helper, Mob mob, int slots) {
        ListTag chances = saved(mob).getList("ArmorDropChances", 5);
        for (int i = 0; i < slots; i++) {
            same(helper, 0F, chances.getFloat(i), "drop chance");
        }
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
