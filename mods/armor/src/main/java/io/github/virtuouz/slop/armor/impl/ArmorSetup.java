package io.github.virtuouz.slop.armor.impl;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.impl.effect.ArmorEffects;
import io.github.virtuouz.slop.armor.impl.gem.ArmorGems;
import io.github.virtuouz.slop.core.api.gear.Gear;

/** Registers everything, in the order in which it is needed. */
public final class ArmorSetup {
    private ArmorSetup() {}

    public static void register() {
        ArmorConfig.register();
        ArmorRegistries.register();
        ArmorGems.register();
        ArmorReroll.register();
        Gear.register(SlopArmor.id("armor"), new ArmorGear());
        ArmorWorkbench.register();
        ArmorEffects.register();
        ArmorSettings.register();
        Weight.register();
        ArmorLoot.register();
        ArmorCommand.register();
    }
}
