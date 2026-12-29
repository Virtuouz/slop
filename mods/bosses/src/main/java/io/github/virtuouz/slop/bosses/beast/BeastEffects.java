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
    // The halo breaks open this long before a blow lands and is told to stay open this long after;
    // it closes slowly by its file.
    private static final int BEFORE = 3;
    private static final int AFTER = 6;

    @Nullable private Fx.Handle halo;
    @Nullable private Fx.Handle flames;
    private int serial = -1;
    // Ticks until the halo opens for the blow that is coming, and until it may close again.
    private int opens = -1;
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
            int blow = BeastClips.blow(name);
            // A clip played faster lands sooner.
            float pace = Math.max(0.1F, boss.animationPace());
            opens = blow < 0 ? -1 : Math.max(0, Math.round(blow / pace) - BEFORE);
        }
        if (opens >= 0 && opens-- == 0) {
            open = BEFORE + AFTER;
        }
        float now = open-- > 0 ? 1 : 0;
        halo.set("open", now);
        flames.set("open", now);
    }
}
