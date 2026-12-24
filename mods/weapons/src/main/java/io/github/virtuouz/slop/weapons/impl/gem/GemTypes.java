package io.github.virtuouz.slop.weapons.impl.gem;

import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.api.gem.GemBehavior;
import io.github.virtuouz.slop.weapons.api.gem.GemBehaviors;
import io.github.virtuouz.slop.weapons.impl.effect.TypeRegistry;
import net.minecraft.resources.ResourceLocation;

/** The registry behind the API, and this mod's own behaviors. */
public final class GemTypes {
    public static final TypeRegistry<GemBehavior> BEHAVIORS =
            new TypeRegistry<>("behavior", GemBehavior::type);

    private GemTypes() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    static void register() {
        GemBehaviors.register(BloodDebt.ID, BloodDebt.CODEC);
        GemBehaviors.register(Shade.ID, Shade.CODEC);
        GemBehaviors.register(OneHanded.ID, OneHanded.CODEC);
    }
}
