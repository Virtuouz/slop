package io.github.virtuouz.slop.tooltips.client;

import io.github.virtuouz.slop.tooltips.client.style.Styles;
import io.github.virtuouz.slop.tooltips.impl.Settings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class SlopTooltipsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Styles.listen();
        KeyBindingHelper.registerKeyBinding(DetailsKey.INSTANCE);
        Tooltips.use(
                Settings.load(
                        FabricLoader.getInstance().getConfigDir().resolve("slop_tooltips.json")));
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            ScreenEvents.beforeRender(screen)
                    .register((shown, graphics, mouseX, mouseY, delta) -> Tooltips.newFrame());
            // With shift held some systems turn the wheel sideways.
            ScreenMouseEvents.allowMouseScroll(screen)
                    .register((shown, x, y, horizontal, vertical) ->
                            !Tooltips.scroll(vertical != 0 ? vertical : horizontal));
        });
    }
}
