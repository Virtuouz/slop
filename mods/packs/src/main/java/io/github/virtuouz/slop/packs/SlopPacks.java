package io.github.virtuouz.slop.packs;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.packs.impl.Messages;
import io.github.virtuouz.slop.packs.impl.PackInGrave;
import io.github.virtuouz.slop.packs.impl.PackItems;
import io.github.virtuouz.slop.packs.impl.PacksConfig;
import io.github.virtuouz.slop.packs.impl.WornPacks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopPacks implements ModInitializer {
    public static final String MOD_ID = "slop_packs";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<PacksConfig> CONFIG =
            ConfigFile.register(MOD_ID, PacksConfig.CODEC, PacksConfig.DEFAULT);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        PackItems.register();
        WornPacks.register();
        Messages.register();
        if (FabricLoader.getInstance().isModLoaded("slop_graves")) {
            PackInGrave.register();
        }
    }
}
