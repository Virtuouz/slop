package io.github.virtuouz.slop.vigils.test;

import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.event.WorldEvents;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** Boss fights and a blood moon that tests begin and end as they like. */
public final class Staged implements ModInitializer {
    record Fight(ResourceKey<Level> dimension, BossFights.Running running) {}

    static final List<Fight> FIGHTS = new CopyOnWriteArrayList<>();
    static volatile boolean bloodMoon;

    @Override
    public void onInitialize() {
        BossFights.from((level, to) -> {
            for (Fight fight : FIGHTS) {
                if (fight.dimension == level.dimension()) {
                    to.accept(fight.running);
                }
            }
        });
        WorldEvents.offer((level, event, pos) ->
                bloodMoon
                        && level.dimension() == Level.OVERWORLD
                        && event.equals(WorldEvents.BLOOD_MOON));
    }
}
