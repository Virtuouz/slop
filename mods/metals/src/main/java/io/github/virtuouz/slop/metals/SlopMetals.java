package io.github.virtuouz.slop.metals;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.metals.impl.Chain;
import io.github.virtuouz.slop.metals.impl.Heat;
import io.github.virtuouz.slop.metals.impl.Metal;
import io.github.virtuouz.slop.metals.impl.MetalContent;
import io.github.virtuouz.slop.metals.impl.MetalRecipes;
import io.github.virtuouz.slop.metals.impl.MetalsConfig;
import io.github.virtuouz.slop.metals.impl.MetalsSettings;
import io.github.virtuouz.slop.metals.impl.OreFeatures;
import io.github.virtuouz.slop.metals.impl.WrongPickaxe;
import io.github.virtuouz.slop.metals.impl.anvil.Anvils;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopMetals implements ModInitializer {
    public static final String MOD_ID = "slop_metals";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<MetalsConfig> CONFIG =
            ConfigFile.register(MOD_ID, MetalsConfig.CODEC, MetalsConfig.DEFAULT);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        MetalContent.register();
        Metal.register();
        MetalsSettings.register();
        Chain.register();
        Heat.register();
        MetalRecipes.register();
        Anvils.register();
        WrongPickaxe.register();
        OreFeatures.register();
    }
}
