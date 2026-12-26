package io.github.virtuouz.slop.armor.client;

import io.github.virtuouz.slop.armor.impl.trim.SculkKin;
import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Who moved near a player that senses it, among those their game knows of anyway. */
public final class SensedMobs {
    // How long somebody is still sensed after the last step.
    private static final int LASTS = 25;
    private static final int FADES = 12;
    // Less than this in a tick is swaying or being nudged, squared.
    private static final double STILL = 0.02 * 0.02;
    private static final int COLOR = 0x2ED3D8;

    // When each was last sensed.
    private static final Map<Entity, Integer> SENSED = new WeakHashMap<>();
    private static int now;

    private SensedMobs() {}

    static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(SensedMobs::tick);
    }

    private static void tick(Minecraft game) {
        LocalPlayer player = game.player;
        double reach = player == null || game.level == null ? 0 : SculkKin.reach(player);
        if (reach <= 0) {
            SENSED.clear();
            return;
        }
        if (game.isPaused()) {
            return;
        }
        now++;
        SENSED.values().removeIf(at -> now - at >= LASTS);
        for (Entity entity : game.level.entitiesForRendering()) {
            if (entity != player
                    && entity instanceof LivingEntity
                    && !entity.isSpectator()
                    && !entity.isSteppingCarefully()
                    && entity.distanceToSqr(player) <= reach * reach
                    && new Vec3(entity.xOld, entity.yOld, entity.zOld)
                                    .distanceToSqr(entity.position())
                            > STILL) {
                SENSED.put(entity, now);
            }
        }
    }

    public static boolean has(Entity entity) {
        return !SENSED.isEmpty() && SENSED.containsKey(entity);
    }

    /** It darkens before it goes out. */
    public static int color(Entity entity) {
        int left = LASTS - (now - SENSED.getOrDefault(entity, now));
        double bright = Math.clamp((double) left / FADES, 0.15, 1);
        return (int) ((COLOR >> 16 & 255) * bright) << 16
                | (int) ((COLOR >> 8 & 255) * bright) << 8
                | (int) ((COLOR & 255) * bright);
    }
}
