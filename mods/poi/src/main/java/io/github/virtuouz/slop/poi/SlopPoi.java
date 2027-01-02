package io.github.virtuouz.slop.poi;

import io.github.virtuouz.slop.poi.impl.FittingLoot;
import io.github.virtuouz.slop.poi.impl.PoiRegistries;
import io.github.virtuouz.slop.poi.impl.Settings;
import io.github.virtuouz.slop.poi.locate.LocateCommand;
import io.github.virtuouz.slop.poi.planner.Catalog;
import io.github.virtuouz.slop.poi.review.PoiCommands;
import io.github.virtuouz.slop.poi.world.PoiWorld;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopPoi implements ModInitializer {
    public static final String MOD_ID = "slop_poi";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static volatile Settings settings = Settings.DEFAULTS;
    private static volatile Catalog catalog = Catalog.empty();

    @Override
    public void onInitialize() {
        PoiRegistries.register();
        FittingLoot.register();
        PoiWorld.register();
        PoiCommands.register();
        LocateCommand.register();
        loadSettings();
        // Before the first chunks are made, so that places can be planned in them.
        ServerLifecycleEvents.SERVER_STARTING.register(SlopPoi::read);
        // The settings, loot tables and tags can change with /reload. The other files can't.
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            loadSettings();
            read(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> catalog = Catalog.empty());
    }

    public static Settings settings() {
        return settings;
    }

    /** The places of the running server. Includes those the settings leave out. */
    public static Catalog catalog() {
        return catalog;
    }

    private static void loadSettings() {
        settings =
                Settings.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
    }

    private static void read(MinecraftServer server) {
        PoiRegistries.Read read = PoiRegistries.read(server);
        read.problems().forEach(problem -> LOGGER.warn("{}", problem.describe()));
        catalog = read.catalog();
        settings.leftOut().stream()
                .filter(poi -> catalog.recipe(poi).isEmpty())
                .forEach(poi -> LOGGER.warn("left_out in the settings: there is no {}", poi));
        LOGGER.info(
                "{} of {} places can be built",
                catalog.recipes().keySet().stream().filter(settings::allows).count(),
                catalog.recipes().size());
    }
}
