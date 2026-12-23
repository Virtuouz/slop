package io.github.virtuouz.slop.core.client;

import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.fabricmc.loader.api.FabricLoader;

/** Only loaded when Mod Menu is installed. */
public final class SlopCoreModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        // The screen itself needs Cloth Config. Without it there is no settings button.
        return FabricLoader.getInstance().isModLoaded("cloth-config")
                ? CoreConfigScreen::create
                : parent -> null;
    }
}
