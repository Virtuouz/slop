package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.impl.cast.States;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Gives a state for some seconds: to the player an action around this one found, or else to the
 * caster.
 *
 * @param amount what the state makes of it. It grows with damage
 */
record Grant(ResourceLocation state, double seconds, double amount) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("grant");

    static final MapCodec<Grant> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    States.CODEC.fieldOf("state").forGetter(Grant::state),
                                    DataCodecs.number("seconds", 0.05, 600)
                                            .fieldOf("seconds")
                                            .forGetter(Grant::seconds),
                                    DataCodecs.number("amount", 0, 1000)
                                            .optionalFieldOf("amount", 1.0)
                                            .forGetter(Grant::amount))
                            .apply(i, Grant::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        if (cast.target().orElse(cast.caster()) instanceof ServerPlayer player) {
            States.give(
                    player,
                    state,
                    cast,
                    cast.grown().of(Grows.DAMAGE, amount),
                    cast.grown().ticks(seconds));
        }
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.TIME, Grows.DAMAGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return States.kind(state)
                .blows(grown.of(Grows.TIME, seconds), grown.of(Grows.DAMAGE, amount), shots);
    }
}
