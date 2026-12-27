package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.SpellStates;
import net.minecraft.server.level.ServerPlayer;

/**
 * Basic shots split in three. The amount is what each is worth. One sees a forked tongue of light
 * at the wand.
 */
final class SplitShots implements SpellStates.Kind {
    static final int SHOTS = 3;

    @Override
    public void draw(ServerPlayer player, SpellStates.Given given) {
        Cast cast = given.cast();
        int left = given.until() - player.server.getTickCount();
        // Negative numbers belong to players' tongues, one per player.
        new SpellShape(
                        -player.getId(),
                        cast.painter("tongue"),
                        player.position(),
                        player.getLookAngle(),
                        player.getId(),
                        1,
                        0,
                        1,
                        0,
                        player.tickCount,
                        Math.min(5, left))
                .show(cast);
    }

    @Override
    public double blows(double seconds, double amount, double shots) {
        return Math.max(0, (SHOTS * amount - 1) * shots * seconds);
    }
}
