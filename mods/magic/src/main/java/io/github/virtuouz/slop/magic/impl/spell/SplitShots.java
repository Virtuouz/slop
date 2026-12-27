package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellStates;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * Basic shots split in three. The amount is what each is worth. One sees a forked tongue of light
 * at the wand.
 */
final class SplitShots implements SpellStates.Kind {
    static final int SHOTS = 3;

    @Override
    public void draw(ServerPlayer player, SpellStates.Given given) {
        DustParticleOptions dust = given.cast().dust(0.5F);
        Vec3 ahead = Cast.ahead(player.getLookAngle(), player.getYRot());
        Vec3 right = ahead.cross(new Vec3(0, 1, 0));
        Vec3 root =
                player.position()
                        .add(0, player.getBbHeight() * 0.62, 0)
                        .add(right.scale(0.42))
                        .add(ahead.scale(0.65));
        // It licks: out, up and back.
        double lick = 0.5 + 0.5 * Math.sin(player.tickCount * 0.5);
        Vec3 fork = root.add(ahead.scale(0.25 + 0.15 * lick)).add(0, 0.05, 0);
        Effects.line(player.serverLevel(), dust, root, fork, 0.08);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 tip =
                    fork.add(ahead.scale(0.2))
                            .add(right.scale(0.14 * side))
                            .add(0, 0.04 + 0.12 * lick, 0);
            Effects.line(player.serverLevel(), dust, fork, tip, 0.08);
        }
    }

    @Override
    public double blows(double seconds, double amount, double shots) {
        return Math.max(0, (SHOTS * amount - 1) * shots * seconds);
    }
}
