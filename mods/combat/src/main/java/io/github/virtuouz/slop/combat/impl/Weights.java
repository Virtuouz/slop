package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.combat.ArmorWeight;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * The part of an {@link ArmorWeight} that the game keeps in attributes. Rolls, stamina and blocks
 * ask for their part themselves.
 */
public final class Weights {
    /** The modifier on armor and on knockback resistance. */
    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "armor_weight");

    private Weights() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.WEIGHT.server(
                        server -> server.getPlayerList().getPlayers().forEach(Weights::tick)));
    }

    private static void tick(ServerPlayer player) {
        ArmorWeight weight = ArmorWeight.of(player);
        set(
                player,
                Attributes.ARMOR,
                weight.armor() - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        set(
                player,
                Attributes.KNOCKBACK_RESISTANCE,
                weight.knockbackResistance(),
                AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(
            ServerPlayer player,
            Holder<Attribute> attribute,
            double amount,
            AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier now = instance.getModifier(ID);
        if (amount == 0) {
            if (now != null) {
                instance.removeModifier(ID);
            }
        } else if (now == null || now.amount() != amount) {
            // Not saved: without the mod nothing of it is left on the player.
            instance.addOrUpdateTransientModifier(new AttributeModifier(ID, amount, operation));
        }
    }
}
