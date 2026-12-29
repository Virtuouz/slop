package io.github.virtuouz.slop.vigils.client;

import io.github.virtuouz.slop.vigils.client.fire.Fireside;
import io.github.virtuouz.slop.vigils.client.journey.ClientJourneys;
import io.github.virtuouz.slop.vigils.client.screen.ObolScreen;
import io.github.virtuouz.slop.vigils.client.screen.VigilScreen;
import io.github.virtuouz.slop.vigils.client.screen.VisitorCard;
import net.fabricmc.api.ClientModInitializer;

public final class SlopVigilsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Fireside.register();
        ClientJourneys.register();
        VigilScreen.register();
        ObolScreen.register();
        VisitorCard.register();
    }
}
