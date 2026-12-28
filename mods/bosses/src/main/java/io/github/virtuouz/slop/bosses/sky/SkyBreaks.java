package io.github.virtuouz.slop.bosses.sky;

import io.github.virtuouz.slop.core.api.scene.SceneSteps;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/**
 * Breaks in the sky or in the air, made from code. Server thread only.
 *
 * <pre>{@code
 * SkyBreak hand = SkyBreaks.open(level, SkyPane.inAir(at, yaw, 1.5F, seed), at, 64);
 * hand.breakOpen();
 * // ... later
 * hand.close(40);
 * }</pre>
 *
 * <p>They are not saved: a restart removes them, and whoever made one makes it again. What has to
 * outlast a restart belongs in a scene, with the step {@code slop_bosses:sky}.
 */
public final class SkyBreaks {
    private static final List<SkyBreak> BREAKS = new ArrayList<>();

    private SkyBreaks() {}

    public static void register() {
        SceneSteps.register(SkyStep.TYPE, SkyStep.CODEC);
        PayloadTypeRegistry.playS2C().register(SkyMessage.TYPE, SkyMessage.CODEC);
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, access, environment) -> SkyCommand.register(dispatcher));
        ServerTickEvents.END_WORLD_TICK.register(level -> tick(level));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> BREAKS.clear());
    }

    /**
     * A break that is not to be seen yet: call {@link SkyBreak#crack} or {@link
     * SkyBreak#breakOpen}.
     *
     * @param around players this near to here see it
     * @param radius how near
     */
    public static SkyBreak open(ServerLevel level, SkyPane pane, Vec3 around, double radius) {
        SkyBreak made = new SkyBreak(level, pane, around, radius);
        BREAKS.add(made);
        return made;
    }

    /** Those that are there in this level. */
    public static List<SkyBreak> in(ServerLevel level) {
        return BREAKS.stream().filter(b -> b.level() == level && !b.isRemoved()).toList();
    }

    private static void tick(ServerLevel level) {
        BREAKS.removeIf(b -> b.level() == level && b.tick());
    }
}
