package io.github.virtuouz.slop.mobaffixes.test;

import static io.github.virtuouz.slop.mobaffixes.test.TestMobs.same;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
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
 * Protection IV netherite who just stands there. No move may take all of their health.
 */
public final class MoveBalanceGameTest implements FabricGameTest {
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
            ServerPlayer player = tank(helper, place);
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
        ChunkPos to = new ChunkPos(helper.absolutePos(new BlockPos(28, 0, 32)));
        for (int x = Math.min(from.x, to.x) - 2; x <= Math.max(from.x, to.x) + 2; x++) {
            for (int z = Math.min(from.z, to.z) - 2; z <= Math.max(from.z, to.z) + 2; z++) {
                level.getChunk(x, z);
                level.setChunkForced(x, z, true);
            }
        }
    }

    private static void floor(GameTestHelper helper, int height, Block block) {
        for (int x = -14; x <= 22; x++) {
            for (int z = -20; z <= 28; z++) {
                helper.setBlock(new BlockPos(x, height, z), block);
            }
        }
    }

    private static ServerPlayer tank(GameTestHelper helper, Vec3 at) {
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
        wear(player, EquipmentSlot.HEAD, Items.NETHERITE_HELMET, protection);
        wear(player, EquipmentSlot.CHEST, Items.NETHERITE_CHESTPLATE, protection);
        wear(player, EquipmentSlot.LEGS, Items.NETHERITE_LEGGINGS, protection);
        wear(player, EquipmentSlot.FEET, Items.NETHERITE_BOOTS, protection);
        // Nobody ticks a test player's equipment, so its armor is counted once here.
        player.doTick();
        player.teleportTo(level, at.x, at.y, at.z, 0, 0);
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
}
