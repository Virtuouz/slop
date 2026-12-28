package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.impl.cast.Channel;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Tests aim every tick. Each quarter second on the same body burns harder. */
record Beam(double range, double seconds, double blows, double walk) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("beam");
    static final MapCodec<Beam> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(Beam::range),
                                    DataCodecs.number("seconds", 0.25, 60)
                                            .fieldOf("seconds")
                                            .forGetter(Beam::seconds),
                                    DataCodecs.number("blows", 0, 100)
                                            .fieldOf("blows")
                                            .forGetter(Beam::blows),
                                    DataCodecs.number("walk", 0, 1)
                                            .fieldOf("walk")
                                            .forGetter(Beam::walk))
                            .apply(i, Beam::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.DAMAGE, Grows.TIME, Grows.RANGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return grown.of(Grows.DAMAGE, blows);
    }

    @Override
    public double channelSeconds(Grown grown) {
        return grown.of(Grows.TIME, seconds);
    }

    @Override
    public void run(Cast cast) {
        Channel.start(cast, walk, new Focus(cast));
    }

    private final class Focus implements Running {
        final Cast cast;
        final int number = SpellShape.next();
        final int duration;
        final double reach;
        final double unit;
        LivingEntity last;
        int age;
        int heat;

        Focus(Cast cast) {
            this.cast = cast;
            duration = Math.max(1, cast.grown().ticks(seconds));
            reach = cast.grown().of(Grows.RANGE, range);
            // The sum of the consecutive ticks at each pulse, including a short last pulse.
            int pulses = duration / 5;
            unit = blows / (5.0 * pulses * (pulses + 1) / 2 + (duration % 5 == 0 ? 0 : duration));
        }

        @Override
        public boolean tick() {
            Vec3 from = cast.caster().getEyePosition();
            Sight sight = Sight.along(cast, from, cast.caster().getLookAngle(), reach);
            if (sight.hit() instanceof Wick wick) wick.hit();
            LivingEntity target = Sight.body(sight.hit());
            heat = target == null ? 0 : target == last ? heat + 1 : 1;
            last = target;
            age++;
            draw(sight.end().subtract(from), duration - age + 1);
            if (target != null && (age % 5 == 0 || age == duration)) {
                Effects.damage(cast.caster(), target, cast.damage(heat * unit), BuiltIn.DAMAGE);
            }
            return age < duration;
        }

        private void draw(Vec3 ray, int left) {
            new SpellShape(
                            number,
                            cast.painter("beam"),
                            cast.caster().position(),
                            ray,
                            cast.caster().getId(),
                            1,
                            0,
                            (float) heat / duration,
                            0,
                            age - 1,
                            left)
                    .show(cast);
        }

        @Override
        public void end() {
            if (age < duration) draw(Vec3.ZERO, 0);
        }
    }
}
