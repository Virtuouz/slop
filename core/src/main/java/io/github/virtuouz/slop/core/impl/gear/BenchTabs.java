package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.api.gear.bench.BenchMenu;
import io.github.virtuouz.slop.core.api.gear.bench.BenchTab;
import io.github.virtuouz.slop.core.api.gear.bench.Benches;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;

/** The registered tabs, and what every bench needs of the server. */
public final class BenchTabs {
    /** By their own order, then by ID, so that it never follows the order in which mods start. */
    public static final Comparator<Map.Entry<ResourceLocation, BenchTab>> ORDER =
            Comparator.<Map.Entry<ResourceLocation, BenchTab>>comparingInt(
                            entry -> entry.getValue().order())
                    .thenComparing(Map.Entry::getKey);

    private static final Map<ResourceLocation, BenchTab> TABS = new TreeMap<>();

    private BenchTabs() {}

    /** Vanilla doesn't tell a menu which type it is made for. */
    public static final class Factory implements MenuType.MenuSupplier<BenchMenu> {
        private MenuType<BenchMenu> type;

        public void type(MenuType<BenchMenu> made) {
            type = made;
        }

        @Override
        public BenchMenu create(int id, Inventory inventory) {
            return new BenchMenu(type, id, inventory, ContainerLevelAccess.NULL);
        }
    }

    public static void register(ResourceLocation id, BenchTab tab) {
        if (!Collections.disjoint(tab.changes().components(), Benches.KEPT)) {
            throw new IllegalArgumentException("Bench tab " + id + " wants to change what is kept");
        }
        if (TABS.putIfAbsent(id, new CheckedTab(id, tab)) != null) {
            throw new IllegalStateException("There is already a bench tab " + id);
        }
    }

    /** Each of them checked, so that a mistake of its mod does no harm. */
    public static Map<ResourceLocation, BenchTab> all() {
        return Collections.unmodifiableMap(TABS);
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(ReworkPayload.TYPE, ReworkPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                ReworkPayload.TYPE, (payload, context) -> receive(context.player(), payload));
        // Vanilla saves players before it closes their screens when the server stops.
        ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> server.getPlayerList().getPlayers().forEach(BenchTabs::close));
    }

    /** Gives everything back while it can still be saved with the player. */
    public static void close(ServerPlayer player) {
        if (player.containerMenu instanceof BenchMenu) {
            player.doCloseContainer();
        }
    }

    /** With the checks vanilla makes for its own menus' buttons. */
    public static void receive(ServerPlayer player, ReworkPayload payload) {
        player.resetLastActionTime();
        if (player.isSpectator()
                || !(player.containerMenu instanceof BenchMenu menu)
                || menu.containerId != payload.containerId()
                || !menu.stillValid(player)) {
            return;
        }
        if (menu.rework(payload.tab(), payload.row(), payload.breaks())) {
            menu.broadcastChanges();
        } else {
            // The player saw something else than there is.
            menu.sendAllDataToRemote();
        }
    }
}
