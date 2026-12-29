package io.github.virtuouz.slop.vigils;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.vigils.fire.BloodMoon;
import io.github.virtuouz.slop.vigils.fire.BossFires;
import io.github.virtuouz.slop.vigils.fire.EmberItem;
import io.github.virtuouz.slop.vigils.fire.EmberLoot;
import io.github.virtuouz.slop.vigils.fire.Fires;
import io.github.virtuouz.slop.vigils.fire.Known;
import io.github.virtuouz.slop.vigils.fire.Vigil;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import io.github.virtuouz.slop.vigils.net.Messages;
import io.github.virtuouz.slop.vigils.obol.Obol;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopVigils implements ModInitializer {
    public static final String MOD_ID = "slop_vigils";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<VigilsConfig> CONFIG =
            ConfigFile.register(MOD_ID, VigilsConfig.CODEC, VigilsConfig.DEFAULT);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Vigil.register();
        EmberItem.register();
        EmberLoot.register();
        BossFires.register();
        Known.register();
        Fires.register();
        BloodMoon.register();
        Messages.register();
        Journeys.register();
        Obol.register();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> VigilsCommand.register(dispatcher));
    }
}
