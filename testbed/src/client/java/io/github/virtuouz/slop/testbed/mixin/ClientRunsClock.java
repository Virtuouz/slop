package io.github.virtuouz.slop.testbed.mixin;

import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ClientRuns.class, remap = false)
public interface ClientRunsClock {
    @Accessor("ticks")
    static long getTicks() {
        throw new AssertionError();
    }

    @Accessor("ticks")
    static void setTicks(long value) {
        throw new AssertionError();
    }
}
