package io.github.virtuouz.slop.vigils.client.fire;

import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.fire.Ember;
import io.github.virtuouz.slop.vigils.fire.EmberItem;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;

/** How bright an ember still is, and what one reads on it. The coal itself moves by its model. */
final class EmberLook {
    private EmberLook() {}

    static void register() {
        ItemProperties.register(
                EmberItem.ITEM,
                SlopVigils.id("glow"),
                (stack, level, holder, seed) -> {
                    ClientLevel world = level != null ? level : Minecraft.getInstance().level;
                    Ember ember = EmberItem.ember(stack);
                    return world == null || ember == null ? 0 : ember.glow(world.getGameTime());
                });
        ItemProperties.register(
                EmberItem.ITEM,
                SlopVigils.id("breath"),
                (stack, level, holder, seed) ->
                        holder != null && holder.isUsingItem() && holder.getUseItem() == stack
                                ? 1
                                : 0);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            ClientLevel world = Minecraft.getInstance().level;
            if (stack.is(EmberItem.ITEM) && world != null) {
                lines.addAll(Math.min(1, lines.size()), about(EmberItem.ember(stack), world));
            }
        });
    }

    private static List<Component> about(Ember ember, ClientLevel world) {
        long now = world.getGameTime();
        if (ember == null || ember.isCold(now)) {
            return List.of(line("cold", ChatFormatting.GRAY));
        }
        List<Component> lines = new ArrayList<>();
        long left = ember.left(now);
        if (left >= 0) {
            long minutes = left / 1200;
            lines.add(
                    minutes == 0
                            ? line("last", ChatFormatting.GOLD)
                            : line("left", ChatFormatting.GOLD, minutes));
        }
        lines.add(line("how", ChatFormatting.GRAY));
        if (ember.invites()) {
            lines.add(line("guest", ChatFormatting.GRAY));
        }
        return lines;
    }

    private static Component line(String key, ChatFormatting color, Object... values) {
        return Component.translatable("slop_vigils.ember." + key, values).withStyle(color);
    }
}
