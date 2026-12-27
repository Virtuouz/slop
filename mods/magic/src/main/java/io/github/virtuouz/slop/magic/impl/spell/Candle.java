package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellShape;
import io.github.virtuouz.slop.magic.api.Spells;
import io.github.virtuouz.slop.magic.api.Standing;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** The first hit fixes the strength. The caster owns the burst, whoever struck. */
record Candle(double seconds, double radius, double initial, double full, double charge)
        implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("candle");
    static final MapCodec<Candle> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("seconds", 0.5, 60)
                                            .fieldOf("seconds")
                                            .forGetter(Candle::seconds),
                                    DataCodecs.number("radius", 0.5, 16)
                                            .fieldOf("radius")
                                            .forGetter(Candle::radius),
                                    DataCodecs.number("initial", 0, 100)
                                            .fieldOf("initial")
                                            .forGetter(Candle::initial),
                                    DataCodecs.number("full", 0, 100)
                                            .fieldOf("full")
                                            .forGetter(Candle::full),
                                    DataCodecs.number("charge", 0.05, 60)
                                            .fieldOf("charge")
                                            .forGetter(Candle::charge))
                            .apply(i, Candle::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.DAMAGE, Grows.SIZE, Grows.TIME);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return grown.of(Grows.DAMAGE, Math.max(initial, full));
    }

    @Override
    public void run(Cast cast) {
        if (!cast.level().isLoaded(BlockPos.containing(cast.place()))) return;
        Wick wick = new Wick(Wick.TYPE, cast.level());
        wick.setPos(cast.place());
        if (cast.level().addFreshEntity(wick)) Spells.start(cast, new Burning(cast, wick));
    }

    private Area burst(double blows) {
        return new Area(
                radius,
                360,
                Area.Who.ENEMIES,
                32,
                0,
                0,
                1,
                false,
                Optional.empty(),
                List.of(new Hurt(blows, Optional.empty())));
    }

    @Override
    public List<Shape> outline(Vec3 place, Vec3 ahead, Grown grown) {
        return burst(0).outline(place, ahead, grown);
    }

    private final class Burning extends Standing {
        final Wick wick;
        final int number = SpellShape.next();
        final int lasts;
        final int ready = (int) Math.round(charge * 20);
        int lit = -1;

        Burning(Cast cast, Wick wick) {
            super(cast, cast.place(), cast.grown().ticks(seconds), 1);
            this.wick = wick;
            lasts = cast.grown().ticks(seconds);
            draw(lasts);
        }

        private void draw(int left) {
            new SpellShape(
                            number,
                            cast.painter("candle"),
                            at,
                            cast.ahead(),
                            0,
                            (float) cast.grown().of(Grows.SIZE, radius),
                            360,
                            1,
                            ready,
                            age(),
                            left)
                    .show(cast);
        }

        @Override
        protected void stand() {
            if (wick.isRemoved() || !cast.level().isLoaded(wick.blockPosition())) {
                strike(1);
                return;
            }
            if (wick.struck() && lit < 0) lit = age();
            // Even a shot already in flight must leave time to see the mark.
            if (lit >= 0 && age() >= 4) {
                strike(1);
                wick.discard();
                draw(0);
                double power = Math.min(1, (double) lit / ready);
                Area blast = burst(initial + (full - initial) * power);
                for (var target : blast.found(cast, cast.grown().of(Grows.SIZE, radius))) {
                    SpellAction.runAll(blast.inside(), cast.on(target));
                }
                new SpellShape(
                                SpellShape.next(),
                                cast.painter("burst"),
                                at,
                                cast.ahead(),
                                0,
                                (float) cast.grown().of(Grows.SIZE, radius),
                                0,
                                (float) power,
                                0,
                                0,
                                12)
                        .show(cast);
                cast.level()
                        .playSound(
                                null,
                                at.x,
                                at.y,
                                at.z,
                                SoundEvents.FIREWORK_ROCKET_BLAST,
                                SoundSource.PLAYERS,
                                1,
                                0.6F);
            } else if (age() % 5 == 0) draw(lasts - age());
        }

        @Override
        public void end() {
            if (!wick.isRemoved()) wick.discard();
            draw(0);
        }
    }
}
