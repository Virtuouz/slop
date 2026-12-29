package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.config.ConfigFile;
import io.github.virtuouz.slop.core.api.config.ConfigReload;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import io.github.virtuouz.slop.core.api.memory.Signals;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopEvents implements ModInitializer {
    static final Logger LOG = LoggerFactory.getLogger("slop_events");
    static ConfigFile<EventSettings> CONFIG;

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_events", path);
    }

    @Override
    public void onInitialize() {
        CONFIG =
                ConfigFile.register(
                        "slop_events",
                        EventSettings.CODEC,
                        EventSettings.DEFAULTS,
                        EventSettings.UPGRADE);
        Waves.register();
        Figure.register();
        EventActions.register(id("lantern_line"), LanternLine::read);
        EventActions.register(id("host"), Host::read);
        EventActions.register(id("buried_bell"), BuriedBell::read);
        EventActions.register(id("borrowed_face"), BorrowedFace::read);
        EventActions.register(id("second_campfire"), SecondCampfire::read);
        WorldEvents.offer(
                (level, event, pos) -> EventBook.of(level.getServer()).running(level, event, pos));
        ServerLifecycleEvents.SERVER_STARTED.register(EventBook::of);
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) EventBook.of(server).reload();
        });
        ConfigReload.EVENT.register(source -> EventBook.of(source.getServer()).reload());
        ServerTickEvents.START_SERVER_TICK.register(server -> EventBook.of(server).wakeSleepers());
        ServerTickEvents.END_SERVER_TICK.register(server -> EventBook.of(server).tick());
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> EventBook.of(server).shutdown());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> EventBook.forgetReports());
        Signals.SENT.register((server, signal) -> EventBook.of(server).signal(signal));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (taken > 0 && !blocked) fought(entity, source);
        });
        ServerPlayConnectionEvents.JOIN.register(
                (handler, sender, server) -> EventBook.of(server).director.protect(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) ->
                EventBook.of(player.serverLevel().getServer()).director.protect(player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            fought(entity, source);
            if (entity instanceof ServerPlayer player)
                EventBook.of(player.serverLevel().getServer()).director.protect(player);
        });
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registry, environment) -> EventCommands.register(dispatcher));
    }

    private static void fought(LivingEntity entity, DamageSource source) {
        var owner = ((EventMob) entity).slopEvents$owner();
        if (owner != null && source.getEntity() instanceof ServerPlayer player)
            EventBook.of(player.serverLevel().getServer()).fought(owner, player);
    }
}
