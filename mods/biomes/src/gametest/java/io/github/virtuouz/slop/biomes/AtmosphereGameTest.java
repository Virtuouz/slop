package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.api.BiomeEvents;
import io.github.virtuouz.slop.biomes.atmosphere.AtmosphereMessage;
import io.github.virtuouz.slop.biomes.data.Atmosphere;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public final class AtmosphereGameTest implements FabricGameTest {
    private static final ResourceLocation WOOD =
            ResourceLocation.parse("slop_biomes_example:grey_wood");
    private static final ResourceLocation MOOR =
            ResourceLocation.parse("slop_biomes_example:grey_moor");

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOptionalMessageCarriesOnlyTheAdditions(GameTestHelper helper) {
        AtmosphereMessage message =
                AtmosphereMessage.of(helper.getLevel().registryAccess(), AtmosphereMessage.TYPE);
        ByteBuf bytes = Unpooled.buffer();
        try {
            AtmosphereMessage.CODEC.encode(bytes, message);
            AtmosphereMessage read = AtmosphereMessage.CODEC.decode(bytes);
            Map<ResourceLocation, Atmosphere> expected =
                    Map.of(
                            ResourceLocation.parse("slop_biomes:greybeard_wood"),
                            new Atmosphere(0.28F, Optional.empty(), 0, 0),
                            WOOD,
                            new Atmosphere(0.75F, Optional.empty(), 0.45F, 0.7F),
                            MOOR,
                            new Atmosphere(0.75F, Optional.of(90), 0.45F, 0.7F));
            var legacy =
                    AtmosphereMessage.of(
                            helper.getLevel().registryAccess(), AtmosphereMessage.LEGACY);
            helper.assertTrue(legacy.biomes().equals(expected), "Sent to older client " + legacy);
            var current = new java.util.HashMap<>(expected);
            current.put(
                    ResourceLocation.parse("slop_biomes:red_steppe"),
                    new Atmosphere(-0.75F, Optional.empty(), 0, 0));
            helper.assertTrue(read.biomes().equals(current), "Sent " + read);
        } finally {
            bytes.release();
        }
        helper.succeed();
    }

    private record Visit(UUID player, ResourceLocation biome) {}

    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void firstVisitsStayWithEachPlayer(GameTestHelper helper) {
        var biomes = helper.getLevel().registryAccess().registryOrThrow(Registries.BIOME);
        Holder<Biome> wood = biomes.getHolder(WOOD).orElseThrow();
        Holder<Biome> plains = biomes.getHolderOrThrow(Biomes.PLAINS);
        PlayerList players = helper.getLevel().getServer().getPlayerList();
        ServerPlayer first = helper.makeMockServerPlayerInLevel();
        ServerPlayer second = helper.makeMockServerPlayerInLevel();
        UUID one = first.getUUID();
        UUID two = second.getUUID();
        List<Visit> heard = new ArrayList<>();
        BiomeEvents.FIRST_VISIT.register((player, biome) -> {
            if (player.getUUID().equals(one) || player.getUUID().equals(two)) {
                heard.add(new Visit(player.getUUID(), biome.unwrapKey().orElseThrow().location()));
            }
        });
        try {
            Visits.enter(first, wood);
            Visits.enter(first, wood);
            Visits.enter(first, plains);
            Visits.enter(first, wood);
            Visits.enter(second, wood);
            first = players.respawn(first, false, Entity.RemovalReason.KILLED);
            Visits.enter(first, wood);
            CompoundTag saved = first.saveWithoutId(new CompoundTag());
            ServerPlayer loaded =
                    new ServerPlayer(
                            helper.getLevel().getServer(),
                            helper.getLevel(),
                            first.getGameProfile(),
                            first.clientInformation());
            loaded.load(saved);
            Visits.enter(loaded, plains);
            Visits.enter(loaded, biomes.getHolder(MOOR).orElseThrow());
            helper.assertTrue(
                    heard.equals(
                            List.of(
                                    new Visit(one, WOOD), new Visit(one, Biomes.PLAINS.location()),
                                    new Visit(two, WOOD), new Visit(one, MOOR))),
                    "Heard " + heard);
        } finally {
            players.remove(first);
            players.remove(second);
        }
        helper.succeed();
    }
}
