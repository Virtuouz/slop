package io.github.virtuouz.slop.core.impl.fx;

import io.github.virtuouz.slop.core.api.fx.Fx;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The effects that are playing, and who has been told. The server keeps only what it needs to tell
 * a player who comes late: which effect, on whom, since when, how strong.
 */
public final class FxServer {
    /** Players within this many blocks are told of an effect at a place. */
    public static final double PLACE_RANGE = 128;

    private static final int LOOK_EVERY = 10;

    private static final Map<Integer, Playing> PLAYING = new HashMap<>();
    private static final Map<Entity, List<Playing>> HELD = new HashMap<>();
    private static int next;

    private FxServer() {}

    private static final class Playing implements Fx.Handle {
        final int number = ++next;
        final ResourceLocation effect;
        final ServerLevel level;
        @Nullable final Entity first;
        @Nullable final Entity second;
        final Vec3 at;
        final float yaw;
        @Nullable BlockState surface;
        final long since;
        final long forgetAt;
        float strength = 1;
        final Map<String, Float> values = new HashMap<>();
        // For an effect at a place: who knows of it.
        final Set<UUID> told = new HashSet<>();
        boolean live = true;

        Playing(
                ServerLevel level,
                ResourceLocation effect,
                @Nullable Entity first,
                @Nullable Vec3 at,
                @Nullable Entity second,
                float yaw,
                int remembered) {
            this.level = level;
            this.effect = effect;
            this.first = first;
            this.second = second;
            this.at = at == null ? Vec3.ZERO : at;
            this.yaw = yaw;
            since = level.getGameTime();
            // On a holder it stays until that is gone, unless it was given a time.
            forgetAt = first != null && remembered <= 0 ? Long.MAX_VALUE : since + remembered;
        }

        FxMessage begin() {
            return new FxMessage(
                    FxMessage.BEGIN,
                    number,
                    effect,
                    first == null
                            ? FxMessage.Target.spot(at, yaw, surface)
                            : FxMessage.Target.of(first),
                    second == null ? null : FxMessage.Target.of(second),
                    level.getGameTime() - since,
                    strength,
                    Map.copyOf(values),
                    false);
        }

        /** Those who know of it now. */
        List<ServerPlayer> audience() {
            List<ServerPlayer> all = new ArrayList<>();
            if (first == null) {
                for (ServerPlayer player : level.players()) {
                    if (told.contains(player.getUUID())) {
                        all.add(player);
                    }
                }
            } else {
                all.addAll(PlayerLookup.tracking(first));
                if (first instanceof ServerPlayer self) {
                    all.add(self);
                }
            }
            return all;
        }

        void send(FxMessage message) {
            for (ServerPlayer player : audience()) {
                FxServer.send(player, message);
            }
        }

        @Override
        public Fx.Handle strength(float strength) {
            if (live && this.strength != strength) {
                this.strength = strength;
                send(FxMessage.change(number, strength, Map.of()));
            }
            return this;
        }

        @Override
        public Fx.Handle set(String value, float number) {
            if (live && value.length() <= 32 && !Float.valueOf(number).equals(values.get(value))) {
                if (values.size() >= FxMessage.MOST_VALUES && !values.containsKey(value)) {
                    return this;
                }
                values.put(value, number);
                send(FxMessage.change(this.number, strength, Map.of(value, number)));
            }
            return this;
        }

        @Override
        public void end() {
            finish(true);
        }

        @Override
        public void stop() {
            finish(false);
        }

        void finish(boolean softly) {
            if (live) {
                send(FxMessage.end(number, softly));
                forget(this);
            }
        }

        @Override
        public boolean live() {
            return live;
        }
    }

    public static void register() {
        PayloadTypeRegistry.playS2C().register(FxMessage.TYPE, FxMessage.CODEC);
        PayloadTypeRegistry.playS2C().register(StressRequest.TYPE, StressRequest.CODEC);
        // Who starts to see a mob is told what plays on it.
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            for (Playing playing : HELD.getOrDefault(entity, List.of())) {
                // Of an effect between two, the far end may not be in this player's game yet: then
                // it waits there for a moment.
                send(player, playing.begin());
            }
        });
        // Their games let the effect go softly by themselves; the message says it for certain.
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> gone(entity, true));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> gone(entity, false));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % LOOK_EVERY == 0) {
                look();
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            PLAYING.values().forEach(playing -> playing.live = false);
            PLAYING.clear();
            HELD.clear();
        });
    }

    public static Fx.Handle begin(
            ServerLevel level,
            ResourceLocation effect,
            @Nullable Entity first,
            @Nullable Vec3 at,
            @Nullable Entity second,
            float yaw,
            int remembered) {
        return begin(level, effect, first, at, second, yaw, remembered, 1, null);
    }

    public static Fx.Handle begin(
            ServerLevel level,
            ResourceLocation effect,
            @Nullable Entity first,
            @Nullable Vec3 at,
            @Nullable Entity second,
            float yaw,
            int remembered,
            float strength,
            @Nullable BlockState surface) {
        Playing playing = new Playing(level, effect, first, at, second, yaw, remembered);
        playing.strength = strength;
        playing.surface = surface;
        if (first != null && (first.isRemoved() || second != null && second.isRemoved())) {
            playing.live = false;
            return playing;
        }
        PLAYING.put(playing.number, playing);
        if (first != null) {
            HELD.computeIfAbsent(first, key -> new ArrayList<>()).add(playing);
            if (second != null) {
                HELD.computeIfAbsent(second, key -> new ArrayList<>()).add(playing);
            }
            playing.send(playing.begin());
        } else {
            tell(playing);
        }
        return playing;
    }

    /** How many are playing, for tests and for whoever is curious. */
    public static int count() {
        return PLAYING.size();
    }

    private static void send(ServerPlayer player, FxMessage message) {
        if (ServerPlayNetworking.canSend(player, FxMessage.TYPE)) {
            ServerPlayNetworking.send(player, message);
        }
    }

    private static void forget(Playing playing) {
        playing.live = false;
        PLAYING.remove(playing.number);
        for (Entity holder : new Entity[] {playing.first, playing.second}) {
            List<Playing> held = holder == null ? null : HELD.get(holder);
            if (held != null) {
                held.remove(playing);
                if (held.isEmpty()) {
                    HELD.remove(holder);
                }
            }
        }
    }

    private static void gone(Entity entity, boolean died) {
        List<Playing> held = HELD.get(entity);
        if (held != null) {
            for (Playing playing : List.copyOf(held)) {
                playing.finish(died);
            }
        }
    }

    /** Who has come near an effect at a place is told; what has had its time is forgotten. */
    private static void look() {
        Iterator<Playing> all = List.copyOf(PLAYING.values()).iterator();
        while (all.hasNext()) {
            Playing playing = all.next();
            if (playing.first != null) {
                if (playing.level.getGameTime() >= playing.forgetAt) {
                    forget(playing);
                }
                continue;
            }
            if (playing.level.getGameTime() >= playing.forgetAt) {
                // Those who see it let it run out by its file.
                forget(playing);
            } else {
                tell(playing);
            }
        }
    }

    private static void tell(Playing playing) {
        Set<UUID> near = new HashSet<>();
        for (ServerPlayer player : playing.level.players()) {
            if (player.position().closerThan(playing.at, PLACE_RANGE)) {
                near.add(player.getUUID());
                if (playing.told.add(player.getUUID())) {
                    send(player, playing.begin());
                }
            }
        }
        // Who went away and comes back is told again.
        playing.told.retainAll(near);
    }
}
