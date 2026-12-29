package io.github.virtuouz.slop.packs.impl;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.packs.SlopPacks;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The window of a pack that is worn or lies in the inventory. */
public final class PackMenu extends AbstractContainerMenu {
    /** The button that puts the pack on or takes it off. */
    public static final int WEAR = 0;

    static final int WORN = -1;

    // Where things are in the window's picture.
    public static final int TOP = 18;
    public static final int SLOT = 18;
    private static final int LEFT = 8;
    private static final int COLUMNS = 9;

    /**
     * What the player's game has to know.
     *
     * @param slot of the inventory the pack is in, or {@link #WORN}
     * @param rows that are shown
     * @param open how many slots take something. More are shown if the pack once was larger
     * @param unread slots with an item of a missing mod
     */
    public record Opened(PackKind kind, int slot, int rows, int open, List<Integer> unread) {
        static final StreamCodec<RegistryFriendlyByteBuf, Opened> STREAM_CODEC =
                StreamCodec.composite(
                        PackKind.STREAM_CODEC,
                        Opened::kind,
                        ByteBufCodecs.VAR_INT,
                        Opened::slot,
                        ByteBufCodecs.VAR_INT,
                        Opened::rows,
                        ByteBufCodecs.VAR_INT,
                        Opened::open,
                        ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()),
                        Opened::unread,
                        Opened::new);

        public boolean worn() {
            return slot == WORN;
        }
    }

    private final Container pack;
    private final Opened opened;

    /** For the player's game. */
    PackMenu(int id, Inventory inventory, Opened opened) {
        this(id, inventory, opened, new SimpleContainer(opened.rows * COLUMNS));
    }

    private PackMenu(int id, Inventory inventory, Opened opened, Container pack) {
        super(PackItems.MENU, id);
        this.pack = pack;
        this.opened = opened;
        for (int i = 0; i < pack.getContainerSize(); i++) {
            addSlot(new InPack(pack, i, LEFT + i % COLUMNS * SLOT, TOP + i / COLUMNS * SLOT));
        }
        int down = TOP + opened.rows * SLOT + 13;
        for (int i = COLUMNS; i < COLUMNS * 4; i++) {
            addSlot(own(inventory, i, down + (i / COLUMNS - 1) * SLOT));
        }
        for (int i = 0; i < COLUMNS; i++) {
            addSlot(own(inventory, i, down + 58));
        }
    }

    private Slot own(Inventory inventory, int i, int y) {
        int x = LEFT + i % COLUMNS * SLOT;
        return i == opened.slot ? new Locked(inventory, i, x, y) : new Slot(inventory, i, x, y);
    }

    /** Takes what a pack may hold. */
    private final class InPack extends Slot {
        private InPack(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            int slot = getContainerSlot();
            return slot < opened.open && !opened.unread.contains(slot) && PackItems.fits(stack);
        }
    }

    /** The open pack itself, which stays where it is. */
    private static final class Locked extends Slot {
        private Locked(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    public Opened opened() {
        return opened;
    }

    /** Whether this is the slot of the open pack. */
    public static boolean locked(Slot slot) {
        return slot instanceof Locked;
    }

    /** Opens the pack a player wears. */
    public static void openWorn(ServerPlayer player) {
        ItemStack stack = WornPacks.worn(player);
        if (stack.isEmpty()) {
            say(player, "message.slop_packs.none");
            return;
        }
        open(player, stack, WORN, () -> WornPacks.worn(player) == stack);
    }

    /** Opens the pack in a slot of the inventory. */
    static void openHeld(ServerPlayer player, int slot) {
        Inventory inventory = player.getInventory();
        ItemStack stack = inventory.getItem(slot);
        open(player, stack, slot, () -> inventory.getItem(slot) == stack);
    }

    private static void open(
            ServerPlayer player, ItemStack stack, int slot, BooleanSupplier there) {
        if (!mayUse(player)
                || !(stack.getItem() instanceof PackItem item)
                || stack.getCount() != 1) {
            return;
        }
        // Closes the last window first, which may be one of the same pack.
        if (player.containerMenu != player.inventoryMenu) {
            player.closeContainer();
        }
        PackContents contents = PackContents.of(stack);
        int open = SlopPacks.CONFIG.get().rows().of(item.kind()) * COLUMNS;
        int rows =
                Math.min(
                        PacksConfig.MOST_ROWS,
                        Math.ceilDiv(Math.max(open, contents.slots()), COLUMNS));
        Opened opened =
                new Opened(
                        item.kind(),
                        slot,
                        rows,
                        open,
                        contents.unread().keySet().stream().sorted().toList());
        PackContainer container = new PackContainer(stack, rows * COLUMNS, there);
        player.openMenu(
                new ExtendedScreenHandlerFactory<Opened>() {
                    @Override
                    public Opened getScreenOpeningData(ServerPlayer to) {
                        return opened;
                    }

                    @Override
                    public Component getDisplayName() {
                        return stack.getHoverName();
                    }

                    @Override
                    public AbstractContainerMenu createMenu(
                            int id, Inventory inventory, Player opener) {
                        return new PackMenu(id, inventory, opened, container);
                    }
                });
        player.playNotifySound(
                SoundEvents.ARMOR_EQUIP_LEATHER.value(), player.getSoundSource(), 0.6F, 0.8F);
    }

    /** Neither the dead nor those who lie on the ground use packs. */
    static boolean mayUse(Player player) {
        return player.isAlive() && !player.isSpectator() && !Downed.is(player);
    }

    static void say(ServerPlayer player, String line) {
        player.displayClientMessage(Component.translatable(line), true);
    }

    @Override
    public boolean stillValid(Player player) {
        return mayUse(player) && pack.stillValid(player);
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        // A number key would take the pack out of its slot without asking it.
        if (type == ClickType.SWAP && button == opened.slot) {
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public boolean clickMenuButton(Player player, int button) {
        if (button != WEAR || !(player instanceof ServerPlayer server) || !stillValid(player)) {
            return false;
        }
        // First, so that what hangs on the cursor is back in the inventory.
        server.closeContainer();
        if (opened.worn()) {
            WornPacks.takeOff(server);
        } else {
            WornPacks.putOn(server, opened.slot);
        }
        return true;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        int inPack = pack.getContainerSize();
        boolean moved =
                index < inPack
                        ? moveItemStackTo(stack, inPack, slots.size(), true)
                        : PackItems.fits(stack) && moveItemStackTo(stack, 0, opened.open, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }
}
