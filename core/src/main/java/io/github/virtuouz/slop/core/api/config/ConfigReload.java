package io.github.virtuouz.slop.core.api.config;

import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.EventFactory;
import net.minecraft.commands.CommandSourceStack;

/**
 * {@code /slop reload} has read every {@link ConfigFile} again. For settings a mod keeps in files
 * of another kind.
 */
public interface ConfigReload {
    Event<ConfigReload> EVENT =
            EventFactory.createArrayBacked(
                    ConfigReload.class,
                    listeners ->
                            source -> {
                                for (ConfigReload listener : listeners) {
                                    listener.reloaded(source);
                                }
                            });

    /**
     * @param source who asked for it, to be told of mistakes
     */
    void reloaded(CommandSourceStack source);
}
