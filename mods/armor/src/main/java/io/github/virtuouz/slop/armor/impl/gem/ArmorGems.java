package io.github.virtuouz.slop.armor.impl.gem;

import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

/** The gems for armor: what they are, and what each of them does every tick. */
public final class ArmorGems {
    private static final Perf.Part TICK = Perf.part(SlopArmor.MOD_ID, "gems");

    private ArmorGems() {}

    /** Before any data is read. */
    public static void register() {
        GemBehaviors.register(Leap.ID, Leap.CODEC);
        GemBehaviors.register(PatientShell.ID, PatientShell.CODEC);
        GemBehaviors.register(OldGrudge.ID, OldGrudge.CODEC);
        GemBehaviors.register(Coffin.ID, Coffin.CODEC);
        GemBehaviors.register(Patience.ID, Patience.CODEC);
        GemBehaviors.register(SwallowedArrow.ID, SwallowedArrow.CODEC);
        GemBehaviors.register(GallowsThread.ID, GallowsThread.CODEC);
        GemBehaviors.register(SharedVein.ID, SharedVein.CODEC);
        Coffin.register();
        Asleep.register();
        GemMove.register();
        GemItem.register();
        GemLoot.register();
        ServerTickEvents.END_SERVER_TICK.register(
                TICK.server(server -> {
                    for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
                        tick(player);
                    }
                }));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> GemState.clear());
    }

    private static void tick(ServerPlayer player) {
        List<GemBehavior> gems = atWork(player);
        Optional<PatientShell> shell = find(gems, PatientShell.class);
        if (shell.isEmpty() && !GemState.known(player)) {
            return;
        }
        GemState state = GemState.of(player);
        if (shell.isPresent() && player.isAlive() && !player.isSpectator()) {
            shell.get().tick(player, state);
        } else {
            state.plates = 0;
            state.worn = 0;
            state.calm = 0;
        }
        Patience.tick(player, state, find(gems, Patience.class).orElse(null));
        Leap.tick(player, state);
        Coffin.tick(player, state);
        SwallowedArrow.tick(player, state);
        GallowsThread.tick(player, state);
    }

    /** The gem of this kind that is at work for a player. Also right in the player's own game. */
    public static <T extends GemBehavior> Optional<T> active(Player player, Class<T> kind) {
        return find(atWork(player), kind);
    }

    private static List<GemBehavior> atWork(Player player) {
        List<GearPiece> pieces = Gear.worn(player);
        // Asked every tick, and almost no gear has a gem.
        if (pieces.stream().allMatch(piece -> piece.gems().isEmpty())) {
            return List.of();
        }
        return Gear.sockets(player.registryAccess(), pieces).stream()
                .flatMap(List::stream)
                .filter(socket -> socket.asleep().isEmpty())
                .flatMap(socket -> socket.data().stream())
                .map(GemData::behavior)
                .toList();
    }

    private static <T extends GemBehavior> Optional<T> find(List<GemBehavior> gems, Class<T> kind) {
        return gems.stream().filter(kind::isInstance).map(kind::cast).findFirst();
    }

    /** Whether Slop Weapons brings the skill key. */
    public static boolean hasSkillKey() {
        return FabricLoader.getInstance().isModLoaded("slop_weapons");
    }

    /** The key's name, as each player has set it. */
    static Component skillKey() {
        return Component.keybind(hasSkillKey() ? "key.slop_weapons.skill" : "key.slop_armor.skill");
    }
}
