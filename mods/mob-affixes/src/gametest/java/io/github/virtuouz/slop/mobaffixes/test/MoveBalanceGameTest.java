package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Abilities;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.behavior.Cooldowns;
import io.github.virtuouz.slop.mobaffixes.behavior.TestAbilities;
import io.github.virtuouz.slop.mobaffixes.keyword.Keyword;
import io.github.virtuouz.slop.mobaffixes.keyword.Keywords;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The strongest version of every titled miniboss uses each of its moves on a player in full
 * Protection IV netherite who just stands there. No move may take all of their health. Every lesser
 * ability is held to the lower limit of its tier.
 */
public final class MoveBalanceGameTest implements FabricGameTest {
    static {
        TestAbilities.register(); // so there is something to check before any mob has abilities
    }

    private static final Logger LOGGER = LoggerFactory.getLogger(MoveBalanceGameTest.class);
    // A new player can't be hurt for 60 ticks.
    private static final int PLAYER_READY = 65;
    private static final int LONGEST_MOVE = 330;
    private static final int APART = 26;
    private static final int LOWEST = 10;
    private static final double CLOSE = 1.5;
    private static final double AWAY = 5.5;
    // These only call others, or need graves. Their own tests cover them.
    private static final Set<String> SKIPPED =
            Set.of("raise_dead", "royal_guard", "dark_congregation", "grasping_dead");
    private static final List<Item> IRON_ARMOR =
            List.of(
                    Items.IRON_HELMET,
                    Items.IRON_CHESTPLATE,
                    Items.IRON_LEGGINGS,
                    Items.IRON_BOOTS);
    private static final List<Item> DIAMOND_ARMOR =
            List.of(
                    Items.DIAMOND_HELMET,
                    Items.DIAMOND_CHESTPLATE,
                    Items.DIAMOND_LEGGINGS,
                    Items.DIAMOND_BOOTS);
    private static final List<Item> NETHERITE_ARMOR =
            List.of(
                    Items.NETHERITE_HELMET,
                    Items.NETHERITE_CHESTPLATE,
                    Items.NETHERITE_LEGGINGS,
                    Items.NETHERITE_BOOTS);
    private static final Set<String> MELEE =
            Set.of(
                    "headbutt",
                    "cleave",
                    "enraged_cleave",
                    "slash",
                    "swipe",
                    "bone_prison",
                    "smoke_step",
                    "iron_halo",
                    "magma_breath");

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120, batch = "balance_swipes")
    public void slowerSwipesKeepTheirRateAgainstProtectionFour(GameTestHelper helper) {
        loadChunks(helper);
        for (int i = 0; i < 6; i++) {
            boolean star = i >= 3;
            Tier tier = star ? Tier.NETHER_STAR : Tier.NETHERITE;
            boolean iron = i % 3 != 0;
            int protection = i % 3 == 1 ? 0 : 4;
            int height = LOWEST + i * APART;
            floor(helper, height, Blocks.BEDROCK);
            Keyword title = Keywords.VOID_HERALD;
            Mob boss = TestMobs.spawnFullSize(helper, EntityType.ENDERMAN, tier, title);
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, 1)));
            boss.moveTo(at.x, at.y, at.z, 0, 0);
            TestMobs.onlyMoves(boss, title);
            ServerPlayer player =
                    tank(
                            helper,
                            at.add(0, 0, distance("swipe", boss)),
                            iron ? IRON_ARMOR : NETHERITE_ARMOR,
                            protection);
            // Measure the whole blow even when iron would not save a player.
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            player.setHealth(100);
            helper.runAtTickTime(
                    PLAYER_READY,
                    () -> {
                        boss.setNoAi(false);
                        boss.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(boss, "swipe"), "starts swipe");
                        TestMobs.onlyMoves(boss, title);
                    });
            helper.runAtTickTime(
                    PLAYER_READY + 27,
                    () -> {
                        double lost = 100 - player.getHealth();
                        String kit = tier + (iron ? " iron " : " netherite ") + protection;
                        LOGGER.info("BALANCE swipe {}: {}", kit, lost);
                        // What one blow did before, by how much longer the next one takes to come.
                        double expected =
                                iron
                                        ? (star ? 59.114 : 31.944) * (protection == 4 ? .36 : 1)
                                        : (star ? 10.8 * 71 : 4.752 * 58) / 43;
                        TestMobs.near(helper, expected, lost, kit);
                        helper.getLevel().getServer().getPlayerList().remove(player);
                        boss.discard();
                        floor(helper, height, Blocks.AIR);
                    });
        }
        helper.runAtTickTime(PLAYER_READY + 28, helper::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120, batch = "balance_headbutts")
    public void headbuttsKeepTheirRateAgainstProtectionFour(GameTestHelper helper) {
        loadChunks(helper);
        for (int i = 0; i < 6; i++) {
            boolean star = i >= 3;
            Tier tier = star ? Tier.NETHER_STAR : Tier.NETHERITE;
            boolean iron = i % 3 != 0;
            int protection = i % 3 == 1 ? 0 : 4;
            int height = LOWEST + i * APART;
            floor(helper, height, Blocks.BEDROCK);
            Keyword title = Keywords.WALKING_CATACLYSM;
            Creeper boss = TestMobs.spawnFullSize(helper, EntityType.CREEPER, tier, title);
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, 1)));
            boss.moveTo(at.x, at.y, at.z, 0, 0);
            TestMobs.onlyMoves(boss, title);
            ServerPlayer player =
                    tank(
                            helper,
                            at.add(0, 0, distance("headbutt", boss)),
                            iron ? IRON_ARMOR : NETHERITE_ARMOR,
                            protection);
            // Measure the whole blow even when iron would not save a player.
            player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
            player.setHealth(100);
            helper.runAtTickTime(
                    PLAYER_READY,
                    () -> {
                        double edge =
                                boss.getBbWidth() / 2
                                        + boss.getScale() / Behaviors.designSize(title);
                        TestMobs.near(
                                helper,
                                star ? 95.096 : 58.609,
                                edge * 16,
                                "headbutt reach in model units");
                        boss.setNoAi(false);
                        boss.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(boss, "headbutt"), "starts headbutt");
                        TestMobs.onlyMoves(boss, title);
                    });
            helper.runAtTickTime(
                    PLAYER_READY + 28,
                    () -> {
                        double lost = 100 - player.getHealth();
                        String kit = tier + (iron ? " iron " : " netherite ") + protection;
                        LOGGER.info("BALANCE headbutt {}: {}", kit, lost);
                        double expected =
                                iron
                                        ? (star ? 59.961 : 33.958) * (protection == 4 ? .36 : 1)
                                        : (star ? 10.8 * 66 : 4.752 * 58) / 39;
                        TestMobs.near(helper, expected, lost, kit);
                        helper.getLevel().getServer().getPlayerList().remove(player);
                        boss.discard();
                        floor(helper, height, Blocks.AIR);
                    });
        }
        helper.runAtTickTime(PLAYER_READY + 29, helper::succeed);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_walking_cataclysm")
    public void walkingCataclysmLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.CREEPER, Keywords.WALKING_CATACLYSM, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            timeoutTicks = 500,
            batch = "balance_walking_cataclysm_enraged")
    public void enragedWalkingCataclysmLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.CREEPER, Keywords.WALKING_CATACLYSM, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 120, batch = "balance_gravelord_cleave")
    public void oneCleaveAgainstBothSuitsOfArmor(GameTestHelper helper) {
        loadChunks(helper);
        cleave(helper, LOWEST, Tier.NETHERITE, NETHERITE_ARMOR, 6.207);
        cleave(helper, LOWEST + APART, Tier.NETHERITE, IRON_ARMOR, 31.307);
        cleave(helper, LOWEST + 2 * APART, Tier.NETHER_STAR, NETHERITE_ARMOR, 14.106);
        cleave(helper, LOWEST + 3 * APART, Tier.NETHER_STAR, IRON_ARMOR, 51.562);
        helper.runAtTickTime(PLAYER_READY + 32, helper::succeed);
    }

    private static void cleave(
            GameTestHelper helper, int height, Tier tier, List<Item> armor, double expected) {
        floor(helper, height, Blocks.BEDROCK);
        Mob boss = TestMobs.spawnFullSize(helper, EntityType.ZOMBIE, tier, Keywords.GRAVELORD);
        Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, 1)));
        boss.moveTo(at.x, at.y, at.z, 0, 0);
        TestMobs.onlyMoves(boss, Keywords.GRAVELORD);
        boolean iron = armor == IRON_ARMOR;
        ServerPlayer player =
                tank(helper, at.add(0, 0, distance("cleave", boss)), armor, iron ? 0 : 4);
        // Measure even the part of a hit that would kill a player in iron.
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        player.setHealth(player.getMaxHealth());
        helper.runAtTickTime(
                PLAYER_READY,
                () -> {
                    boss.setNoAi(false);
                    boss.setTarget(player);
                    helper.assertTrue(Behaviors.startMove(boss, "cleave"), "starts cleave");
                    TestMobs.onlyMoves(boss, Keywords.GRAVELORD);
                });
        helper.runAtTickTime(
                PLAYER_READY + 30,
                () -> {
                    float lost = player.getMaxHealth() - player.getHealth();
                    String suit = iron ? "iron" : "Protection IV netherite";
                    LOGGER.info("CLEAVE {} against {}: {} damage", tier, suit, lost);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    boss.discard();
                    floor(helper, height, Blocks.AIR);
                    helper.assertTrue(
                            Math.abs(lost - expected) < 0.01,
                            tier + " against " + suit + " did " + lost);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_gravelord")
    public void gravelordLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.ZOMBIE, Keywords.GRAVELORD, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_gravelord_enraged")
    public void enragedGravelordLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.ZOMBIE, Keywords.GRAVELORD, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_bone_sovereign")
    public void boneSovereignLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.SKELETON, Keywords.BONE_SOVEREIGN, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            timeoutTicks = 500,
            batch = "balance_bone_sovereign_enraged")
    public void enragedBoneSovereignLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.SKELETON, Keywords.BONE_SOVEREIGN, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_silk_tyrant")
    public void silkTyrantLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.SPIDER, Keywords.SILK_TYRANT, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_silk_tyrant_enraged")
    public void enragedSilkTyrantLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.SPIDER, Keywords.SILK_TYRANT, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_void_herald")
    public void voidHeraldLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.ENDERMAN, Keywords.VOID_HERALD, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_void_herald_enraged")
    public void enragedVoidHeraldLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.ENDERMAN, Keywords.VOID_HERALD, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_hexmother")
    public void hexmotherLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.WITCH, Keywords.HEXMOTHER, false);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_hexmother_enraged")
    public void enragedHexmotherLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.WITCH, Keywords.HEXMOTHER, true);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 500, batch = "balance_archsummoner")
    public void archsummonerLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.EVOKER, Keywords.ARCHSUMMONER, false);
    }

    @GameTest(
            template = EMPTY_STRUCTURE,
            timeoutTicks = 500,
            batch = "balance_archsummoner_enraged")
    public void enragedArchsummonerLeavesNetheriteStanding(GameTestHelper helper) {
        everyMove(helper, EntityType.EVOKER, Keywords.ARCHSUMMONER, true);
    }

    // A quarter of a player's health in full iron, and 30% in full Protection II diamond.
    private static final double IRON_LIMIT = 5;
    private static final double DIAMOND_LIMIT = 6;
    private static final int LONGEST_ABILITY = 200;
    private static final int ASIDE = 32;

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "balance_iron_abilities")
    public void ironAbilitiesLeaveIronArmorStanding(GameTestHelper helper) {
        everyAbility(helper, Tier.IRON, IRON_LIMIT);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400, batch = "balance_diamond_abilities")
    public void diamondAbilitiesLeaveDiamondArmorStanding(GameTestHelper helper) {
        everyAbility(helper, Tier.DIAMOND, DIAMOND_LIMIT);
    }

    /** Every ability that does damage, each alone on its mob, against a player standing still. */
    private static void everyAbility(GameTestHelper helper, Tier tier, double limit) {
        List<Map.Entry<Keyword, Double>> abilities =
                Abilities.damaging().entrySet().stream()
                        .filter(entry -> entry.getKey().abilityTier() == tier)
                        .toList();
        loadChunks(helper);
        Map<String, Double> damage = new TreeMap<>();
        List<ServerPlayer> players = new ArrayList<>();
        List<Mob> mobs = new ArrayList<>();
        for (int i = 0; i < abilities.size(); i++) {
            Keyword ability = abilities.get(i).getKey();
            String move = ability.id();
            BlockPos corner = new BlockPos(i % 2 * ASIDE, LOWEST + i / 2 * APART, 0);
            floor(helper, corner, Blocks.BEDROCK);
            EntityType<?> type =
                    BuiltInRegistries.ENTITY_TYPE.get(ability.mobs().iterator().next());
            Mob mob = (Mob) type.create(helper.getLevel());
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(corner.offset(4, 1, 1)));
            mob.moveTo(at.x, at.y, at.z, 0, 0);
            mob.setNoAi(true);
            mob.setPersistenceRequired();
            AffixedMobs.assign(mob, tier, List.of(ability), false);
            helper.getLevel().addFreshEntity(mob);
            Vec3 place = at.add(0, 0, abilities.get(i).getValue());
            ServerPlayer player =
                    tank(
                            helper,
                            place,
                            tier == Tier.IRON ? IRON_ARMOR : DIAMOND_ARMOR,
                            tier == Tier.IRON ? 0 : 2);
            player.moveTo(place.x, place.y, place.z, 180, 0);
            player.setYHeadRot(180);
            mobs.add(mob);
            players.add(player);
            damage.put(move, 0.0);
            helper.runAtTickTime(
                    PLAYER_READY,
                    () -> {
                        // Only the ability may hurt, not the mob's own attacks.
                        mob.removeAllGoals(goal -> true);
                        mob.setNoAi(false);
                        mob.setTarget(player);
                        helper.assertTrue(
                                Behaviors.startMove(mob, move) || Behaviors.isAttacking(mob),
                                "starts " + move);
                        // One use only, or a quick one would be counted twice.
                        Cooldowns.start(mob, "move." + move, 1_000_000);
                    });
            helper.onEachTick(() -> {
                // A creeper's own blast isn't the ability's damage, even when the ability lights
                // the fuse.
                if (mob instanceof Creeper creeper) {
                    creeper.setSwellDir(-1);
                }
                // Nothing ticks a test player, so later hits of one ability would not count.
                if (player.invulnerableTime > 0) {
                    player.invulnerableTime--;
                }
                drift(player);
                float lost = player.getMaxHealth() - player.getHealth();
                if (lost > 0 && helper.getTick() > PLAYER_READY) {
                    damage.merge(move, (double) lost, Double::sum);
                    player.setHealth(player.getMaxHealth());
                }
            });
        }
        helper.runAtTickTime(
                PLAYER_READY + LONGEST_ABILITY,
                () -> {
                    LOGGER.info("BALANCE {} abilities: {}", tier.getSerializedName(), damage);
                    players.forEach(
                            player -> helper.getLevel().getServer().getPlayerList().remove(player));
                    mobs.forEach(Mob::discard);
                    for (int i = 0; i < abilities.size(); i++) {
                        BlockPos corner = new BlockPos(i % 2 * ASIDE, LOWEST + i / 2 * APART, 0);
                        floor(helper, corner, Blocks.AIR);
                    }
                    damage.forEach(
                            (move, total) -> helper.assertTrue(total > 0, move + " did no damage"));
                    damage.forEach((move, total) ->
                            helper.assertTrue(
                                    total <= limit + 0.001,
                                    move + " did " + total + ", more than " + limit));
                    helper.succeed();
                });
    }

    private static void everyMove(
            GameTestHelper helper, EntityType<? extends Mob> type, Keyword title, boolean enraged) {
        List<String> moves = new ArrayList<>(Behaviors.moveNames(title));
        moves.removeAll(SKIPPED);
        loadChunks(helper);
        Map<String, Double> damage = new TreeMap<>();
        List<ServerPlayer> players = new ArrayList<>();
        List<Mob> bosses = new ArrayList<>();
        for (int i = 0; i < moves.size(); i++) {
            String move = moves.get(i);
            int height = LOWEST + i * APART;
            floor(helper, height, Blocks.BEDROCK);
            Mob boss = TestMobs.spawnFullSize(helper, type, Tier.NETHER_STAR, title);
            Vec3 at = Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(4, height + 1, 1)));
            boss.moveTo(at.x, at.y, at.z, 0, 0);
            if (enraged) {
                boss.setHealth(boss.getMaxHealth() * 0.3F);
            }
            TestMobs.onlyMoves(boss, title);
            Vec3 place = at.add(0, 0, distance(move, boss));
            ServerPlayer player = tank(helper, place, NETHERITE_ARMOR, 4);
            // Facing it, for the gaze.
            player.moveTo(place.x, place.y, place.z, 180, 0);
            player.setYHeadRot(180);
            bosses.add(boss);
            players.add(player);
            damage.put(move, 0.0);
            helper.runAtTickTime(
                    PLAYER_READY,
                    () -> {
                        // At its tier's size, and looked at.
                        double size =
                                SlopMobAffixes.CONFIG
                                        .get()
                                        .sizes()
                                        .mobs()
                                        .get(AffixedMobs.typeOf(boss).toString())
                                        .get(Tier.NETHER_STAR)
                                        .scale();
                        same(helper, (float) size, boss.getScale(), "size of " + move);
                        double up = boss.getEyeY() - player.getEyeY();
                        float pitch = (float) -Math.toDegrees(Math.atan2(up, place.z - at.z));
                        player.moveTo(place.x, place.y, place.z, 180, pitch);
                        boss.setNoAi(false);
                        boss.setTarget(player);
                        helper.assertTrue(Behaviors.startMove(boss, move), "starts " + move);
                        TestMobs.onlyMoves(boss, title); // or it would use it again
                    });
            helper.onEachTick(() -> {
                if (move.equals("void_pull")) {
                    drift(player);
                }
                float lost = player.getMaxHealth() - player.getHealth();
                if (lost > 0 && helper.getTick() > PLAYER_READY) {
                    damage.merge(move, (double) lost, Double::sum);
                    player.setHealth(player.getMaxHealth());
                }
            });
        }
        helper.runAtTickTime(
                PLAYER_READY + LONGEST_MOVE,
                () -> {
                    LOGGER.info("BALANCE {}{}: {}", title.id(), enraged ? " enraged" : "", damage);
                    players.forEach(
                            player -> helper.getLevel().getServer().getPlayerList().remove(player));
                    bosses.forEach(Mob::discard);
                    for (int i = 0; i < moves.size(); i++) {
                        floor(helper, LOWEST + i * APART, Blocks.AIR);
                    }
                    damage.forEach(
                            (move, total) -> helper.assertTrue(total > 0, move + " did no damage"));
                    damage.forEach((move, total) ->
                            helper.assertTrue(total < 20, move + " did " + total + " damage"));
                    helper.succeed();
                });
    }

    /** As far from the body as these were from the boss at the size its moves are made for. */
    private static double distance(String move, Mob boss) {
        if (move.equals("blood_sigil")) {
            // On its ring, as the star inside has safe gaps.
            double growth = boss.getScale() / Behaviors.designSize(Keywords.ARCHSUMMONER);
            return 6.9 * growth;
        }
        return (MELEE.contains(move) ? CLOSE : AWAY) + boss.getBbWidth() / 2 - 0.35;
    }

    /** Moves it the way a real player's own game would when something shoves it. */
    private static void drift(ServerPlayer player) {
        Vec3 speed = player.getDeltaMovement().multiply(1, 0, 1);
        player.setPos(player.position().add(speed));
        player.setDeltaMovement(speed.scale(0.546)); // what the ground leaves of it
    }

    private static void loadChunks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ChunkPos from = new ChunkPos(helper.absolutePos(new BlockPos(-20, 0, -24)));
        ChunkPos to = new ChunkPos(helper.absolutePos(new BlockPos(16 + ASIDE, 0, 32)));
        for (int x = Math.min(from.x, to.x) - 2; x <= Math.max(from.x, to.x) + 2; x++) {
            for (int z = Math.min(from.z, to.z) - 2; z <= Math.max(from.z, to.z) + 2; z++) {
                level.getChunk(x, z);
                level.setChunkForced(x, z, true);
            }
        }
    }

    private static void floor(GameTestHelper helper, int height, Block block) {
        // Room for a giant and for how far from it players stand.
        for (int x = -14; x <= 22; x++) {
            for (int z = -20; z <= 28; z++) {
                helper.setBlock(new BlockPos(x, height, z), block);
            }
        }
    }

    private static void floor(GameTestHelper helper, BlockPos corner, Block block) {
        for (int x = -6; x <= 14; x++) {
            for (int z = -11; z <= 14; z++) {
                helper.setBlock(corner.offset(x, 0, z), block);
            }
        }
    }

    private static ServerPlayer tank(
            GameTestHelper helper, Vec3 at, List<Item> armor, int protectionLevel) {
        ServerLevel level = helper.getLevel();
        same(helper, Difficulty.NORMAL, level.getDifficulty(), "difficulty");
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new com.mojang.authlib.GameProfile(UUID.randomUUID(), "balance-test"),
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

        Holder<Enchantment> protection =
                level.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT)
                        .getHolderOrThrow(Enchantments.PROTECTION);
        List<EquipmentSlot> slots =
                List.of(
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET);
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = new ItemStack(armor.get(i));
            if (protectionLevel > 0) {
                stack.enchant(protection, protectionLevel);
            }
            player.setItemSlot(slots.get(i), stack);
        }
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
        player.setHealth(player.getMaxHealth());
        same(helper, armor == IRON_ARMOR ? 15 : 20, player.getArmorValue(), "armor");
        return player;
    }
}
