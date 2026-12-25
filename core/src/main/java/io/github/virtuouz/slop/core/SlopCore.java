package io.github.virtuouz.slop.core;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.impl.DragonMemory;
import io.github.virtuouz.slop.core.impl.FactRules;
import io.github.virtuouz.slop.core.impl.GateRules;
import io.github.virtuouz.slop.core.impl.SlopCommand;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.server.packs.PackType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopCore implements ModInitializer {
    public static final String MOD_ID = "slop_core";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final ConfigFile<CoreConfig> CONFIG =
            ConfigFile.register(MOD_ID, CoreConfig.CODEC, CoreConfig.DEFAULT);

    @Override
    public void onInitialize() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SlopCommand.register(dispatcher));
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new FactRules());
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new GateRules());
        DragonMemory.register();
    }
}
