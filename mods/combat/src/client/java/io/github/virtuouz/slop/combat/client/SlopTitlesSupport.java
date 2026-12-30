package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.net.StaggerMessage;
import io.github.virtuouz.slop.titles.client.api.ClientTitles;
import java.util.UUID;

/**
 * Stagger inside the boss bars of Slop Titles, which has room for it. Only load this class if that
 * mod is there.
 */
final class SlopTitlesSupport {
    private SlopTitlesSupport() {}

    static void register() {
        ClientTitles.secondBars(SlopTitlesSupport::stagger);
        ClientStagger.leaveTo(
                new ClientStagger.OtherBars() {
                    @Override
                    public boolean draws(UUID bossBar) {
                        return ClientTitles.isStyled(bossBar);
                    }

                    @Override
                    public int end() {
                        return ClientTitles.bossBarsEnd();
                    }
                });
    }

    private static ClientTitles.SecondBar stagger(UUID bossBar) {
        StaggerMessage message = ClientStagger.of(bossBar);
        return message == null
                ? null
                : new ClientTitles.SecondBar(
                        message.state() == StaggerMessage.State.LOCKED
                                ? ClientTitles.SecondBar.LOCKED
                                : message.filled() / (float) StaggerMessage.STEPS,
                        message.state() == StaggerMessage.State.FULL);
    }
}
