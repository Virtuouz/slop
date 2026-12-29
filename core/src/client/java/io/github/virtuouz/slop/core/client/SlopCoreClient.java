package io.github.virtuouz.slop.core.client;

import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.core.api.effect.Shape;
import io.github.virtuouz.slop.core.api.gear.tooltip.TooltipLines;
import io.github.virtuouz.slop.core.client.choice.ChoiceControls;
import io.github.virtuouz.slop.core.client.look.MovingLooks;
import io.github.virtuouz.slop.core.client.scene.ClientScenes;
import io.github.virtuouz.slop.core.client.sky.SceneSkies;
import io.github.virtuouz.slop.core.client.trait.TraitLooks;
import io.github.virtuouz.slop.core.client.trait.TraitTooltip;
import io.github.virtuouz.slop.core.impl.choice.ChoiceServer;
import io.github.virtuouz.slop.core.impl.effect.EffectsPayload;
import io.github.virtuouz.slop.core.impl.gear.GearSettings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

public final class SlopCoreClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        if (ChoiceServer.enabled()) {
            ChoiceControls.register();
        }
        AnvilMarks.register();
        BagLooks.register();
        MovingLooks.register();
        ClientScenes.register();
        SceneSkies.register();
        TraitLooks.register();
        TraitTooltip.register();
        GearSettings.synced().ifPresent(SettingsReceiver::register);
        // Vanilla draws a line as long as it is, off the screen if need be. Slop Tooltips wraps.
        var tooltips = FabricLoader.getInstance().getModContainer("slop_tooltips");
        if (tooltips.isEmpty()) {
            TooltipLines.wrapWith(LineWrap::wrap);
        } else {
            GearGroups.register(
                    tooltips.get().getMetadata().containsCustomValue("slop:tooltip_groups"));
        }
        // The particles of the server's drawings.
        ClientPlayNetworking.registerGlobalReceiver(
                EffectsPayload.TYPE,
                (payload, context) -> show(payload, context.client().level, context.player()));
    }

    private static void show(EffectsPayload payload, ClientLevel level, LocalPlayer player) {
        Vec3 eye = Vec3.atCenterOf(BlockPos.containing(player.position()));
        for (EffectsPayload.Drawing drawing : payload.drawings()) {
            // As with the game's packets, a cloud is in range as a whole; of a line or an arc
            // each particle is by itself.
            boolean whole = drawing.shape() instanceof Shape.Cloud;
            drawing.shape()
                    .particles(
                            level.random,
                            (x, y, z, vx, vy, vz) -> {
                                boolean near =
                                        eye.distanceToSqr(x, y, z) < Effects.RANGE * Effects.RANGE;
                                if (near || whole) {
                                    level.addParticle(drawing.particle(), x, y, z, vx, vy, vz);
                                } else if (drawing.warning()) {
                                    // Shown however far off it is.
                                    level.addParticle(
                                            drawing.particle(), true, x, y, z, vx, vy, vz);
                                }
                            });
        }
    }
}
