package io.github.virtuouz.slop.fortune;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.fortune.impl.FortuneCommand;
import io.github.virtuouz.slop.fortune.impl.FortuneConfig;
import io.github.virtuouz.slop.fortune.impl.FortuneFiles;
import io.github.virtuouz.slop.fortune.impl.Odds;
import io.github.virtuouz.slop.fortune.impl.Players;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopFortune implements ModInitializer {
    public static final String MOD_ID = "slop_fortune";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<FortuneConfig> CONFIG =
            ConfigFile.register(
                    MOD_ID, FortuneConfig.CODEC, FortuneConfig.DEFAULT, FortuneConfig.UPGRADE);

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Players.register();
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FortuneFiles());
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> FortuneCommand.register(dispatcher));
        Fortune.provide(new Odds());
    }
}
