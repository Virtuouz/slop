package io.github.virtuouz.slop.combat;

import io.github.virtuouz.slop.combat.impl.JoinCheck;
import net.fabricmc.api.ModInitializer;

public final class SlopCombat implements ModInitializer {
    public static final String MOD_ID = "slop_combat";

    @Override
    public void onInitialize() {
        JoinCheck.register();
    }
}
