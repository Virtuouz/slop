package io.github.virtuouz.slop.armor;

import io.github.virtuouz.slop.armor.impl.ArmorSetup;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopArmor implements ModInitializer {
    public static final String MOD_ID = "slop_armor";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ArmorSetup.register();
    }
}
