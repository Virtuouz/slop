package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.behavior.Behaviors;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/**
 * The bosses' stagger bars, which a combat engine keeps and draws. A full one brings the weak state
 * sooner. Without an engine nothing ever fills them.
 */
final class BossStagger implements StaggerTarget {
    private static final BossStagger TARGET = new BossStagger();

    private BossStagger() {}

    static void register() {
        Stagger.register(
                SlopMobAffixes.id("boss"), mob -> Behaviors.hasWeakState(mob) ? TARGET : null);
    }

    @Override
    public double capacity(Mob mob) {
        // Nothing fills it while the weak state is on, or while it can't be hurt, as in a grave.
        if (Behaviors.isExposed(mob) || mob.isInvulnerable()) {
            return 0;
        }
        return SlopMobAffixes.CONFIG
                .get()
                .tiers()
                .miniboss(AffixedMobs.get(mob).tier())
                .staggerBar();
    }

    @Override
    public void onFull(Mob mob) {
        Behaviors.staggered(mob);
    }

    @Override
    @Nullable
    public ServerBossEvent bossBar(Mob mob) {
        return Minibosses.bossBar(mob);
    }
}
