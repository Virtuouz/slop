package io.github.virtuouz.slop.weapons.impl.gem;

import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import net.minecraft.resources.ResourceLocation;

/** The registry behind the API, and this mod's own behaviors. */
public final class GemTypes {
    private GemTypes() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopWeapons.MOD_ID, path);
    }

    static void register() {
        Seed.register();
        GemBehaviors.register(Seed.ID, Seed.CODEC);
        GemBehaviors.register(BloodDebt.ID, BloodDebt.CODEC);
        GemBehaviors.register(Shade.ID, Shade.CODEC);
        GemBehaviors.register(OneHanded.ID, OneHanded.CODEC);
    }
}
