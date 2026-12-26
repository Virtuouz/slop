package io.github.virtuouz.slop.downed.impl;

import io.github.virtuouz.slop.downed.SlopDowned;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * Holds what a player who is down can do at fixed values, whatever their gear and effects say. As
 * attributes, since those reach every player's game, also one without the mod.
 */
final class Pins {
    private static final ResourceLocation ID = SlopDowned.id("down");
    private static final List<Holder<Attribute>> ALL =
            List.of(
                    Attributes.MAX_HEALTH,
                    Attributes.MOVEMENT_SPEED,
                    Attributes.SNEAKING_SPEED,
                    Attributes.JUMP_STRENGTH);

    private Pins() {}

    static void hold(ServerPlayer player, DownedConfig config) {
        pin(player, Attributes.MAX_HEALTH, config.downedHealth());
        double walks = player.getAbilities().getWalkingSpeed();
        pin(player, Attributes.MOVEMENT_SPEED, walks * config.crawlSpeedPercent() / 100);
        // A game that knows of the crawling slows it once more by this, one that doesn't won't.
        pin(player, Attributes.SNEAKING_SPEED, 1);
        pin(player, Attributes.JUMP_STRENGTH, 0);
    }

    static void letGo(ServerPlayer player) {
        for (Holder<Attribute> each : ALL) {
            AttributeInstance attribute = player.getAttribute(each);
            if (attribute != null) {
                attribute.removeModifier(ID);
            }
        }
    }

    private static void pin(ServerPlayer player, Holder<Attribute> which, double wanted) {
        AttributeInstance attribute = player.getAttribute(which);
        if (attribute == null || Math.abs(attribute.getValue() - wanted) < 1.0E-4) {
            return;
        }
        attribute.removeModifier(ID);
        double value = attribute.getValue();
        if (value > 0) {
            attribute.addTransientModifier(
                    new AttributeModifier(ID, wanted / value - 1, Operation.ADD_MULTIPLIED_TOTAL));
        }
    }
}
