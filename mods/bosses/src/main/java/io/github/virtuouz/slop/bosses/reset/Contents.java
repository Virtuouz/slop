package io.github.virtuouz.slop.bosses.reset;

import java.util.List;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * What blocks and entities hold, dropped before they go: a share in each tick, and nothing twice.
 */
public final class Contents {
    private final ServerLevel level;
    private final UnaryOperator<Vec3> to;
    private int quota;
    long containers;
    long stacks;

    /**
     * @param to where something lands, given where it was
     */
    public Contents(ServerLevel level, UnaryOperator<Vec3> to) {
        this.level = level;
        this.to = to;
    }

    /** How many stacks may drop from now on. */
    public void allow(int stacks) {
        quota = stacks;
    }

    void count(BlockPos pos) {
        BlockEntity found = level.getBlockEntity(pos);
        long held = 0;
        if (found instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                held += container.getItem(slot).isEmpty() ? 0 : 1;
            }
            // Keeps them, and drops as one.
            if (found instanceof ShulkerBoxBlockEntity) {
                held = Math.min(held, 1);
            }
            containers++;
        } else if (found instanceof LecternBlockEntity lectern) {
            held = lectern.getBook().isEmpty() ? 0 : 1;
            containers++;
        } else if (found instanceof CampfireBlockEntity campfire) {
            held = campfire.getItems().stream().filter(stack -> !stack.isEmpty()).count();
            containers++;
        }
        stacks += held;
    }

    /**
     * Drops what a block holds, as far as this tick's share goes. What has dropped is no longer in
     * the block, so it can't drop twice.
     */
    public boolean empty(BlockPos pos, BlockState state) {
        BlockEntity found = level.getBlockEntity(pos);
        if (found == null) {
            return true;
        }
        Vec3 at = Vec3.atCenterOf(pos);
        boolean holds = false;
        if (found instanceof ShulkerBoxBlockEntity box) {
            if (!box.isEmpty()) {
                if (quota == 0) {
                    return false;
                }
                Block.getDrops(state, level, pos, box).forEach(stack -> drop(at, stack));
                box.clearContent();
                holds = true;
            }
        } else if (found instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (!container.getItem(slot).isEmpty()) {
                    if (quota == 0) {
                        container.setChanged();
                        return false;
                    }
                    drop(at, container.removeItemNoUpdate(slot));
                    holds = true;
                }
            }
        } else if (found instanceof LecternBlockEntity lectern) {
            if (!lectern.getBook().isEmpty()) {
                if (quota == 0) {
                    return false;
                }
                drop(at, lectern.getBook().copy());
                lectern.clearContent();
                LecternBlock.resetBookState(null, level, pos, level.getBlockState(pos), false);
                holds = true;
            }
        } else if (found instanceof CampfireBlockEntity campfire) {
            List<ItemStack> items = campfire.getItems();
            for (int slot = 0; slot < items.size(); slot++) {
                if (!items.get(slot).isEmpty()) {
                    if (quota == 0) {
                        return false;
                    }
                    drop(at, items.set(slot, ItemStack.EMPTY));
                    holds = true;
                }
            }
        }
        if (holds) {
            found.setChanged();
            containers++;
        }
        return true;
    }

    /** Lays one stack down, wherever things that were here go. */
    public void drop(Vec3 at, ItemStack stack) {
        if (!stack.isEmpty()) {
            Vec3 place = to.apply(at);
            ItemEntity item = new ItemEntity(level, place.x, place.y, place.z, stack, 0, 0, 0);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
            quota--;
            stacks++;
        }
    }

    void count(Entity entity) {
        if (entity instanceof Container container) {
            containers++;
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                stacks += container.getItem(slot).isEmpty() ? 0 : 1;
            }
        } else if (entity instanceof ArmorStand stand) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                stacks += stand.getItemBySlot(slot).isEmpty() ? 0 : 1;
            }
        } else if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
            stacks++;
        }
    }

    /** The same for what an entity holds or wears. */
    public boolean empty(Entity entity) {
        if (entity instanceof Container container) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                if (!container.getItem(slot).isEmpty()) {
                    if (quota == 0) {
                        return false;
                    }
                    drop(entity.position(), container.removeItemNoUpdate(slot));
                }
            }
            containers++;
        } else if (entity instanceof ArmorStand stand) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                ItemStack worn = stand.getItemBySlot(slot);
                if (!worn.isEmpty()) {
                    if (quota == 0) {
                        return false;
                    }
                    stand.setItemSlot(slot, ItemStack.EMPTY);
                    drop(entity.position(), worn);
                }
            }
        } else if (entity instanceof ItemFrame frame && !frame.getItem().isEmpty()) {
            if (quota == 0) {
                return false;
            }
            ItemStack shown = frame.getItem().copy();
            frame.setItem(ItemStack.EMPTY);
            drop(entity.position(), shown);
        }
        return true;
    }
}
