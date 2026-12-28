package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import io.github.virtuouz.slop.magic.api.SpellShape;
import java.util.List;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/** One close strike, even when a crowd stands in reach. */
record Bite(double reach, List<SpellAction> inside) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("bite");
    static final MapCodec<Bite> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("reach", 0.5, 16)
                                            .fieldOf("reach")
                                            .forGetter(Bite::reach),
                                    SpellActions.list().fieldOf("actions").forGetter(Bite::inside))
                            .apply(i, Bite::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.RANGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return SpellAction.blows(inside, grown, shots);
    }

    @Override
    public void run(Cast cast) {
        Sight sight =
                Sight.along(cast, cast.from(), cast.look(), cast.grown().of(Grows.RANGE, reach));
        double distance = Math.max(1.55, cast.from().distanceTo(sight.end()));
        new SpellShape(
                        SpellShape.next(),
                        cast.painter("bite"),
                        cast.from().add(cast.look().scale(distance)),
                        cast.look(),
                        0,
                        1,
                        0,
                        1,
                        0,
                        0,
                        12)
                .show(cast);
        if (sight.hit() instanceof Wick wick) wick.hit();
        else if (sight.hit() != null)
            SpellAction.runAll(inside, cast.at(sight.end()).on(Sight.body(sight.hit())));
    }
}
