package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.Grown;
import io.github.virtuouz.slop.magic.api.Grows;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.impl.MagicConfig;
import io.github.virtuouz.slop.magic.impl.cast.Cooldowns;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;

/**
 * Damage.
 *
 * @param blows how many light hits of a sword of the same material it is worth
 * @param restAfterKill seconds the spell rests if this kills, or empty for no change
 */
record Hurt(double blows, Optional<Double> restAfterKill) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("hurt");

    static final MapCodec<Hurt> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("blows", 0, 100)
                                            .fieldOf("blows")
                                            .forGetter(Hurt::blows),
                                    DataCodecs.number("rest_after_kill", 0, 3600)
                                            .optionalFieldOf("rest_after_kill")
                                            .forGetter(Hurt::restAfterKill))
                            .apply(i, Hurt::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        cast.target()
                .filter(target -> target.isAlive())
                .ifPresent(target -> {
                    Effects.damage(cast.caster(), target, cast.damage(blows), BuiltIn.DAMAGE);
                    if (target.isDeadOrDying() && cast.source().rests()) {
                        restAfterKill.ifPresent(seconds ->
                                Cooldowns.shorten(
                                        cast.caster(),
                                        cast.spell(),
                                        MagicConfig.ticks(
                                                seconds * MagicConfig.get().cooldownFactor())));
                    }
                });
    }

    @Override
    public boolean needsTarget() {
        return true;
    }

    @Override
    public Set<Grows> grows() {
        return Set.of(Grows.DAMAGE);
    }

    @Override
    public double blows(Grown grown, double shots) {
        return grown.of(Grows.DAMAGE, blows);
    }
}
