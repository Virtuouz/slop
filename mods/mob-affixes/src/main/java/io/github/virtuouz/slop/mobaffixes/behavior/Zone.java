package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Ground that stays dangerous for a while: a flat circle, two blocks high. */
abstract class Zone implements Spells.Spell {
    private static final double HEIGHT = 2;

    protected final Mob caster;
    protected final ServerLevel level;
    protected final Vec3 center;
    protected final double radius;
    protected final int life;
    private final int interval;
    protected int age;

    /**
     * @param life ticks until it is gone
     * @param interval ticks between two touches. The first one comes after one interval, so a zone
     *     never hurts on the tick it appears.
     */
    protected Zone(Mob caster, Vec3 center, double radius, int life, int interval) {
        this.caster = caster;
        this.level = (ServerLevel) caster.level();
        this.center = center;
        this.radius = radius;
        this.life = life;
        this.interval = Math.max(1, interval);
    }

    final void open() {
        Spells.cast(caster, this);
    }

    @Override
    public final boolean tick() {
        age++;
        show();
        if (age % interval == 0) {
            Foes.within(caster, center, radius, HEIGHT).forEach(this::touch);
        }
        return age < life;
    }

    /** Draws it, every tick. */
    protected abstract void show();

    /** For each foe inside, once an interval. */
    protected abstract void touch(LivingEntity victim);
}
