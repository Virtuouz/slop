package io.github.virtuouz.slop.bosses.client.bula;

import io.github.virtuouz.slop.bosses.bula.BulaAttacks;
import io.github.virtuouz.slop.bosses.client.attack.AttackEffectRenderer;

/** What Bula's attacks look like. */
public final class BulaPainters {
    private BulaPainters() {}

    public static void register() {
        AttackEffectRenderer.register(BulaAttacks.GAZE_RAY, GazePainter::paint);
        AttackEffectRenderer.register(BulaAttacks.VORTEX_SPIRAL, VortexPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.CRESCENT, BladePainter::paint);
        AttackEffectRenderer.register(BulaAttacks.FIRE_RINGS, RingPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.HORSES, HorsePainter::paint);
        AttackEffectRenderer.register(BulaAttacks.SKULL, SkullPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.FLOWER, FlowerPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.STAR, StarPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.FALLEN_STAR, StarPainter::fallen);
        AttackEffectRenderer.register(BulaAttacks.HAND, HandPainter::paint);
        AttackEffectRenderer.register(BulaAttacks.RIBBONS, BondPainter::ribbons);
        AttackEffectRenderer.register(BulaAttacks.STRINGS, BondPainter::strings);
    }
}
