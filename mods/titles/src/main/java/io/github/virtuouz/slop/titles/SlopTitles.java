package io.github.virtuouz.slop.titles;

import io.github.virtuouz.slop.titles.impl.ServerTitles;
import io.github.virtuouz.slop.titles.impl.TitlesCommand;
import io.github.virtuouz.slop.titles.impl.net.BarMessage;
import io.github.virtuouz.slop.titles.impl.net.ShowMessage;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;

public final class SlopTitles implements ModInitializer {
    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(ShowMessage.TYPE, ShowMessage.STREAM_CODEC);
        PayloadTypeRegistry.playS2C().register(BarMessage.TYPE, BarMessage.STREAM_CODEC);
        ServerTitles.start();
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registries, side) -> TitlesCommand.register(dispatcher, registries));
    }
}
