package io.github.virtuouz.slop.vigils.obol;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Who has pressed coins with whom. Each pair is one entry of the world and nothing of the players,
 * so it never holds for only one of them, and either can end it while the other is away.
 */
public final class Companions extends SavedData {
    private static final String NAME = "slop_vigils_companions";
    private static final SavedData.Factory<Companions> FACTORY =
            new SavedData.Factory<>(Companions::new, Companions::load, null);

    /** A player and what they were last called. */
    public record Mate(UUID id, String name) {
        static final Codec<Mate> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        UUIDUtil.CODEC.fieldOf("id").forGetter(Mate::id),
                                        Codec.STRING.fieldOf("name").forGetter(Mate::name))
                                .apply(i, Mate::new));

        static Mate of(ServerPlayer player) {
            return new Mate(player.getUUID(), player.getGameProfile().getName());
        }
    }

    private record Bond(Mate one, Mate other) {
        static final Codec<Bond> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Mate.CODEC.fieldOf("one").forGetter(Bond::one),
                                        Mate.CODEC.fieldOf("other").forGetter(Bond::other))
                                .apply(i, Bond::new));

        Pair pair() {
            return Pair.of(one.id, other.id);
        }
    }

    /** The same whichever comes first. */
    record Pair(UUID less, UUID more) {
        static Pair of(UUID a, UUID b) {
            return a.compareTo(b) < 0 ? new Pair(a, b) : new Pair(b, a);
        }
    }

    private final Map<Pair, Bond> bonds = new LinkedHashMap<>();

    public static Companions of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public boolean are(UUID one, UUID other) {
        return bonds.containsKey(Pair.of(one, other));
    }

    void join(ServerPlayer one, ServerPlayer other) {
        Bond bond = new Bond(Mate.of(one), Mate.of(other));
        bonds.put(bond.pair(), bond);
        setDirty();
    }

    /** Returns whether they were. */
    boolean part(UUID one, UUID other) {
        boolean were = bonds.remove(Pair.of(one, other)) != null;
        if (were) {
            setDirty();
        }
        return were;
    }

    public List<Mate> of(UUID player) {
        List<Mate> all = new ArrayList<>();
        for (Bond bond : bonds.values()) {
            if (bond.one.id.equals(player)) {
                all.add(bond.other);
            } else if (bond.other.id.equals(player)) {
                all.add(bond.one);
            }
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(
                "companions",
                Bond.CODEC
                        .listOf()
                        .encodeStart(NbtOps.INSTANCE, List.copyOf(bonds.values()))
                        .getOrThrow());
        return tag;
    }

    public static Companions load(CompoundTag tag, HolderLookup.Provider registries) {
        Companions all = new Companions();
        for (var entry : tag.getList("companions", CompoundTag.TAG_COMPOUND)) {
            Bond.CODEC
                    .parse(NbtOps.INSTANCE, entry)
                    .resultOrPartial(
                            why -> SlopVigils.LOGGER.warn("Two companions are left out: {}", why))
                    .ifPresent(bond -> all.bonds.put(bond.pair(), bond));
        }
        return all;
    }
}
