package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.cast.Missiles;
import net.minecraft.resources.ResourceLocation;

/**
 * Flies straight ahead and strikes the first thing in its way. Strength is damage.
 *
 * @param speed in blocks a second
 * @param burst how far around the strike others get half of it, or 0
 */
public record Missile(double damage, double speed, double range, double burst)
        implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("missile");

    static final MapCodec<Missile> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    DataCodecs.number("damage", 0, 1000)
                                            .fieldOf("damage")
                                            .forGetter(Missile::damage),
                                    DataCodecs.number("speed", 1, 200)
                                            .fieldOf("speed")
                                            .forGetter(Missile::speed),
                                    DataCodecs.number("range", 1, 64)
                                            .fieldOf("range")
                                            .forGetter(Missile::range),
                                    DataCodecs.number("burst", 0, 16)
                                            .optionalFieldOf("burst", 0.0)
                                            .forGetter(Missile::burst))
                            .apply(i, Missile::new));

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void cast(Cast cast) {
        Missiles.shoot(
                cast.caster(),
                new Missile(damage * cast.strength(), speed, range, burst),
                cast.color(),
                true);
    }
}
