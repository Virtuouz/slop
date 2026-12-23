package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/**
 * One attack of a titled miniboss. It winds up for {@code <name>_windup_seconds}, strikes once, and
 * recovers. Its name is also the name of its animation. Keep no state in it: that goes in {@link
 * Attack}.
 */
abstract class Move {
    private final String name;
    private final int recovery;

    /**
     * @param recovery ticks between the strike and the end of the animation
     */
    Move(String name, int recovery) {
        this.name = name;
        this.recovery = recovery;
    }

    final String name() {
        return name;
    }

    final int windUp(Values values) {
        return values.ticks(name + "_windup_seconds");
    }

    /** Ticks after the strike before the mob can act again. */
    int recovery(Attack attack) {
        return recovery;
    }

    /** Whether to use it now. The cooldown is over, and the mob can see the target. */
    abstract boolean suits(Mob mob, LivingEntity target, Values values);

    void begin(Attack attack) {}

    /** Every tick before the strike. Nothing here may do damage. */
    void warn(Attack attack, int tick) {}

    abstract void strike(Attack attack);

    /** Every tick after the strike until the recovery ends. */
    void follow(Attack attack, int tick) {}
}
