package io.github.virtuouz.slop.metals.impl;

import java.util.Map;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Tells whoever hits an ore with too weak a tool so, and keeps the ore. */
public final class WrongPickaxe {
    private static final int SPARK_TICKS = 5;
    private static final int TEXT_TICKS = 200;

    /** What a player was told last, and when. */
    private static final class Told {
        private long sparks = Long.MIN_VALUE / 2;
        private long text = Long.MIN_VALUE / 2;
        private Component said = Component.empty();
    }

    private static final Map<ServerPlayer, Told> TOLD = new WeakHashMap<>();

    private WrongPickaxe() {}

    public static void register() {
        AttackBlockCallback.EVENT.register((player, level, hand, at, side) -> {
            if (player instanceof ServerPlayer server
                    && !server.isSpectator()
                    && level.mayInteract(server, at)
                    && !server.blockActionRestricted(
                            level, at, server.gameMode.getGameModeForPlayer())) {
                BlockState state = level.getBlockState(at);
                if (Chain.holds(server, state)) {
                    tell(server, state, at, side);
                }
            }
            // The hit itself goes on as ever, only without progress.
            return InteractionResult.PASS;
        });
        // For what breaks blocks in a player's name without hitting them first.
        PlayerBlockBreakEvents.BEFORE.register(
                (level, player, at, state, entity) -> !Chain.holds(player, state));
    }

    private static void tell(ServerPlayer player, BlockState state, BlockPos at, Direction side) {
        long now = player.server.getTickCount();
        Told told = TOLD.computeIfAbsent(player, key -> new Told());
        ItemStack held = player.getMainHandItem();
        // A bare hand strikes no sparks.
        if (held.has(DataComponents.TOOL) && now - told.sparks >= SPARK_TICKS) {
            told.sparks = now;
            sparks(player.serverLevel(), at, side);
        }
        Component text = text(held, state);
        if (now - told.text >= TEXT_TICKS || !text.equals(told.said)) {
            told.text = now;
            told.said = text;
            player.displayClientMessage(text, true);
        }
    }

    static Component text(ItemStack held, BlockState state) {
        Chain chain = Chain.current();
        int level = chain.need(state).map(Chain.Need::level).orElse(0);
        // A pickaxe that is good enough for the chain fails at a rule of another mod.
        boolean known =
                chain.level(held) < level || held.getItem().getDestroySpeed(held, state) <= 1;
        return chain.pickaxe(level)
                .filter(pickaxe -> known)
                .map(pickaxe ->
                        Component.translatable(
                                "message.slop_metals.needs", pickaxe.getDescription()))
                .orElseGet(() -> Component.translatable("message.slop_metals.needs_better"));
    }

    private static void sparks(ServerLevel level, BlockPos at, Direction side) {
        Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
        Vec3 face = Vec3.atCenterOf(at).add(out.scale(0.55));
        // Spread over the face, not into the stone.
        double x = side.getAxis() == Direction.Axis.X ? 0.02 : 0.2;
        double y = side.getAxis() == Direction.Axis.Y ? 0.02 : 0.2;
        double z = side.getAxis() == Direction.Axis.Z ? 0.02 : 0.2;
        level.sendParticles(ParticleTypes.WAX_ON, face.x, face.y, face.z, 5, x, y, z, 2);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, face.x, face.y, face.z, 4, x, y, z, 0.6);
        level.playSound(null, at, SoundEvents.NETHERITE_BLOCK_HIT, SoundSource.BLOCKS, 0.9F, 0.55F);
    }
}
