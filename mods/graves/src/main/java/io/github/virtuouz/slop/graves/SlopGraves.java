package io.github.virtuouz.slop.graves;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.graves.impl.Compasses;
import io.github.virtuouz.slop.graves.impl.GraveKeeper;
import io.github.virtuouz.slop.graves.impl.GravesCommand;
import io.github.virtuouz.slop.graves.impl.GravesConfig;
import io.github.virtuouz.slop.graves.impl.Judges;
import io.github.virtuouz.slop.graves.impl.Menu;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopGraves implements ModInitializer {
    public static final String MOD_ID = "slop_graves";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<GravesConfig> CONFIG =
            ConfigFile.register(MOD_ID, GravesConfig.CODEC, GravesConfig.DEFAULT);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        GraveKeeper.register();
        Compasses.register();
        Judges.register();
        Menu.register();
        GravesCommand.register();
    }
}
