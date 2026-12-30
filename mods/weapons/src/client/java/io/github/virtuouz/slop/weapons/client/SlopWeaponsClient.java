package io.github.virtuouz.slop.weapons.client;

import io.github.virtuouz.slop.core.api.combat.Abilities;
import io.github.virtuouz.slop.core.api.combat.CombatOnly;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.client.AbilityKeys;
import io.github.virtuouz.slop.core.client.BenchScreen;
import io.github.virtuouz.slop.core.client.SettingsReceiver;
import io.github.virtuouz.slop.weapons.SlopWeapons;
import io.github.virtuouz.slop.weapons.impl.Network;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

public final class SlopWeaponsClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        BenchScreen.register(
                Workbench.MENU,
                ResourceLocation.fromNamespaceAndPath(
                        SlopWeapons.MOD_ID, "textures/gui/weapon_workbench.png"));
        // Equipping a weapon can swallow the very input that would stop the old tool.
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.gameMode != null
                    && client.gameMode.isDestroying()
                    && client.player != null
                    && client.player.getMainHandItem().getItem() instanceof CombatOnly) {
                client.gameMode.stopDestroyBlock();
            }
        });
        GemVisuals.register();
        SpellLight.register();
        OtherTooltips.register();
        WeaponModels.register();
        BiterView.register();
        Network.viewer(() -> Minecraft.getInstance().player);
        if (FabricLoader.getInstance().isModLoaded("slop_tooltips")) {
            SlopTooltipsSupport.register();
        }
        if (!CombatSignals.isActive()) {
            AbilityKeys.register(
                    "key.categories.slop_weapons",
                    slot -> {
                        var player = Minecraft.getInstance().player;
                        if (Network.standalone(player, player.getMainHandItem(), slot).isEmpty()
                                || !ClientPlayNetworking.canSend(Network.Press.TYPE)) return false;
                        ClientPlayNetworking.send(new Network.Press(slot));
                        return true;
                    });
            ItemTooltipCallback.EVENT.register((stack, context, flags, lines) -> {
                var player = Minecraft.getInstance().player;
                if (player == null) return;
                var ids = Abilities.own(player.registryAccess(), stack);
                for (int i = 0; i < ids.size() && i + 2 <= Abilities.SLOTS; i++) {
                    var skill = Abilities.skill(player.registryAccess(), ids.get(i));
                    if (skill.isPresent())
                        TooltipLines.title(
                                lines,
                                TooltipLines.Kind.ABILITY,
                                AbilityKeys.label(i + 2)
                                        .append(skill.get().name())
                                        .withStyle(ChatFormatting.GOLD));
                }
            });
        }
        SettingsReceiver.register(Network.settings());
    }
}
