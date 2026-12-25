package io.github.virtuouz.slop.core.api.gear;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.effect.Trigger;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * One rolled effect on a piece of gear.
 *
 * @param data empty if no file describes it
 * @param strength what its share pays for; for a sleeping one what it would pay for
 * @param asleep why it does nothing, if so
 */
public record GearEffect(
        ResourceLocation id,
        Optional<EffectData> data,
        double strength,
        Optional<Component> asleep) {
    private static final String ENGINE = "slop_combat";

    /**
     * Why an effect can't act here: its mod is missing, or nothing can set it off. Empty if it can.
     *
     * @param engine whether the combat engine is at work, see {@link CombatSignals#isActive}
     */
    public static Optional<Component> unable(EffectData effect, GearSlot slot, boolean engine) {
        if (!effect.slots().contains(slot)) {
            return Optional.of(Component.translatable("tooltip.slop_weapons.asleep.wrong_slot"));
        }
        Optional<String> missing =
                effect.requires()
                        .filter(mod ->
                                !FabricLoader.getInstance().isModLoaded(mod)
                                        || mod.equals(ENGINE) && !engine);
        if (missing.isEmpty()
                && !engine
                && (effect.oneHanded()
                        || effect.trigger().map(Trigger::needsEngine).orElse(false))) {
            missing = Optional.of(ENGINE);
        }
        return missing.map(mod ->
                Component.translatable(
                        "tooltip.slop_weapons.asleep.needs",
                        Component.translatableWithFallback("mod.slop_weapons." + mod, mod)));
    }
}
