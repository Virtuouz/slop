package io.github.virtuouz.slop.core.impl.effect;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Collects the drawings of a tick and sends each player their share at its end. */
public final class EffectQueue {
    /** Later than the default phase, where other mods' handlers of the tick's end are. */
    public static final ResourceLocation PHASE =
            ResourceLocation.fromNamespaceAndPath(SlopCore.MOD_ID, "effects");

    private static final Perf.Part PART = Perf.part(SlopCore.MOD_ID, "effects");

    private static final Map<ServerLevel, List<EffectsPayload.Drawing>> pending =
            new LinkedHashMap<>();

    private EffectQueue() {}

    public static void register() {
        PayloadTypeRegistry.playS2C().register(EffectsPayload.TYPE, EffectsPayload.CODEC);
        ServerTickEvents.END_SERVER_TICK.addPhaseOrdering(Event.DEFAULT_PHASE, PHASE);
        ServerTickEvents.END_SERVER_TICK.register(PHASE, server -> send());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> pending.clear());
    }

    public static void add(
            ServerLevel level, ParticleOptions particle, Shape shape, boolean warning) {
        if (!level.players().isEmpty()) {
            pending.computeIfAbsent(level, key -> new ArrayList<>())
                    .add(new EffectsPayload.Drawing(particle, shape, warning));
        }
    }

    private static void send() {
        if (pending.isEmpty()) {
            return;
        }
        PART.enter();
        try {
            pending.forEach(
                    (level, drawings) -> level.players().forEach(player -> send(player, drawings)));
            pending.clear();
        } finally {
            PART.exit();
        }
    }

    private static void send(ServerPlayer player, List<EffectsPayload.Drawing> drawings) {
        BlockPos at = player.blockPosition();
        Vec3 eye = Vec3.atCenterOf(at);
        List<EffectsPayload.Drawing> near = new ArrayList<>();
        for (EffectsPayload.Drawing drawing : drawings) {
            double range = drawing.warning() ? Effects.WARNING_RANGE : Effects.RANGE;
            if (drawing.shape().distanceTo(eye) < range) {
                near.add(drawing);
            }
        }
        if (near.isEmpty()) {
            return;
        }
        if (!ServerPlayNetworking.canSend(player, EffectsPayload.TYPE)) {
            Thinned.packets(
                            near,
                            eye,
                            player.getRandom(),
                            SlopCore.CONFIG.get().vanillaEffectPackets())
                    .forEach(player.connection::send);
            return;
        }
        Vec3 origin = Vec3.atLowerCornerOf(at);
        int from = 0;
        int particles = 0;
        for (int i = 0; i < near.size(); i++) {
            int size = near.get(i).shape().size();
            if (i - from == EffectsPayload.MOST_DRAWINGS
                    || particles + size > EffectsPayload.MOST_PARTICLES) {
                send(player, origin, near.subList(from, i));
                from = i;
                particles = 0;
            }
            particles += size;
        }
        send(player, origin, near.subList(from, near.size()));
    }

    private static void send(
            ServerPlayer player, Vec3 origin, List<EffectsPayload.Drawing> drawings) {
        ServerPlayNetworking.send(player, new EffectsPayload(origin, List.copyOf(drawings)));
    }
}
