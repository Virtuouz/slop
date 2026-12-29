package io.github.virtuouz.slop.occupations.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** Count the same rolls with one or four survival players at each saved score. */
public final class SpawnMixGameTest implements FabricGameTest {
    private static final List<String> TIERS =
            List.of("none", "leather", "gold", "iron", "diamond", "netherite", "nether_star");
    private static final int DRAWS = 100_000;

    @GameTest(template = EMPTY_STRUCTURE, batch = "occupation_mix", timeoutTicks = 1200)
    public void mix(GameTestHelper helper) {
        List<ServerPlayer> players = new ArrayList<>();
        try {
            for (int size : List.of(1, 4)) {
                while (players.size() < size) players.add(join(helper, players.size()));
                for (int score : List.of(60, 100, 200, 300)) {
                    for (ServerPlayer player : players) {
                        CompoundTag saved = player.saveWithoutId(new CompoundTag());
                        CompoundTag attachments = saved.getCompound("fabric:attachments");
                        attachments.putDouble("slop_fortune:score", score);
                        saved.put("fabric:attachments", attachments);
                        player.load(saved);
                    }
                    int kind = 0;
                    for (EntityType<? extends Mob> type :
                            List.of(
                                    EntityType.PILLAGER,
                                    EntityType.VINDICATOR,
                                    EntityType.PIGLIN)) {
                        count(helper, type, size, score, 551 + kind++);
                    }
                }
            }
        } finally {
            players.forEach(helper.getLevel().getServer().getPlayerList()::remove);
        }
        helper.succeed();
    }

    private static ServerPlayer join(GameTestHelper helper, int index) {
        var server = helper.getLevel().getServer();
        var cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "mix" + index), false);
        var player =
                new ServerPlayer(
                        server,
                        helper.getLevel(),
                        cookie.gameProfile(),
                        cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        player.setPos(helper.absoluteVec(new Vec3(2, 2, 2)));
        return player;
    }

    private static void count(
            GameTestHelper helper, EntityType<? extends Mob> type, int size, int score, int seed) {
        var level = helper.getLevel();
        for (var reason : List.of(MobSpawnType.NATURAL, MobSpawnType.STRUCTURE)) {
            Mob mob = type.create(level);
            mob.moveTo(helper.absoluteVec(new Vec3(4, 2, 4)));
            mob.getRandom().setSeed(seed);
            mob.finalizeSpawn(
                    level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, null);
            mob.setBaby(false);
            helper.assertTrue(
                    AffixedMobs.isEligible(mob) && Occupied.mayHaveOne(mob), "Ineligible " + type);
            var factors = Fortune.tiers(level, mob).orElseThrow();
            var dice = Fortune.dice().orElseThrow();
            if (reason == MobSpawnType.NATURAL) {
                // Leave this mob without a tier so we can repeat its occupation draw.
                mob.getRandom().setSeed(5189);
                AffixedMobs.onFirstSpawn(mob);
                helper.assertFalse(Mobs.hasTier(mob), "Expected an ordinary mob");
            }
            RandomSource random = RandomSource.create(seed);
            int[] counts = new int[8];
            for (int i = 0; i < DRAWS; i++) {
                int tier = TIERS.indexOf(dice.roll(factors, random));
                counts[tier == 0 && Chances.happens(level, mob, reason, random) ? 7 : tier]++;
            }
            SlopOccupations.LOGGER.info(
                    "mix551 {} {} {} {} {}", size, score, seed, reason, Arrays.toString(counts));
            if (reason == MobSpawnType.NATURAL) {
                double occupied = 100.0 * counts[7] / DRAWS;
                double expected = score == 60 ? 1.64 : score == 100 ? 1.44 : 1.4;
                helper.assertTrue(
                        Math.abs(occupied - expected) < 0.16,
                        "Wild share at " + score + " was " + occupied);
                helper.assertTrue(level.addFreshEntity(mob), "Mob did not enter the world");
                helper.assertTrue(Mobs.ordinaryShare(mob) == 1, "Spawn odds stayed on the mob");
            } else {
                var guard = SlopOccupations.id("guard");
                helper.assertTrue(Occupations.give(mob, guard), "Guard refused");
                helper.assertTrue(level.addFreshEntity(mob), "Mob did not enter the world");
                helper.assertTrue(
                        Occupations.of(mob).orElseThrow().equals(guard) && !Mobs.hasTier(mob),
                        "Place lost its guard");
            }
            mob.discard();
        }
    }
}
