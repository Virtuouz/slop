package io.github.virtuouz.slop.mobaffixes.behavior;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The show a miniboss puts on when its health falls below the limit. It does no damage. */
class Enrage extends Move {
    static final String NAME = "enrage";

    protected final Fx.Theme theme;
    private final SoundEvent cry;
    private final double pitch;

    Enrage(Fx.Theme theme, SoundEvent cry, double pitch, int recovery) {
        super(NAME, recovery);
        this.theme = theme;
        this.cry = cry;
        this.pitch = pitch;
    }

    @Override
    final boolean suits(Mob mob, LivingEntity target, Values values) {
        return false; // MoveSet starts it
    }

    @Override
    void warn(Attack attack, int tick) {
        Vec3 middle = attack.mob.getBoundingBox().getCenter();
        Fx.gather(attack.level(), ParticleTypes.SMOKE, middle, 2.5, 4);
        Fx.burst(attack.level(), theme.dust(1.2), middle, 3, 0.5, 0);
    }

    @Override
    void strike(Attack attack) {
        Mob mob = attack.mob;
        Vec3 middle = mob.getBoundingBox().getCenter();
        Fx.sound(attack.level(), middle, cry, 3, pitch);
        Fx.burst(attack.level(), theme.fading(2.5), middle, 60, 1, 0);
        Fx.shockwave(
                attack.level(), ParticleTypes.LARGE_SMOKE, mob.position().add(0, 0.2, 0), 32, 0.45);
        Fx.debris(attack.level(), mob.position(), 40, 1);
    }

    @Override
    void follow(Attack attack, int tick) {
        if (tick <= 8) {
            Vec3 foot = attack.mob.position().add(0, 0.2, 0);
            Fx.ring(attack.level(), theme.fading(1.8), foot, tick * 0.7, 12 + tick * 2, tick);
        }
    }
}
