package io.github.virtuouz.slop.events;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.WorldlyContainerHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.TransparentBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

/** A single worker holds the wave's only active crack. */
final class Breach {
    static final TagKey<Block> WEAK =
            TagKey.create(Registries.BLOCK, SlopEvents.id("swarm_breakable"));
    final int duration;
    int left;
    private final ServerLevel level;
    private Mob worker;
    private BlockPos block;
    private BlockState original;
    private int ticks;

    Breach(ServerLevel level, int left, int duration) {
        this.level = level;
        this.left = left;
        this.duration = duration;
    }

    static boolean open(BlockState state) {
        return state.getOptionalValue(BlockStateProperties.OPEN).orElse(false);
    }

    // A tag cannot vouch for arbitrary removal logic or items held in block states.
    private static boolean simple(BlockState state) {
        var block = state.getBlock();
        return block.getClass() == Block.class
                || block instanceof DoorBlock
                || block instanceof LeavesBlock
                || block instanceof TransparentBlock
                || block instanceof IronBarsBlock
                || block instanceof FenceBlock
                || block instanceof FenceGateBlock
                || block instanceof TrapDoorBlock
                || block instanceof SlabBlock && state.getValue(SlabBlock.TYPE) != SlabType.DOUBLE;
    }

    static boolean weak(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(WEAK)
                || state.hasBlockEntity()
                || state.getBlock() instanceof WorldlyContainerHolder
                || state.requiresCorrectToolForDrops()
                || !state.getFluidState().isEmpty()
                || open(state)
                || !simple(state)
                || state.getBlock().asItem() == Items.AIR) return false;
        float strength = state.getDestroySpeed(level, pos);
        return strength >= 0 && strength <= 3;
    }

    private boolean clear(BlockPos pos) {
        var state = Home.state(level, pos);
        if (!weak(level, pos, state)
                || !level.isPositionEntityTicking(pos)
                || !level.getWorldBorder().isWithinBounds(pos)
                || level.getBlockEntity(pos) != null
                || !level.getEntities(
                                (Entity) null,
                                new AABB(pos).inflate(1),
                                entity ->
                                        entity instanceof HangingEntity
                                                || entity instanceof ArmorStand
                                                || entity instanceof Container)
                        .isEmpty()) return false;
        for (var direction : Direction.values()) {
            var p = pos.relative(direction);
            var chunk = level.getChunkSource().getChunkNow(p.getX() >> 4, p.getZ() >> 4);
            if (chunk == null) return false;
            var neighbor = chunk.getBlockState(p);
            if (neighbor.hasBlockEntity()
                    || neighbor.getBlock() instanceof WorldlyContainerHolder
                    || neighbor.getBlock() instanceof FlowerPotBlock
                    || !neighbor.getFluidState().isEmpty()
                    || direction == Direction.UP && neighbor.getBlock() instanceof FallingBlock)
                return false;
        }
        return true;
    }

    boolean allowed(BlockPos pos) {
        if (left <= 0
                || !level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)
                || !clear(pos)) return false;
        var state = Home.state(level, pos);
        if (!(state.getBlock() instanceof DoorBlock))
            return !(Home.state(level, pos.above()).getBlock() instanceof DoorBlock);
        return state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER
                && Home.state(level, pos.above())
                        == state.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER)
                && clear(pos.above());
    }

    void reset() {
        if (worker != null) level.destroyBlockProgress(worker.getId(), block, -1);
        worker = null;
        ticks = 0;
    }

    boolean busy() {
        return worker != null;
    }

    boolean work(Mob mob, BlockPos pos) {
        if (worker != null
                || !pos.closerToCenterThan(mob.position().add(0, 0.9, 0), 2.1)
                || !allowed(pos)) return false;
        worker = mob;
        block = pos;
        original = Home.state(level, pos);
        return true;
    }

    boolean tick(Mob mob) {
        if (worker != mob) return false;
        if (!mob.isAlive()
                || !block.closerToCenterThan(mob.position().add(0, 0.9, 0), 2.1)
                || Home.state(level, block) != original
                || !allowed(block)) {
            reset();
            return false;
        }
        var at = block.getCenter();
        mob.getLookControl().setLookAt(at.x, at.y, at.z);
        if (ticks % 12 == 0) {
            mob.swing(InteractionHand.MAIN_HAND);
            level.playSound(
                    null,
                    block,
                    original.getSoundType().getHitSound(),
                    SoundSource.HOSTILE,
                    1,
                    0.8f);
        }
        if (ticks == 0 || ticks * 10 / duration != (ticks - 1) * 10 / duration)
            level.destroyBlockProgress(mob.getId(), block, ticks * 10 / duration);
        if (++ticks >= duration) {
            reset();
            // Drop one intact item even for glass. The lower half removes the whole door.
            if (level.destroyBlock(block, false, mob)) {
                left--;
                Block.popResource(level, block, new ItemStack(original.getBlock()));
            }
        }
        return true;
    }

    void forget(Mob mob) {
        if (worker == mob) reset();
    }
}
