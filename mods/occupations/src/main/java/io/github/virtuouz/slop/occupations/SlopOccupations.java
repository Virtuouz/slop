package io.github.virtuouz.slop.occupations;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.occupations.impl.LookSettings;
import io.github.virtuouz.slop.occupations.impl.OccupationCommand;
import io.github.virtuouz.slop.occupations.impl.OccupationConfig;
import io.github.virtuouz.slop.occupations.impl.OccupationFiles;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import io.github.virtuouz.slop.occupations.impl.Ranks;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopOccupations implements ModInitializer {
    public static final String MOD_ID = "slop_occupations";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<OccupationConfig> CONFIG =
            ConfigFile.register(
                    MOD_ID,
                    OccupationConfig.CODEC,
                    OccupationConfig.DEFAULT,
                    OccupationConfig.UPGRADE);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(new OccupationFiles());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new Ranks());
        Occupied.register();
        LookSettings.register();
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                OccupationCommand.register(dispatcher, access));
    }
}
