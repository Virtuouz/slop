package io.github.virtuouz.slop.bosses.beast;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.core.api.fx.Fx;
import org.jetbrains.annotations.Nullable;

/**
 * The halo and the black flames behind her: effects from files, not part of her model. Her halo
 * breaks open when she strikes.
 */
final class BeastEffects {
    // So long the halo is told to stay open after a strike began; it closes slowly by its file.
    private static final int OPEN_TICKS = 14;

    @Nullable private Fx.Handle halo;
    @Nullable private Fx.Handle flames;
    private int serial = -1;
    private int open;
    private boolean gone;

    void tick(Boss boss) {
        if (boss.isDying()) {
            return;
        }
        // Effects are not saved, and end when she unloads: they are hung on again.
        if (halo == null || !halo.live()) {
            halo = Fx.attach(boss, SlopBosses.id("morwenna_halo"));
        }
        if (flames == null || !flames.live()) {
            flames = Fx.attach(boss, SlopBosses.id("morwenna_flames"));
        }
        // Sunk away she takes her fire with her; it grows again as she rises.
        if (gone != boss.isGone()) {
            gone = boss.isGone();
            halo.strength(gone ? 0 : 1);
            flames.strength(gone ? 0 : 1);
        }
        if (serial != boss.animationSerial()) {
            serial = boss.animationSerial();
            String name = boss.animation();
            if (name.contains("swipe") || name.contains("uppercut")) {
                open = OPEN_TICKS;
            }
        }
        float now = open-- > 0 ? 1 : 0;
        halo.set("open", now);
        flames.set("open", now);
    }
}
