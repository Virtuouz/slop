package io.github.virtuouz.slop.poi.world;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;

/** Which doors of a dimension open to the key of which kind of place. */
final class Locks extends SavedData {
    private static final String NAME = "slop_poi_locks";

    private final CompoundTag doors;

    private Locks(CompoundTag doors) {
        this.doors = doors;
    }

    private static Locks of(ServerLevel level) {
        return level.getDataStorage()
                .computeIfAbsent(
                        new Factory<>(
                                () -> new Locks(new CompoundTag()),
                                (tag, registries) -> new Locks(tag.getCompound("doors")),
                                null),
                        NAME);
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("doors", doors);
        return tag;
    }

    /** Chunks are made beside the server's thread, which alone may touch what is saved here. */
    static void add(ServerLevel level, BlockPos pos, String poi) {
        level.getServer()
                .execute(() -> {
                    Locks locks = of(level);
                    locks.doors.putString(key(pos), poi);
                    locks.setDirty();
                });
    }

    private static String key(BlockPos pos) {
        return Long.toString(pos.asLong());
    }

    static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                level instanceof ServerLevel server && !player.isSpectator()
                        ? use(server, player, hand, hit.getBlockPos())
                        : InteractionResult.PASS);
    }

    private static InteractionResult use(
            ServerLevel level, Player player, InteractionHand hand, BlockPos at) {
        BlockState state = level.getBlockState(at);
        if (!(state.getBlock() instanceof DoorBlock door)) {
            return InteractionResult.PASS;
        }
        BlockPos pos = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? at.below() : at;
        Locks locks = of(level);
        String poi = locks.doors.getString(key(pos));
        if (poi.isEmpty()) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (KeyItem.opens(held, poi)) {
            boolean open = !state.getValue(DoorBlock.OPEN);
            door.setOpen(null, level, level.getBlockState(pos), pos, open);
            sound(level, pos, SoundEvents.VAULT_INSERT_ITEM);
            return InteractionResult.SUCCESS;
        }
        if (hand == InteractionHand.MAIN_HAND
                && !KeyItem.opens(player.getOffhandItem(), poi)
                && !state.getValue(DoorBlock.OPEN)) {
            player.displayClientMessage(
                    Component.literal("Locked. It takes the ").append(KeyItem.name(poi)), true);
            sound(level, pos, SoundEvents.VAULT_INSERT_ITEM_FAIL);
        }
        return InteractionResult.PASS;
    }

    private static void sound(Level level, BlockPos pos, net.minecraft.sounds.SoundEvent sound) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 1);
    }
}
