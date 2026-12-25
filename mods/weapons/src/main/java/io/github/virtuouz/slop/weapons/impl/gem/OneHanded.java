package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** Lets one hand hold its weapon, so that a two-handed one can be one of a pair. */
record OneHanded() implements GemBehavior {
    static final ResourceLocation ID = GemTypes.id("one_handed");
    static final MapCodec<OneHanded> CODEC = MapCodec.unit(OneHanded::new);

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public List<Component> describe() {
        return List.of(Component.translatable("tooltip.slop_weapons.one_handed"));
    }

    @Override
    public boolean oneHanded() {
        return true;
    }
}
