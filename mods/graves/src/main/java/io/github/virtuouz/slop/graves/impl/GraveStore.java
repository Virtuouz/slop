package io.github.virtuouz.slop.graves.impl;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.graves.SlopGraves;
import io.github.virtuouz.slop.graves.api.Grave;
import io.github.virtuouz.slop.graves.impl.GraveRecord.Handover;
import io.github.virtuouz.slop.graves.impl.GraveRecord.State;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/** All graves of a world. What is on disk is the truth, and this is the same in memory. */
public final class GraveStore {
    @Nullable private static GraveStore current;

    private final MinecraftServer server;
    private final GraveFiles files;
    private final Map<UUID, GraveRecord> all = new LinkedHashMap<>();
    // Their owners' files are known to know of these deaths.
    private final Set<UUID> confirmed = new HashSet<>();
    // A crash came while these popped. Whether their items reached the world shows once it loads.
    private final Set<UUID> doubtful = new HashSet<>();
    // Their flames fall already, and at this tick their items do. A crash before it changes
    // nothing.
    private final Map<UUID, Integer> falling = new HashMap<>();
    private final Bodies bodies = new Bodies();

    private GraveStore(MinecraftServer server) {
        this.server = server;
        files = new GraveFiles(server);
        for (GraveRecord grave : files.load()) {
            all.put(grave.id(), grave);
            if (grave.state() == State.POPPING) {
                doubtful.add(grave.id());
            }
        }
        clocks().keep(all.keySet());
    }

    public static GraveStore of(MinecraftServer server) {
        if (current == null || current.server != server) {
            current = new GraveStore(server);
        }
        return current;
    }

    /** The next look reads everything from disk again. */
    static void forget() {
        if (current != null) {
            current.bodies.clear();
            current = null;
        }
    }

    MinecraftServer server() {
        return server;
    }

    Map<UUID, Integer> falling() {
        return falling;
    }

    Bodies bodies() {
        return bodies;
    }

    public Clocks clocks() {
        return Clocks.of(server);
    }

    DynamicOps<Tag> ops() {
        return files.ops();
    }

    List<GraveRecord> all() {
        return List.copyOf(all.values());
    }

    @Nullable
    GraveRecord find(UUID id) {
        return all.get(id);
    }

    public Optional<Grave> view(UUID id) {
        return Optional.ofNullable(all.get(id)).filter(GraveRecord::holds).map(this::view);
    }

    Grave view(GraveRecord grave) {
        return grave.view(clocks().left(grave));
    }

    public List<Grave> views(UUID owner) {
        // Of two deaths in one millisecond the higher number is the later.
        return all.values().stream()
                .filter(grave -> grave.owner().equals(owner) && grave.holds())
                .sorted(
                        Comparator.comparingLong(GraveRecord::diedAt)
                                .thenComparingLong(GraveRecord::born)
                                .reversed())
                .map(this::view)
                .toList();
    }

    /** Saves a grave, new or changed. If it can't be saved, everything stays as it was. */
    boolean put(GraveRecord grave) {
        if (!files.write(grave)) {
            return false;
        }
        if (grave.isBlank()) {
            drop(grave.id());
        } else {
            all.put(grave.id(), grave);
        }
        return true;
    }

    private void drop(UUID id) {
        all.remove(id);
        confirmed.remove(id);
        doubtful.remove(id);
        clocks().forget(id);
        bodies.remove(id);
    }

    boolean isConfirmed(GraveRecord grave) {
        return confirmed.contains(grave.id());
    }

    boolean isDoubtful(GraveRecord grave) {
        return doubtful.contains(grave.id());
    }

    void cleared(GraveRecord grave) {
        doubtful.remove(grave.id());
    }

    /** What is saved of this player knows all of their moves up to this one. */
    void confirm(UUID player, long done) {
        for (GraveRecord grave : all()) {
            if (grave.owner().equals(player) && grave.born() <= done) {
                confirmed.add(grave.id());
            }
            List<Handover> open = new ArrayList<>(grave.handovers());
            if (open.removeIf(one -> one.to().equals(player) && one.move() <= done)) {
                put(grave.with(grave.state(), grave.kept(), grave.xp(), open));
            }
        }
    }

    /** Before a player who joins can do anything. */
    void joined(ServerPlayer player) {
        Long known = Moves.done(player);
        long highest = highestMove(player.getUUID());
        long done;
        if (known != null) {
            done = known;
        } else {
            // Saved while this mod wasn't there, or not at all.
            done = Moves.ownFileCounts(player) ? knownDeaths(player) : highest;
            Moves.set(player, done);
        }
        if (highest > done) {
            takeBack(player, done);
        }
        confirm(player.getUUID(), done);
    }

    /** The last death that is older than the player's file. */
    private long knownDeaths(ServerPlayer player) {
        long saved = Moves.savedAt(player);
        return all.values().stream()
                .filter(grave -> grave.owner().equals(player.getUUID()) && grave.diedAt() <= saved)
                .mapToLong(GraveRecord::born)
                .max()
                .orElse(0);
    }

    private long highestMove(UUID player) {
        long highest = 0;
        for (GraveRecord grave : all.values()) {
            if (grave.owner().equals(player)) {
                highest = Math.max(highest, grave.born());
            }
            for (Handover one : grave.handovers()) {
                if (one.to().equals(player)) {
                    highest = Math.max(highest, one.move());
                }
            }
        }
        return highest;
    }

    private void takeBack(ServerPlayer player, long done) {
        UUID id = player.getUUID();
        for (GraveRecord grave : all()) {
            if (grave.owner().equals(id) && grave.born() > done) {
                SlopGraves.LOGGER.warn(
                        "{} was last saved before the death that left the grave {}, and still has"
                                + " what is in it. The grave is put aside.",
                        player.getScoreboardName(),
                        grave.id());
                if (files.putAside(grave.id())) {
                    drop(grave.id());
                }
                continue;
            }
            List<Handover> open = new ArrayList<>();
            List<Kept> kept = new ArrayList<>(grave.kept());
            int xp = grave.xp();
            boolean paid = grave.paid();
            for (Handover one : grave.handovers()) {
                if (one.to().equals(id) && one.move() > done) {
                    kept.addAll(one.kept());
                    xp += one.xp();
                    // What they paid with is back in their inventory too.
                    paid &= !one.payment();
                } else {
                    open.add(one);
                }
            }
            if (open.size() < grave.handovers().size()) {
                SlopGraves.LOGGER.warn(
                        "{} was last saved before taking something out of the grave {}. It is back"
                                + " in there.",
                        player.getScoreboardName(),
                        grave.id());
                put(grave.with(grave.state(), kept, xp, open).paid(paid));
            }
        }
    }
}
