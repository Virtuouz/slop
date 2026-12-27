package io.github.virtuouz.slop.magic.impl.spell;

import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.api.SpellAction;
import io.github.virtuouz.slop.magic.api.SpellActions;
import io.github.virtuouz.slop.magic.api.SpellStates;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;

/** The actions and states that come with this mod. */
public final class BuiltIn {
    /** Damage of all spells and shots, so that a mod can tell it apart. */
    public static final ResourceKey<DamageType> DAMAGE =
            ResourceKey.create(Registries.DAMAGE_TYPE, SlopMagic.id("spell"));

    public static final ResourceLocation SPLIT_SHOTS = SlopMagic.id("split_shots");

    private BuiltIn() {}

    public static void register() {
        SkinEntity.register();
        Wick.register();
        registerTypes();
    }

    /** A plain shot of one blow. */
    public static SpellAction shot(double speed, double range) {
        return new Bolt(speed, range, 0.8, List.of(new Hurt(1, Optional.empty())));
    }

    /** Without what needs the game's registries to be open, for tests. */
    public static void registerTypes() {
        SpellStates.register(SPLIT_SHOTS, new SplitShots());

        SpellActions.register(Bite.TYPE, Bite.CODEC);
        SpellActions.register(Beam.TYPE, Beam.CODEC);
        SpellActions.register(Candle.TYPE, Candle.CODEC);
        SpellActions.register(Bolt.TYPE, Bolt.CODEC);
        SpellActions.register(Area.TYPE, Area.CODEC);
        SpellActions.register(Hurt.TYPE, Hurt.CODEC);
        SpellActions.register(Throw.TYPE, Throw.CODEC);
        SpellActions.register(Hold.TYPE, Hold.CODEC);
        SpellActions.register(WeaponEffect.TYPE, WeaponEffect.CODEC);
        SpellActions.register(Slide.TYPE, Slide.CODEC);
        SpellActions.register(Grant.TYPE, Grant.CODEC);
        SpellActions.register(Fence.TYPE, Fence.CODEC);
        SpellActions.register(Skin.TYPE, Skin.CODEC);
    }
}
