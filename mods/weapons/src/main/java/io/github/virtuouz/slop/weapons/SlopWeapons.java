package io.github.virtuouz.slop.weapons;

import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import io.github.virtuouz.slop.weapons.impl.Trades;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.zergit.Zergit;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopWeapons implements ModInitializer {
    public static final String MOD_ID = "slop_weapons";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        WeaponItems.register();
        Zergit.register();
        DualWield.oneHandedWhen(Weapons::oneHanded);
        WeaponGuard.provide(Trades::guard);
    }
}
