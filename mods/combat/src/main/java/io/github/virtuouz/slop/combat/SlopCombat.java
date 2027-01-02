package io.github.virtuouz.slop.combat;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.CombatConfig;
import io.github.virtuouz.slop.combat.impl.Combos;
import io.github.virtuouz.slop.combat.impl.JoinCheck;
import io.github.virtuouz.slop.combat.impl.Rolls;
import io.github.virtuouz.slop.combat.impl.Shows;
import io.github.virtuouz.slop.combat.impl.StaggerBars;
import io.github.virtuouz.slop.combat.impl.Staminas;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.Weights;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.ability.Cooldowns;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.dual.Dual;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.creature.CreatureMoves;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.PlayerMoves;
import io.github.virtuouz.slop.combat.impl.move.hit.PlayerStrikes;
import io.github.virtuouz.slop.combat.impl.move.net.MoveMessages;
import io.github.virtuouz.slop.combat.impl.net.Messages;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.combat.WeaponGuard;
import io.github.virtuouz.slop.core.api.combat.WeaponKinds;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class SlopCombat implements ModInitializer {
    public static final String MOD_ID = "slop_combat";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        CombatConfig.register();
        CombatData.register();
        ScytheGrip.register();
        Dual.register();
        DualWield.provide(
                player -> DualWielding.of(player).isPresent(),
                player -> Swings.striking(player).or(() -> PlayerStrikes.striking(player)));
        WeaponKinds.provide(CombatData::choose);
        WeaponGuard.provideBlocks(Blocks::about);
        DualWield.provideTwoHanded(Dual::twoHanded);
        JoinCheck.register();
        Messages.register();
        Combos.register();
        Swings.register();
        Staminas.register();
        Blocks.register();
        Shows.register();
        Rolls.register();
        Weights.register();
        StaggerBars.register();
        MoveData.register();
        MoveMessages.register();
        AbilityData.register();
        Cooldowns.register();
        States.register();
        io.github.virtuouz.slop.combat.impl.weapon.Wounds.register();
        io.github.virtuouz.slop.combat.impl.weapon.WeaponSession.register();
        io.github.virtuouz.slop.combat.impl.weapon.Torn.register();
        // Before the engine, so that a press that waited still counts in the tick that ends a node.
        PlayerMoves.register();
        Engine.register();
        PlayerStrikes.register();
        CreatureMoves.register();
    }
}
