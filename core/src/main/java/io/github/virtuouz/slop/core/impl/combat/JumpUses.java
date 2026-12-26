package io.github.virtuouz.slop.core.impl.combat;

import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Jumps;
import io.github.virtuouz.slop.core.impl.Guard;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/** Asks who wants a jump, and lets them act once the game is done with the player's movement. */
public final class JumpUses {
    private record Entry(ResourceLocation id, int order, Jumps.Use use) {}

    private record Taken(ServerPlayer player, Jumps.Use use, Runnable then) {}

    private static final List<Entry> USES = new ArrayList<>();
    private static List<Taken> taken = new ArrayList<>();

    private JumpUses() {}

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(server -> act());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> taken.clear());
    }

    public static void add(ResourceLocation id, int order, Jumps.Use use) {
        if (USES.stream().anyMatch(entry -> entry.id.equals(id))) {
            throw new IllegalStateException("Something already uses jumps as " + id);
        }
        USES.add(new Entry(id, order, use));
        USES.sort(Comparator.comparingInt(Entry::order).thenComparing(Entry::id));
    }

    /** The player leaves the ground by their own jump. */
    public static void jumped(ServerPlayer player) {
        if (Downed.is(player)) {
            return;
        }
        // With several messages in one tick a player may jump twice; the first one counts.
        if (taken.stream().anyMatch(each -> each.player == player)) {
            return;
        }
        for (Entry entry : USES) {
            Optional<Runnable> then =
                    Guard.get(
                            entry.use,
                            () -> Optional.ofNullable(entry.use.take(player)),
                            Optional.empty());
            if (then.isPresent()) {
                taken.add(new Taken(player, entry.use, then.get()));
                return;
            }
        }
    }

    private static void act() {
        if (taken.isEmpty()) {
            return;
        }
        List<Taken> now = taken;
        taken = new ArrayList<>();
        for (Taken each : now) {
            if (each.player.isAlive() && !each.player.hasDisconnected()) {
                Guard.run(each.use, each.then);
            }
        }
    }
}
