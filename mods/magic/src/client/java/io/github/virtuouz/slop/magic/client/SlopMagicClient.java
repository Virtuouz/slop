package io.github.virtuouz.slop.magic.client;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines.Kind;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.core.client.choice.ChoiceControls;
import io.github.virtuouz.slop.magic.SlopMagic;
import io.github.virtuouz.slop.magic.impl.JoinCheck;
import io.github.virtuouz.slop.magic.impl.MagicItems;
import io.github.virtuouz.slop.magic.impl.Messages;
import io.github.virtuouz.slop.magic.impl.cast.Ember;
import io.github.virtuouz.slop.magic.impl.cast.ForceStaff;
import io.github.virtuouz.slop.magic.impl.spell.SkinEntity;
import io.github.virtuouz.slop.magic.impl.spell.Wick;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public final class SlopMagicClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientSettings.load();
        if (!CombatSignals.isActive())
            KeyBindingHelper.registerKeyBinding(
                    new KeyMapping(
                            "key.slop_magic.blink", GLFW.GLFW_KEY_R, "key.categories.movement"));
        // A receiver is what tells the server that this game has the mod.
        ClientConfigurationNetworking.registerGlobalReceiver(
                JoinCheck.TYPE, (payload, context) -> {});
        SettingsReceiver.register(Messages.settings());
        Tracer tracer = Tracer.register();
        MagicHud.register(tracer);
        for (var item : List.of(MagicItems.WAND, MagicItems.SPELL_BOOK)) {
            ItemProperties.register(
                    item,
                    SlopMagic.id("set"),
                    (stack, level, entity, seed) -> Weapons.data(stack).gems().isEmpty() ? 0 : 1);
        }
        ColorProviderRegistry.ITEM.register(
                (stack, layer) -> {
                    var level = Minecraft.getInstance().level;
                    var gems = Weapons.data(stack).gems();
                    if (layer != 1 || level == null || gems.isEmpty()) return -1;
                    return Gear.gem(level.registryAccess(), gems.getFirst())
                            .map(gem -> 0xff000000 | gem.color().getValue())
                            .orElse(-1);
                },
                MagicItems.WAND,
                MagicItems.SPELL_BOOK);
        ColorProviderRegistry.ITEM.register(
                (stack, color) ->
                        0xff000000
                                | (ForceStaff.isForceStaff(stack) ? Ember.crystal(color) : color),
                MagicItems.PART_WAND,
                MagicItems.STAFF,
                MagicItems.FORCE_STAFF);
        AimPreview.register(tracer);
        SpellPainters.start();
        EntityRendererRegistry.register(Wick.TYPE, NoopRenderer::new);
        EntityRendererRegistry.register(SkinEntity.TYPE, NoopRenderer::new);
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (stack.is(MagicItems.WAND) || stack.is(MagicItems.PART_WAND)) {
                var options = Minecraft.getInstance().options;
                TooltipLines.title(
                        lines,
                        Kind.ABILITY,
                        line(
                                stack.is(MagicItems.WAND) ? "shoot" : "basic",
                                options.keyAttack.getTranslatedKeyMessage()));
                TooltipLines.title(
                        lines,
                        Kind.ABILITY,
                        line("cast", options.keyUse.getTranslatedKeyMessage()));
                TooltipLines.title(
                        lines,
                        Kind.ABILITY,
                        line("release", options.keyAttack.getTranslatedKeyMessage()));
                TooltipLines.title(lines, Kind.ABILITY, line("cycle", ChoiceControls.nextKey()));
            }
        });
    }

    private static Component line(String name, Component key) {
        return Component.translatable("item.slop_magic.wand." + name, key)
                .withStyle(ChatFormatting.GRAY);
    }
}
