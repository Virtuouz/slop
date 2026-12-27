package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.Cast;
import io.github.virtuouz.slop.magic.api.SpellAction;
import net.minecraft.resources.ResourceLocation;

/**
 * Whatever weapon effects can do, such as bleeding or slowing. Its {@code $strength} is the
 * spell's.
 */
record WeaponEffect(Action effect) implements SpellAction {
    static final ResourceLocation TYPE = SlopMagic.id("effect");

    static final MapCodec<WeaponEffect> CODEC =
            Actions.codec().fieldOf("effect").xmap(WeaponEffect::new, WeaponEffect::effect);

    @Override
    public ResourceLocation type() {
        return TYPE;
    }

    @Override
    public void run(Cast cast) {
        effect.run(
                new EffectContext(
                        cast.caster(),
                        cast.target(),
                        cast.spell(),
                        TYPE,
                        cast.grown().strength(),
                        0));
    }
}
