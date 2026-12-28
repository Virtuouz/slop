package io.github.virtuouz.slop.biomes;

import io.github.virtuouz.slop.biomes.assemble.Assembler;
import io.github.virtuouz.slop.biomes.atmosphere.AtmosphereMessage;
import io.github.virtuouz.slop.biomes.data.Problem;
import io.github.virtuouz.slop.biomes.layer.MapRecord;
import io.github.virtuouz.slop.biomes.life.CoreLife;
import io.github.virtuouz.slop.biomes.review.BiomeCommands;
import io.github.virtuouz.slop.biomes.world.CorePlaces;
import io.github.virtuouz.slop.biomes.world.OwnBiome;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopBiomes implements ModInitializer {
    public static final String MOD_ID = "slop_biomes";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile Settings settings = Settings.DEFAULTS;

    @Override
    public void onInitialize() {
        BiomeCommands.register();
        AtmosphereMessage.register();
        Visits.register();
        CoreLife.register();
        CorePlaces.register();
        // Before the levels are made. Not on /reload: a map never changes while the world runs.
        ServerLifecycleEvents.SERVER_STARTING.register(server -> {
            loadSettings();
            checkSettings(server);
        });
        ServerLifecycleEvents.SERVER_STARTED.register(MapRecord::check);
        ResourceManagerHelper.registerBuiltinResourcePack(
                ResourceLocation.fromNamespaceAndPath(MOD_ID, "example"),
                FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
                Component.literal("Slop Biomes: example"),
                ResourcePackActivationType.NORMAL);
    }

    public static Settings settings() {
        return settings;
    }

    /** Our biomes that new land may get, by the files and the settings. */
    public static List<OwnBiome> placeable(RegistryAccess access) {
        Settings now = settings;
        return all(access).stream()
                .filter(own -> own.whole() && now.allows(own.id().toString()))
                .toList();
    }

    /** Every biome made from files, also those with mistakes, which are only stand-ins. */
    public static List<OwnBiome> all(RegistryAccess access) {
        Registry<Biome> biomes = access.registryOrThrow(Registries.BIOME);
        return biomes.stream()
                .flatMap(biome -> OwnBiome.of(biome).stream())
                .sorted((a, b) -> a.id().compareTo(b.id()))
                .toList();
    }

    /** What the log says once the biomes have joined the registry. */
    public static void report(Assembler.Result result) {
        for (Problem problem : result.problems()) {
            LOGGER.warn("{}", problem.describe());
        }
        long whole = result.biomes().values().stream().filter(made -> made.own().whole()).count();
        if (result.biomes().isEmpty()) {
            return;
        }
        LOGGER.info("{} of {} biomes from files can be used", whole, result.biomes().size());
    }

    private static void loadSettings() {
        settings =
                Settings.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
    }

    private static void checkSettings(MinecraftServer server) {
        List<String> known =
                all(server.registryAccess()).stream().map(own -> own.id().toString()).toList();
        settings.leftOut().stream()
                .filter(id -> !known.contains(id))
                .forEach(id -> LOGGER.warn("left_out in the settings: there is no {}", id));
    }
}
