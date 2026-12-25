package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public final class SlopCoreClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        AnvilMarks.register();
        // Vanilla draws a line as long as it is, off the screen if need be. Slop Tooltips wraps.
        if (!FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            TooltipLines.wrapWith(LineWrap::wrap);
        }
    }
}
