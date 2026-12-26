package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Holds the target where it stands, by the core's rule: it still strikes and shoots, and what can't
 * be moved is only slowed.
 *
 * @param by what one sees holding it
 */
record Hold(double seconds, By by) implements SpellAction {
    enum By implements StringRepresentable {
        HANDS("hands"),
        NAIL("nail");

        static final Codec<By> CODEC = StringRepresentable.fromEnum(By::values);

        private final String name;

        By(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    static final ResourceLocation TYPE = SlopMagic.id("hold");

    static final MapCodec<Hold> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.05, 10)
                                            .fieldOf("seconds")
                                            .forGetter(Hold::seconds),
                                    By.CODEC.optionalFieldOf("by", By.HANDS).forGetter(Hold::by))
                            .apply(i, Hold::new));

    private static final int REDRAW = 5;
    private static final int HANDS_AROUND = 4;

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        LivingEntity target = cast.target().orElse(null);
        if (target == null || !target.isAlive()) {
            return;
        }
        io.github.virtuouz.slop.core.api.gear.effect.Effects.hold(
                cast.caster(), target, cast.grown().of(Grows.TIME, seconds));
        Spells.start(cast, new Grip(cast, target, cast.grown().ticks(seconds)));
    }

    @Override
    public boolean needsTarget() {
        return true;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.TIME);
    }

    /** Only for looks: the core does the holding. */
    private final class Grip implements Running {
        final Cast cast;
        final LivingEntity target;
        final DustParticleOptions dust;
        int left;

        Grip(Cast cast, LivingEntity target, int ticks) {
            this.cast = cast;
            this.target = target;
            left = ticks;
            dust = cast.dust(0.8F);
        }

        @Override
        public boolean tick() {
            if (!target.isAlive() || target.isRemoved() || target.level() != cast.level()) {
                return false;
            }
            if (left % REDRAW == 0) {
                if (by == By.NAIL) {
                    nail();
                } else {
                    hands();
                }
            }
            return --left > 0;
        }

        /** Through the chest and into what is behind. */
        private void nail() {
            Vec3 chest = target.position().add(0, target.getBbHeight() * 0.65, 0);
            Vec3 way = cast.ahead();
            double half = target.getBbWidth() / 2;
            Effects.line(
                    cast.level(),
                    dust,
                    chest.subtract(way.scale(half + 0.5)),
                    chest.add(way.scale(half)),
                    0.1);
        }

        /** Each a wrist out of the ground and fingers that close over the feet. */
        private void hands() {
            double radius = target.getBbWidth() / 2 + 0.25;
            for (int i = 0; i < HANDS_AROUND; i++) {
                double angle = Math.PI * 2 * (i + 0.5) / HANDS_AROUND;
                Vec3 out = new Vec3(Math.cos(angle), 0, Math.sin(angle));
                Vec3 side = new Vec3(-out.z, 0, out.x);
                Vec3 wrist = target.position().add(out.scale(radius));
                Vec3 palm = wrist.add(0, 0.45, 0);
                Effects.line(cast.level(), dust, wrist, palm, 0.15);
                for (int finger = -1; finger <= 1; finger++) {
                    Vec3 tip = palm.add(side.scale(finger * 0.16)).subtract(out.scale(0.3));
                    Effects.line(cast.level(), dust, palm, tip.add(0, 0.08, 0), 0.15);
                }
            }
        }
    }
}
