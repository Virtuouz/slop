package io.github.virtuouz.slop.mobaffixes.miniboss;

import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.entity.Mob;

/** Lets tests see who is shown a boss's bar. */
public final class TestBars {
    private TestBars() {}

    public static ServerBossEvent bar(Mob mob) {
        return Minibosses.bar(mob);
    }
}
