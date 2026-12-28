package io.github.virtuouz.slop.metals.client;

import io.github.virtuouz.slop.metals.SlopMetals;
import io.github.virtuouz.slop.metals.impl.anvil.SmithMoves;
import io.github.virtuouz.slop.metals.impl.anvil.Smithing;
import io.github.virtuouz.slop.metals.impl.anvil.Workpiece;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** The own player's clicks on an anvil with their metal on it: each is a blow of the hammer. */
final class Hammering {
    private Hammering() {}

    static void register() {
        SmithMoves.register();
        // Before a mod that strikes with weapons, which would swing one at the anvil.
        ResourceLocation first = SlopMetals.id("hammer");
        ClientPreAttackCallback.EVENT.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        ClientPreAttackCallback.EVENT.register(
                first,
                (game, player, clicks) -> {
                    Workpiece piece = pointedAt(game, player);
                    if (piece == null) {
                        return false;
                    }
                    if (clicks > 0) {
                        blow(player, piece);
                    }
                    // Holding the key doesn't break the anvil either.
                    return true;
                });
        UseBlockCallback.EVENT.addPhaseOrdering(first, Event.DEFAULT_PHASE);
        UseBlockCallback.EVENT.register(
                first,
                (player, level, hand, hit) -> {
                    if (!level.isClientSide()
                            || !(player instanceof LocalPlayer own)
                            || !own.isLocalPlayer()) {
                        return InteractionResult.PASS;
                    }
                    Workpiece piece = pointedAt(own, hit.getBlockPos());
                    if (piece == null) {
                        return InteractionResult.PASS;
                    }
                    if (hand == InteractionHand.MAIN_HAND) {
                        blow(own, piece);
                    }
                    // The server hears of the blow, not that the anvil was used.
                    return InteractionResult.FAIL;
                });
    }

    private static Workpiece pointedAt(Minecraft game, LocalPlayer player) {
        return game.hitResult instanceof BlockHitResult hit
                        && hit.getType() == HitResult.Type.BLOCK
                ? pointedAt(player, hit.getBlockPos())
                : null;
    }

    private static Workpiece pointedAt(LocalPlayer player, BlockPos pos) {
        Workpiece piece = SmithMoves.piece(player);
        return piece != null && piece.anvil().equals(pos) ? piece : null;
    }

    private static void blow(LocalPlayer player, Workpiece piece) {
        if (piece.click()) {
            ClientPlayNetworking.send(new Smithing.Blow(piece.getId()));
            // For those whose game draws no hammer.
            player.swing(InteractionHand.MAIN_HAND);
        }
    }
}
