package io.github.virtuouz.slop.fortune.impl;

import com.mojang.authlib.GameProfile;
import io.github.virtuouz.slop.core.api.fortune.SharedPlace;
import io.github.virtuouz.slop.fortune.SlopFortune;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.pieces.PiecesContainer;
import net.minecraft.world.level.levelgen.structure.structures.DesertPyramidPiece;

/** Scores of players and groups, without any other mod. Each has a batch, to be alone there. */
public final class PlayersGameTest implements FabricGameTest {
    private static final int DAY = 24_000;

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_scale")
    public void vanillaGearStandsOnTheScale(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(0);
            Party.near(helper, "Nothing", Players.worn(player), 40, 0.01);
            Party.wear(player, Party.IRON);
            Party.near(helper, "Iron", Players.worn(player), 100, 0.01);
            Party.wear(player, Party.NETHERITE);
            Party.near(helper, "Netherite", Players.worn(player), 133, 0.5);
            // The best weapon of the hotbar counts, whatever is in the hand.
            player.getInventory().selected = 4;
            Party.near(helper, "Another slot", Players.worn(player), 133, 0.5);
            player.getInventory().setItem(20, player.getInventory().removeItemNoUpdate(0));
            Party.near(helper, "Without weapon", Players.worn(player), 0.4 * 40 + 0.6 * 133, 0.5);
            Party.wear(player, Party.NETHERITE);
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                enchantFully(helper, player.getItemBySlot(slot));
            }
            // Enchanting makes a player stronger, not the mobs or the finds.
            Party.near(helper, "Enchanted", Players.worn(player), 133, 0.5);
            // A server may still have them count.
            FortuneConfig before = SlopFortune.CONFIG.get();
            try {
                SlopFortune.CONFIG.save(counting(20, 2.5));
                double full = Players.worn(player) - 133;
                helper.assertTrue(full > 25 && full <= 30.5, "Enchantments add " + full);
            } finally {
                SlopFortune.CONFIG.save(before);
            }
        }
        helper.succeed();
    }

    private static FortuneConfig counting(double strong, double other) {
        FortuneConfig d = FortuneConfig.DEFAULT;
        return new FortuneConfig(
                d.version(),
                d.loot(),
                d.mobs(),
                d.weaponPercent(),
                d.emptySlot(),
                strong,
                other,
                d.mostEnchantment(),
                d.fallMinutes(),
                d.nearbyBlocks(),
                d.farBlocks());
    }

    /** Everything that fits and goes together, at its highest level. */
    private static void enchantFully(GameTestHelper helper, ItemStack stack) {
        if (stack.isEmpty()) {
            return;
        }
        var all = helper.getLevel().registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        ItemEnchantments.Mutable chosen = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        for (String name :
                List.of(
                        "sharpness",
                        "protection",
                        "looting",
                        "unbreaking",
                        "mending",
                        "fire_aspect",
                        "knockback",
                        "respiration",
                        "aqua_affinity",
                        "feather_falling",
                        "depth_strider",
                        "swift_sneak",
                        "thorns")) {
            var enchantment =
                    all.getHolder(ResourceLocation.withDefaultNamespace(name)).orElseThrow();
            if (enchantment.value().canEnchant(stack)) {
                chosen.set(enchantment, enchantment.value().getMaxLevel());
            }
        }
        EnchantmentHelper.setEnchantments(stack, chosen.toImmutable());
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_fall")
    public void aScoreRisesAtOnceAndFallsSlowly(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(0, Party.NETHERITE);
            Players.update(player, 0);
            Party.near(helper, "Dressed", Players.score(player), 133, 0.5);
            // Undressing, or a worse weapon, gains nothing for the next chest or mob.
            Party.wear(player);
            Players.update(player, 20);
            helper.assertTrue(Players.score(player) > 132, "Fell to " + Players.score(player));
            for (int ticks = 20; ticks < DAY / 4; ticks += 20) {
                Players.update(player, 20);
            }
            Party.near(helper, "A quarter", Players.score(player), 40 + 93 * Math.exp(-0.75), 0.5);
            for (int ticks = DAY / 4; ticks < DAY; ticks += 20) {
                Players.update(player, 20);
            }
            Party.near(helper, "A day", Players.score(player), 40 + 93 * Math.exp(-3), 0.5);
            Party.wear(player, Party.NETHERITE);
            Players.update(player, 0);
            Party.near(helper, "Dressed again", Players.score(player), 133, 0.5);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_death")
    public void aScoreSurvivesLeavingButNotLosingEverything(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerPlayer player = party.join(0, Party.NETHERITE);
            GameProfile profile = player.getGameProfile();
            Players.update(player, 0);
            Party.wear(player);
            party.leave(player);
            player = party.join(profile);
            Party.near(helper, "Back", Players.score(player), 133, 1);
            var list = helper.getLevel().getServer().getPlayerList();
            // Through the portal of the End, which makes a new player too.
            player = list.respawn(player, true, Entity.RemovalReason.CHANGED_DIMENSION);
            Party.near(helper, "From the End", Players.score(player), 133, 1);
            player.kill();
            player = list.respawn(player, false, Entity.RemovalReason.KILLED);
            Party.near(helper, "After a death", Players.score(player), 40, 0.5);
            Party.wear(player, Party.NETHERITE);
            Players.update(player, 0);
            Party.near(helper, "With it all again", Players.score(player), 133, 0.5);
            list.remove(player);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_group")
    public void whoeverIsNearCountsTogether(GameTestHelper helper) {
        try (Party party = new Party(helper)) {
            ServerLevel level = helper.getLevel();
            ServerPlayer strong = party.join(0, Party.NETHERITE);
            ServerPlayer weak = party.join(60, Party.IRON);
            ServerPlayer away = party.join(100);
            List.of(strong, weak, away).forEach(player -> Players.update(player, 0));
            Party.near(helper, "Two", average(strong), (133 + 100) / 2.0, 0.5);
            // A mob goes by the one closest to it, and those around that one.
            var mob = strong.position().add(-40, 0, 0);
            Party.near(
                    helper,
                    "A mob",
                    Players.average(Players.group(level, mob, null)).orElseThrow(),
                    116.5,
                    0.5);
            helper.assertTrue(
                    Players.group(level, strong.position().add(-600, 0, 0), null).isEmpty(),
                    "Nobody is that near");
            weak.setGameMode(GameType.SPECTATOR);
            Party.near(helper, "A spectator", average(strong), 133, 0.5);
            weak.setGameMode(GameType.CREATIVE);
            Party.near(helper, "Creative", average(strong), 133, 0.5);
            helper.assertTrue(
                    new Odds().tiers(level, strong.blockPosition(), MobSpawnType.SPAWNER).isEmpty(),
                    "Spawners follow nobody");
            double iron =
                    new Odds()
                            .tiers(level, strong.blockPosition(), MobSpawnType.NATURAL)
                            .orElseThrow()
                            .applyAsDouble("iron");
            Party.near(helper, "Iron mobs", iron * 3, 10, 0.2);
        }
        helper.succeed();
    }

    private static double average(ServerPlayer player) {
        return Players.average(Players.group(player.serverLevel(), player.position(), player))
                .orElseThrow();
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "fortune_place")
    public void everybodyInALargePlaceCountsTogether(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        try (Party party = new Party(helper)) {
            ServerPlayer strong = party.join(5, Party.NETHERITE);
            ServerPlayer far = party.join(125);
            // Outside of the walls, but only few blocks from the first.
            ServerPlayer outside = party.join(-10);
            BlockPos at = strong.blockPosition().offset(-5, 0, -5);
            BlockPos yard = at.offset(60, 1, 5);
            castle(
                    level,
                    at,
                    at.east(110),
                    List.of(
                            strong.blockPosition(),
                            far.blockPosition(),
                            outside.blockPosition(),
                            yard));
            List.of(strong, far, outside).forEach(player -> Players.update(player, 0));
            helper.assertTrue(
                    SharedPlace.at(level, yard).isPresent(), "The yard between the towers");
            helper.assertTrue(Players.place(strong).isPresent(), "In the castle");
            helper.assertTrue(Players.place(outside).isEmpty(), "Before the walls");
            Party.near(helper, "Both ends", average(strong), (133 + 40) / 2.0, 0.5);
            Party.near(helper, "The other end", average(far), (133 + 40) / 2.0, 0.5);
            // A mob in the yard, where the one outside may be closer.
            Party.near(
                    helper,
                    "A mob inside",
                    Players.average(Players.group(level, at.offset(1, 1, 5).getCenter(), null))
                            .orElseThrow(),
                    86.5,
                    0.5);
        }
        helper.succeed();
    }

    /** Two towers with nothing but a yard between them. */
    private static void castle(
            ServerLevel level, BlockPos one, BlockPos two, List<BlockPos> spots) {
        Structure structure =
                level.registryAccess()
                        .registryOrThrow(Registries.STRUCTURE)
                        .getOrThrow(
                                ResourceKey.create(
                                        Registries.STRUCTURE,
                                        ResourceLocation.parse("slop_fortune_test:castle")));
        ChunkPos chunk = new ChunkPos(one);
        var pieces =
                List.of(one, two).stream()
                        .map(pos ->
                                (StructurePiece)
                                        new DesertPyramidPiece(
                                                level.random, pos.getX(), pos.getZ()))
                        .toList();
        pieces.forEach(piece -> piece.move(0, one.getY() - 64 - 2, 0));
        StructureStart start = new StructureStart(structure, chunk, 0, new PiecesContainer(pieces));
        level.getChunk(chunk.x, chunk.z).setStartForStructure(structure, start);
        for (BlockPos spot : spots) {
            level.getChunk(spot).addReferenceForStructure(structure, chunk.toLong());
        }
    }
}
