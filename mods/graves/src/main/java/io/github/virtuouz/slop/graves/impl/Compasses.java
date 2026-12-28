package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.perf.Perf;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.GraveEvents;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

/**
 * Who has which compass. A grave has one compass at a time: the owner's own file counts which, so
 * that it is saved together with their inventory, and any other one vanishes wherever somebody sees
 * it. So does every compass of a grave that was emptied, has popped or is saved.
 *
 * <p>A compass never lies on the ground and never goes into a grave. Where it would, it goes away
 * and its owner gets a new one.
 */
public final class Compasses {
    private static final Perf.Part PERF = Perf.part(SlopGraves.MOD_ID, "compasses");

    /** How often inventories and open containers are looked through, in ticks. */
    private static final int LOOK_EVERY = 10;

    /**
     * @param serial of the newest compass of a grave
     * @param has whether the owner was handed it and nothing took it from them
     */
    record Own(int serial, boolean has) {
        static final Codec<Own> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.INT.fieldOf("serial").forGetter(Own::serial),
                                        Codec.BOOL.fieldOf("has").forGetter(Own::has))
                                .apply(i, Own::new));
    }

    private static final AttachmentType<Map<UUID, Own>> OWN =
            AttachmentRegistry.create(
                    SlopGraves.id("compasses"),
                    builder ->
                            builder.persistent(Codec.unboundedMap(UUIDUtil.STRING_CODEC, Own.CODEC))
                                    .copyOnDeath());

    // A grave ended. The world is looked through once the server is done with what it was doing,
    // as a grave can end while an area loads.
    private static boolean ended;

    // Who was told that theirs waits for room.
    private static final Set<UUID> waiting = new HashSet<>();

    private Compasses() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(PERF.server(Compasses::tick));
        // Fabric copies a player's data to the new one in this same event: hand them out after
        // that, or the copy undoes which compass counts.
        ResourceLocation late = SlopGraves.id("after_copies");
        ServerPlayerEvents.AFTER_RESPAWN.addPhaseOrdering(Event.DEFAULT_PHASE, late);
        ServerPlayerEvents.AFTER_RESPAWN.register(late, (old, player, alive) -> hand(player));
        GraveEvents.ENDED.register((server, grave, how) -> ended = true);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> look(entity));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            // One that was saved lying there, perhaps while the mod was missing.
            if (entity instanceof ItemEntity item && CompassItem.is(item.getItem())) {
                level.getServer().execute(() -> takeFromGround(level, item));
            }
        });
        // A lodestone would point it somewhere else, or in creative mode copy it.
        UseBlockCallback.EVENT.register((player, level, hand, hit) ->
                CompassItem.is(player.getItemInHand(hand))
                                && level.getBlockState(hit.getBlockPos()).is(Blocks.LODESTONE)
                        ? InteractionResult.FAIL
                        : InteractionResult.PASS);
    }

    static void tick(MinecraftServer server) {
        boolean look = server.getTickCount() % LOOK_EVERY == 0;
        if (ended) {
            ended = false;
            sweep(server);
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (look) {
                clean(player);
                hand(player);
            }
            if (server.getTickCount() % 20 == 0) {
                Component where = elsewhere(player);
                if (where != null) {
                    Words.bar(player, where);
                }
            }
        }
    }

    private static Map<UUID, Own> own(ServerPlayer player) {
        return player.getAttachedOrElse(OWN, Map.of());
    }

    private static void set(ServerPlayer player, UUID grave, Own own) {
        Map<UUID, Own> all = new HashMap<>(own(player));
        if (own == null) {
            all.remove(grave);
        } else {
            all.put(grave, own);
        }
        player.setAttached(OWN, Map.copyOf(all));
    }

    /** Gives a player the compasses they are missing, as far as there is room. */
    static void hand(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player instanceof FakePlayer) {
            return;
        }
        GraveStore store = GraveStore.of(player.server);
        taken(store);
        List<GraveRecord> missing =
                store.all().stream()
                        .filter(grave -> grave.inWorld() && grave.owner().equals(player.getUUID()))
                        .filter(grave -> {
                            Own own = own(player).get(grave.id());
                            return own == null || !own.has;
                        })
                        .sorted(Comparator.comparingLong(GraveRecord::diedAt).reversed())
                        .toList();
        boolean full = false;
        for (GraveRecord grave : missing) {
            Own own = own(player).get(grave.id());
            if (own != null && holds(player, grave.id(), own.serial, true)) {
                set(player, grave.id(), new Own(own.serial, true));
                continue;
            }
            int slot = player.getInventory().getFreeSlot();
            if (slot < 0) {
                full = true;
                continue;
            }
            int serial = own == null ? 1 : own.serial + 1;
            set(player, grave.id(), new Own(serial, true));
            player.getInventory().setItem(slot, CompassItem.create(grave, serial));
        }
        if (!full) {
            waiting.remove(player.getUUID());
        } else if (waiting.add(player.getUUID())) {
            player.sendSystemMessage(
                    Words.text(
                                    "message.slop_graves.compass_waits",
                                    "Your inventory is full. The compass to your grave waits until"
                                            + " there is room.")
                            .withStyle(ChatFormatting.GRAY));
        }
    }

    /**
     * The compasses in slots that are about to be filled from a grave: each is missing from then
     * on, and its owner gets another, if its grave still stands.
     *
     * @param slots the inventory as it will be, null where nothing changes
     */
    static void makeWay(ServerPlayer player, ItemStack[] slots) {
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] != null) {
                CompassItem.clean(
                        player.getInventory().getItem(i),
                        tagged -> takeAway(player.server, tagged));
            }
        }
        taken(GraveStore.of(player.server));
    }

    /**
     * Gives the owner of a grave a new compass for it, and the one before no longer works. For the
     * deaths menu.
     *
     * @return whether they have it or get it once there is room
     */
    public static boolean again(ServerPlayer player, UUID id) {
        GraveRecord grave = GraveStore.of(player.server).find(id);
        if (grave == null || !grave.inWorld() || !grave.owner().equals(player.getUUID())) {
            return false;
        }
        Own own = own(player).get(id);
        set(player, id, new Own(own == null ? 1 : own.serial + 1, false));
        clean(player);
        hand(player);
        return true;
    }

    /** Whether the owner holds the newest compass of this grave, as far as anybody saw. */
    static boolean has(ServerPlayer player, UUID grave) {
        Own own = own(player).get(grave);
        return own != null && own.has;
    }

    /** Marks as missing those that were kept from the ground or a grave. */
    private static void taken(GraveStore store) {
        for (UUID id : store.clocks().takenCompasses()) {
            GraveRecord grave = store.find(id);
            ServerPlayer owner =
                    grave == null ? null : store.server().getPlayerList().getPlayer(grave.owner());
            if (grave != null && owner == null) {
                continue;
            }
            if (owner != null) {
                Own own = own(owner).get(id);
                if (own != null) {
                    set(owner, id, new Own(own.serial, false));
                }
            }
            store.clocks().compassReturned(id);
        }
    }

    /** Whether this compass is one that may stay. */
    private static boolean valid(MinecraftServer server, CompassItem.Tagged tagged) {
        GraveRecord grave = GraveStore.of(server).find(tagged.grave());
        if (grave == null || !grave.inWorld()) {
            return false;
        }
        ServerPlayer owner = server.getPlayerList().getPlayer(tagged.owner());
        if (owner == null) {
            // Which is the newest is in their file. It is looked at once they are here.
            return true;
        }
        Own own = own(owner).get(tagged.grave());
        return own != null && own.serial == tagged.serial();
    }

    /** What a player has in slots and in the places of other mods, such as on their back. */
    private static List<ItemStack> carried(ServerPlayer player) {
        List<ItemStack> stacks = new ArrayList<>();
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            stacks.add(inventory.getItem(i));
        }
        WornPlaces.of(player).forEach(worn -> stacks.add(worn.stack()));
        return stacks;
    }

    /**
     * Whether a player has this one on them: in a slot, on the cursor, or inside something.
     *
     * @param modded whether to count what is in the containers of other mods
     */
    private static boolean holds(ServerPlayer player, UUID grave, int serial, boolean modded) {
        boolean[] found = {false};
        List<ItemStack> stacks = carried(player);
        stacks.add(player.containerMenu.getCarried());
        for (ItemStack stack : stacks) {
            CompassItem.clean(
                    stack.copy(),
                    tagged -> {
                        found[0] |= tagged.grave().equals(grave) && tagged.serial() == serial;
                        return false;
                    },
                    modded);
        }
        return found[0];
    }

    /** Looks through what a player has and has open. */
    static void clean(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        // The first of each grave stays, a copy of it goes.
        Set<UUID> seen = new HashSet<>();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (CompassItem.clean(stack, tagged -> !keeps(player, tagged, seen))) {
                inventory.setItem(i, ItemStack.EMPTY);
            } else {
                point(player.server, stack);
            }
        }
        WornPlaces.of(player)
                .forEach(worn ->
                        CompassItem.clean(worn.stack(), tagged -> !keeps(player, tagged, seen)));
        AbstractContainerMenu menu = player.containerMenu;
        ItemStack carried = menu.getCarried();
        if (CompassItem.clean(carried, tagged -> !keeps(player, tagged, seen))) {
            menu.setCarried(ItemStack.EMPTY);
        } else {
            point(player.server, carried);
        }
        clean(player, menu);
    }

    private static boolean keeps(ServerPlayer holder, CompassItem.Tagged tagged, Set<UUID> seen) {
        return valid(holder.server, tagged) && seen.add(tagged.grave());
    }

    /** Looks through the slots of a container somebody sees. Their own inventory is left out. */
    public static void clean(ServerPlayer player, AbstractContainerMenu menu) {
        for (Slot slot : menu.slots) {
            if (slot.container == player.getInventory() || !slot.hasItem()) {
                continue;
            }
            ItemStack stack = slot.getItem();
            int before = ItemStack.hashItemAndComponents(stack);
            // An open backpack shows here what is also on the item in the inventory, so that must
            // not count as a second one.
            if (CompassItem.clean(stack, tagged -> !stays(player.server, tagged, false))) {
                slot.set(ItemStack.EMPTY);
            } else if (before != ItemStack.hashItemAndComponents(stack)) {
                slot.setChanged();
            }
        }
    }

    /** For one that is not on a player: whether it may stay where it is. */
    private static boolean stays(
            MinecraftServer server, CompassItem.Tagged tagged, boolean modded) {
        if (!valid(server, tagged)) {
            return false;
        }
        // A second of the same, as after a crash or from creative mode, goes.
        ServerPlayer owner = server.getPlayerList().getPlayer(tagged.owner());
        return owner == null || !holds(owner, tagged.grave(), tagged.serial(), modded);
    }

    private static void point(MinecraftServer server, ItemStack stack) {
        CompassItem.Tagged tagged = CompassItem.read(stack);
        if (tagged != null) {
            GraveRecord grave = GraveStore.of(server).find(tagged.grave());
            if (grave != null) {
                CompassItem.aim(stack, grave);
            }
        }
    }

    /**
     * In another dimension the needle only spins, so this says where to go to who holds it, or is
     * null.
     */
    @Nullable
    static Component elsewhere(ServerPlayer player) {
        CompassItem.Tagged tagged = CompassItem.read(player.getMainHandItem());
        if (tagged == null) {
            tagged = CompassItem.read(player.getOffhandItem());
        }
        GraveRecord grave =
                tagged == null ? null : GraveStore.of(player.server).find(tagged.grave());
        if (grave == null || grave.level() == player.level().dimension()) {
            return null;
        }
        return Words.text(
                        "message.slop_graves.elsewhere",
                        "The grave is in %s, at %s %s %s.",
                        CompassItem.dimension(grave.level()),
                        (int) Math.floor(grave.pos().x),
                        (int) Math.floor(grave.pos().y),
                        (int) Math.floor(grave.pos().z))
                .withStyle(ChatFormatting.GRAY);
    }

    /** A grave ended: its compass goes at once from everybody who has or sees it. */
    private static void sweep(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(Compasses::clean);
        for (ServerLevel level : server.getAllLevels()) {
            level.getAllEntities().forEach(Compasses::look);
        }
    }

    /** A compass in a frame or in the hands of a mob or armor stand. */
    private static void look(Entity entity) {
        if (!(entity.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (entity instanceof ItemFrame frame) {
            ItemStack stack = frame.getItem().copy();
            int before = ItemStack.hashItemAndComponents(stack);
            if (CompassItem.clean(stack, tagged -> !stays(server, tagged, true))) {
                frame.setItem(ItemStack.EMPTY, false);
            } else if (before != ItemStack.hashItemAndComponents(stack)) {
                frame.setItem(stack, false);
            }
        } else if (entity instanceof LivingEntity living && !(entity instanceof Player)) {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (CompassItem.clean(
                        living.getItemBySlot(slot), tagged -> !stays(server, tagged, true))) {
                    living.setItemSlot(slot, ItemStack.EMPTY);
                }
            }
        }
    }

    /**
     * Whether an item about to appear in the world is a compass, which may not lie there. Ones
     * inside it are taken out.
     */
    public static boolean kept(ServerLevel level, Entity entity) {
        if (!(entity instanceof ItemEntity item) || !level.getServer().isSameThread()) {
            return false;
        }
        if (CompassItem.clean(item.getItem(), tagged -> takeAway(level.getServer(), tagged))) {
            item.setItem(ItemStack.EMPTY);
            return true;
        }
        return false;
    }

    private static void takeFromGround(ServerLevel level, ItemEntity item) {
        if (!item.isRemoved() && kept(level, item)) {
            item.discard();
        }
    }

    /**
     * Before a death: the compasses on a player go back to their owners, so that none drops or goes
     * into the grave.
     */
    static void keepOut(ServerPlayer player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (CompassItem.clean(
                    inventory.getItem(i), tagged -> takeAway(player.server, tagged))) {
                inventory.setItem(i, ItemStack.EMPTY);
            }
        }
        WornPlaces.of(player)
                .forEach(worn ->
                        CompassItem.clean(worn.stack(), tagged -> takeAway(player.server, tagged)));
        // At once, so that the player's file is saved without them and knows it.
        taken(GraveStore.of(player.server));
    }

    /**
     * Always true: the compass goes. If it was the one that counts, its owner is owed a new one.
     */
    private static boolean takeAway(MinecraftServer server, CompassItem.Tagged tagged) {
        if (valid(server, tagged)) {
            GraveStore.of(server).clocks().compassTaken(tagged.grave());
        }
        return true;
    }
}
