package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.Running;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;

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
        final int number = SpellShape.next();
        int age;
        int left;

        Grip(Cast cast, LivingEntity target, int ticks) {
            this.cast = cast;
            this.target = target;
            left = ticks;
        }

        @Override
        public boolean tick() {
            if (!target.isAlive() || target.isRemoved() || target.level() != cast.level()) {
                return false;
            }
            if (age % REDRAW == 0) draw(left);
            age++;
            return --left > 0;
        }

        private void draw(int remaining) {
            new SpellShape(
                            number,
                            cast.painter(by.getSerializedName()),
                            target.position(),
                            cast.ahead(),
                            target.getId(),
                            target.getBbWidth(),
                            target.getBbHeight(),
                            1,
                            0,
                            age,
                            remaining)
                    .show(cast);
        }

        @Override
        public void end() {
            draw(0);
        }
    }
}
