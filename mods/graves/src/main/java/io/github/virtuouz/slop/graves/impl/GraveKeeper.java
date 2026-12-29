package io.github.virtuouz.slop.graves.impl;

import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Everything that happens to graves by itself. */
public final class GraveKeeper {
    private static final Perf.Part PERF = Perf.part(SlopGraves.MOD_ID, "graves");
    private static final int SECOND = 20;
    private static final int GROUND_EVERY = 5;

    private GraveKeeper() {}

    public static void register() {
        Messages.register();
        DealMessages.register();
        Moves.register();
        Ground.register();
        Popping.register();
        LostItems.register();
        ServerLifecycleEvents.SERVER_STARTED.register(GraveStore::of);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            GraveStore.forget();
            Deals.forget();
            Visits.forget();
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            GraveStore store = GraveStore.of(server);
            store.joined(handler.player);
            Popping.tellSaved(store, handler.player);
            Visits.expect(handler.player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((before, player, alive) -> {
            if (!alive) {
                Visits.expect(player);
            }
        });
        ServerLifecycleEvents.AFTER_SAVE.register((server, flush, force) -> saved(server));
        EntityTrackingEvents.START_TRACKING.register(Sorrow::startTracking);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registries, environment) -> SorrowCommand.register(dispatcher));
        ServerEntityEvents.ENTITY_LOAD.register(Popping::loaded);
        ServerEntityEvents.ENTITY_UNLOAD.register(Popping::gone);
        ServerTickEvents.END_SERVER_TICK.register(PERF.server(GraveKeeper::tick));
    }

    /** The world is saved after its players, and with it the host of a singleplayer world. */
    private static void saved(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Long done = Moves.done(player);
            if (done != null) {
                GraveStore.of(server).confirm(player.getUUID(), done);
            }
        }
    }

    static void tick(MinecraftServer server) {
        int tick = server.getTickCount();
        if (tick % GROUND_EVERY == 0) {
            server.getPlayerList().getPlayers().forEach(Ground::look);
        }
        if (tick % SECOND == 0) {
            Deals.look(server);
            Visits.look(server);
        }
        GraveStore store = GraveStore.of(server);
        store.falling().keySet().removeIf(id -> store.find(id) == null);
        for (GraveRecord grave : store.all()) {
            if (!grave.inWorld()) {
                continue;
            }
            if (grave.state() == State.STANDING) {
                run(store, grave);
            }
            ServerLevel level = server.getLevel(grave.level());
            if (level == null) {
                continue;
            }
            if (Popping.falls(store, level, grave, tick)) {
                continue;
            }
            if (Math.floorMod(tick + grave.id().hashCode(), SECOND) == 0) {
                look(store, level, grave.id());
            }
            if (store.bodies().isShown(grave.id())) {
                double left = (double) store.clocks().left(grave) / Math.max(1, grave.whole());
                Look.burn(level, grave.pos(), left, tick);
            }
        }
    }

    private static boolean isRunning(GraveStore store, GraveRecord grave) {
        return grave.state() == State.STANDING
                && store.server().getPlayerList().getPlayer(grave.owner()) != null;
    }

    /** One tick less, if the owner plays. */
    static void run(GraveStore store, GraveRecord grave) {
        int left = store.clocks().left(grave);
        if (left > 0 && isRunning(store, grave)) {
            store.clocks().set(grave.id(), --left);
        }
        // An unconfirmed death could still turn out not to have happened.
        if (left <= 0 && store.isConfirmed(grave)) {
            Popping.timeUp(store, grave);
        }
    }

    /** Once a second. */
    static void look(GraveStore store, ServerLevel level, UUID id) {
        GraveRecord grave = store.find(id);
        if (grave == null || !grave.inWorld() || store.falling().containsKey(id)) {
            return;
        }
        if (grave.state() != State.STANDING) {
            Popping.look(store, level, grave);
            grave = store.find(id);
            if (store.falling().containsKey(id)
                    || grave == null
                    || !grave.inWorld()
                    || grave.state() == State.POPPING) {
                return;
            }
        }
        Vec3 pos = Places.still(level, grave.pos());
        if (!pos.equals(grave.pos())) {
            GraveRecord moved = grave.at(pos);
            if (store.put(moved)) {
                grave = moved;
            }
        }
        store.bodies().show(level, grave, store.clocks().left(grave), isRunning(store, grave));
    }
}
