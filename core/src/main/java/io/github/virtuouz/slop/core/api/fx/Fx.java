package io.github.virtuouz.slop.core.api.fx;

import io.github.virtuouz.slop.core.impl.fx.FxServer;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Effects from files, see {@code docs/effects.md}. The server says which effect, where and how
 * strong; a player's game draws it. An effect is only ever a picture: it hurts nobody and decides
 * nothing. Players whose game lacks the core see none of it.
 *
 * <p>Effects are not saved. When the holder dies its effects end softly, when it unloads they end
 * at once; either way the handle is no longer {@link Handle#live live}, and a mob that comes back
 * attaches its effects again. Call from the server thread except for local playback.
 */
public final class Fx {
    /** One effect that is playing. */
    public interface Handle {
        /** How strong the whole effect is; 1 when it begins. */
        Handle strength(float strength);

        /** Sets one of the values its file names. Others are sent but mean nothing. */
        Handle set(String value, float number);

        /** Softly: it goes as its file says. */
        void end();

        /** At once. */
        void stop();

        /** False once it was ended or its holder is gone. */
        boolean live();
    }

    private Fx() {}

    public interface Local {
        void move(Vec3 point, float yaw);

        void stop();

        boolean playing();
    }

    public interface Client {
        @Nullable
        Local play(
                Level world,
                ResourceLocation effect,
                Vec3 point,
                float yaw,
                boolean once,
                float strength,
                @Nullable BlockState surface,
                Map<String, Float> values);
    }

    private static Client client;

    public static void provide(Client player) {
        client = player;
    }

    /** Client thread only. Play an already reported event without sending another message. */
    @Nullable
    public static Local play(
            Level world,
            ResourceLocation effect,
            Vec3 point,
            float yaw,
            boolean once,
            float strength,
            @Nullable BlockState surface,
            Map<String, Float> values) {
        if (!world.isClientSide() || client == null) return null;
        return client.play(world, effect, point, yaw, once, strength, surface, values);
    }

    /**
     * On a mob or anything else that is in the world, for as long as that is there. Each call is an
     * effect of its own, also with a file that plays on the holder already.
     */
    public static Handle attach(Entity holder, ResourceLocation effect) {
        return FxServer.begin((ServerLevel) holder.level(), effect, holder, null, null, 0, 0);
    }

    /**
     * Once on a holder, for an effect whose file ends by itself.
     *
     * @param ticks after which the server forgets it; give at least as long as its file lasts.
     *     Players who come near later are told of it until then
     */
    public static Handle once(Entity holder, ResourceLocation effect, int ticks) {
        return FxServer.begin(
                (ServerLevel) holder.level(), effect, holder, null, null, 0, Math.max(1, ticks));
    }

    /**
     * At a place.
     *
     * @param yaw which way its forward looks, as a mob's yaw
     * @param remembered ticks during which players who come near later are still told. An effect
     *     that stays until it is ended needs as long as it may stay
     */
    public static Handle play(
            ServerLevel level, ResourceLocation effect, Vec3 at, float yaw, int remembered) {
        return FxServer.begin(level, effect, null, at, null, yaw, remembered);
    }

    /**
     * At an impact. Yaw points along the stroke. Strength and surface travel in the first message.
     */
    public static Handle play(
            ServerLevel level,
            ResourceLocation effect,
            Vec3 at,
            float yaw,
            int remembered,
            float strength,
            BlockState surface) {
        return FxServer.begin(level, effect, null, at, null, yaw, remembered, strength, surface);
    }

    /** From one to another, for layers that lie between two points. Lives as long as both do. */
    public static Handle between(Entity first, Entity second, ResourceLocation effect) {
        return FxServer.begin((ServerLevel) first.level(), effect, first, null, second, 0, 0);
    }
}
