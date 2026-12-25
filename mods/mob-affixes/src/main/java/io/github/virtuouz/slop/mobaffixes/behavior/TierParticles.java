package io.github.virtuouz.slop.mobaffixes.behavior;

import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** A few sparkles in the tier's color, so a dangerous mob stands out from a distance. */
final class TierParticles {
    private static final int INTERVAL_TICKS = 10;

    private TierParticles() {}

    static void show(ServerLevel level, Mob mob) {
        // Spread by ID, so many mobs don't all send theirs in the same tick.
        if ((level.getGameTime() + mob.getId()) % INTERVAL_TICKS != 0
                || mob.isInvisible()
                || !SlopMobAffixes.CONFIG.get().cosmetics().particles()) {
            return;
        }
        Tier tier = AffixedMobs.get(mob).tier();
        if (tier.compareTo(Tier.IRON) < 0) {
            return;
        }
        double width = mob.getBbWidth() / 2;
        Fx.particles(
                level,
                new DustParticleOptions(Vec3.fromRGB24(tier.color().getColor()).toVector3f(), 1),
                mob.getX(),
                mob.getY(0.5),
                mob.getZ(),
                1 + tier.compareTo(Tier.IRON),
                width,
                mob.getBbHeight() / 4,
                width,
                0);
    }
}
