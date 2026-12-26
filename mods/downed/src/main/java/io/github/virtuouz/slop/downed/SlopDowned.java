package io.github.virtuouz.slop.downed;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.downed.impl.DownedCommand;
import io.github.virtuouz.slop.downed.impl.DownedConfig;
import io.github.virtuouz.slop.downed.impl.Downs;
import io.github.virtuouz.slop.downed.impl.Hands;
import io.github.virtuouz.slop.downed.impl.Messages;
import io.github.virtuouz.slop.downed.impl.WayFiles;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopDowned implements ModInitializer {
    public static final String MOD_ID = "slop_downed";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<DownedConfig> CONFIG =
            ConfigFile.register(MOD_ID, DownedConfig.CODEC, DownedConfig.DEFAULT);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Messages.register();
        Downs.register();
        Hands.register();
        ResourceManagerHelper.get(PackType.SERVER_DATA)
                .registerReloadListener(WayFiles.ID, WayFiles::new);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> DownedCommand.register(dispatcher));
    }
}
