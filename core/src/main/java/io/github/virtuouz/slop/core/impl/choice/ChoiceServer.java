package io.github.virtuouz.slop.core.impl.choice;

import io.github.virtuouz.slop.core.api.choice.ChoiceRow;
import io.github.virtuouz.slop.core.api.choice.Choices.Provider;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.impl.Guard;
import io.github.virtuouz.slop.core.impl.choice.ChoiceUpdate.View;
import io.github.virtuouz.slop.core.mixin.CombatTrackerAccessor;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.CombatTracker;
import net.minecraft.world.damagesource.DamageSource;

public final class ChoiceServer {
    private static final Map<ResourceLocation, Provider> PROVIDERS = new TreeMap<>();
    private static final List<Predicate<ServerPlayer>> FIGHTS = new ArrayList<>();
    private static final Map<ServerPlayer, Integer> STRUCK = new WeakHashMap<>();
    private static final Map<ServerGamePacketListenerImpl, View> SENT = new WeakHashMap<>();
    private static final Map<ServerGamePacketListenerImpl, Integer> REPLIES = new WeakHashMap<>();

    private ChoiceServer() {}

    public static void add(ResourceLocation id, Provider provider) {
        if (PROVIDERS.putIfAbsent(id, provider) != null) {
            throw new IllegalStateException("There is already a choice provider " + id);
        }
    }

    public static boolean enabled() {
        return !PROVIDERS.isEmpty();
    }

    public static void fightingWhen(Predicate<ServerPlayer> rule) {
        FIGHTS.add(rule);
    }

    public static boolean locked(ServerPlayer player) {
        Integer last = STRUCK.get(player);
        return ((CombatTrackerAccessor) player.getCombatTracker()).slopCore$inCombat()
                || last != null && player.tickCount - last <= CombatTracker.RESET_COMBAT_STATUS_TIME
                || FIGHTS.stream().anyMatch(rule -> Guard.get(rule, () -> rule.test(player), true));
    }

    private static void struck(DamageSource source) {
        if (enabled() && source.getEntity() instanceof ServerPlayer player) {
            STRUCK.put(player, player.tickCount);
        }
    }

    public static void register() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((target, source, base, taken, blocked) -> {
            if (taken > 0) {
                struck(source);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((target, source) -> struck(source));
        // Who comes back has the same number and so counts as the same key, but a new age.
        ServerPlayerEvents.AFTER_RESPAWN.register((old, player, alive) -> STRUCK.remove(player));
        ServerPlayConnectionEvents.DISCONNECT.register(
                (connection, server) -> STRUCK.remove(connection.player));
        PayloadTypeRegistry.playC2S().register(ChoiceRequest.TYPE, ChoiceRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(ChoiceUpdate.TYPE, ChoiceUpdate.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                ChoiceRequest.TYPE,
                (request, context) -> {
                    ServerPlayer player = context.player();
                    if (enabled() && ServerPlayNetworking.canSend(player, ChoiceUpdate.TYPE)) {
                        receive(player, request);
                        REPLIES.put(player.connection, request.number());
                    }
                });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (enabled()) {
                server.getPlayerList().getPlayers().forEach(ChoiceServer::sync);
            }
        });
    }

    public static Optional<View> current(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || Held.is(player)) {
            return Optional.empty();
        }
        for (var entry : PROVIDERS.entrySet()) {
            Provider provider = entry.getValue();
            Optional<ChoiceRow> row =
                    Guard.get(
                            provider,
                            () -> provider.row(player).filter(r -> !r.entries().isEmpty()),
                            Optional.empty());
            if (row.isPresent()) {
                return Optional.of(new View(entry.getKey(), row.get(), locked(player)));
            }
        }
        return Optional.empty();
    }

    /** Resolve again, even if we just sent this player a row. */
    public static void receive(ServerPlayer player, ChoiceRequest request) {
        current(player)
                .filter(view -> view.provider().equals(request.provider()))
                .ifPresent(view -> {
                    ChoiceRow row = view.row();
                    ChoiceRow changed;
                    if (request.right().isPresent()) {
                        if (view.locked()) {
                            return;
                        }
                        changed = row.swap(request.entry(), request.right().get());
                    } else {
                        changed = row.choose(request.entry());
                    }
                    if (!changed.equals(row)) {
                        Provider provider = PROVIDERS.get(view.provider());
                        Guard.run(provider, () -> provider.save(player, changed));
                    }
                });
    }

    private static void sync(ServerPlayer player) {
        if (!ServerPlayNetworking.canSend(player, ChoiceUpdate.TYPE)) {
            return;
        }
        // The connection survives respawn, so an empty new inventory clears the old row.
        View last = SENT.get(player.connection);
        Integer reply = REPLIES.remove(player.connection);
        Optional<View> view = current(player);
        if (reply == null && view.equals(Optional.ofNullable(last))) {
            return;
        }
        ChoiceUpdate update = new ChoiceUpdate(reply == null ? 0 : reply, view);
        ServerPlayNetworking.send(player, update);
        if (view.isEmpty()) {
            SENT.remove(player.connection);
        } else {
            SENT.put(player.connection, view.get());
        }
    }
}
