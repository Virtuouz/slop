package io.github.virtuouz.slop.vigils.fire;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.vigils.SlopVigils;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerBlockEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.LevelResource;
import org.jetbrains.annotations.Nullable;

/**
 * Every fire of the world, also where nobody is. Each block keeps the same about itself: if a
 * server is killed and the two disagree, the block wins as soon as it is loaded.
 */
public final class Fires extends SavedData {
    private static final String NAME = "slop_vigils_fires";
    // A change is written soon and not only when the world is: a killed server loses little.
    private static final int WRITE_EVERY = 100;
    private static final Codec<List<Fire>> CODEC = Fire.CODEC.listOf();
    private static final SavedData.Factory<Fires> FACTORY =
            new SavedData.Factory<>(Fires::new, Fires::load, null);

    private final Map<UUID, Fire> fires = new LinkedHashMap<>();
    private final Map<GlobalPos, UUID> places = new LinkedHashMap<>();

    public static Fires of(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, NAME);
    }

    public static void register() {
        ServerBlockEntityEvents.BLOCK_ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof VigilEntity vigil) {
                vigil.loaded(level);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (server.getTickCount() % WRITE_EVERY == 0) {
                Fires all = of(server);
                if (all.isDirty()) {
                    Path data = server.getWorldPath(LevelResource.ROOT).resolve("data");
                    all.save(data.resolve(NAME + ".dat").toFile(), server.registryAccess());
                }
            }
        });
    }

    public @Nullable Fire get(UUID id) {
        return fires.get(id);
    }

    public Collection<Fire> all() {
        return List.copyOf(fires.values());
    }

    /** Adds a fire, or changes the one with its ID. */
    void put(Fire fire) {
        Fire old = fires.get(fire.id());
        if (fire.equals(old)) {
            return;
        }
        if (old != null) {
            places.remove(old.at(), old.id());
        }
        UUID before = places.put(fire.at(), fire.id());
        if (before != null && !before.equals(fire.id())) {
            fires.remove(before);
        }
        fires.put(fire.id(), fire);
        setDirty();
    }

    /** Lets a player use a fire also while it is private. */
    void invite(UUID id, UUID player) {
        Fire fire = fires.get(id);
        if (fire != null) {
            put(fire.with(fire.guests().with(player)));
        }
    }

    /** Takes that back for everybody, and for embers that nobody has used yet. */
    void sendGuestsAway(UUID id) {
        Fire fire = fires.get(id);
        if (fire != null) {
            put(fire.with(fire.guests().sentAway()));
        }
    }

    /** It is gone from the world. Whoever knows it hears so, now or when they are back. */
    void remove(MinecraftServer server, UUID id) {
        Fire fire = fires.remove(id);
        if (fire == null) {
            return;
        }
        places.remove(fire.at(), id);
        setDirty();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            Known.tellOfLost(player);
        }
    }

    /** The level it stands in, or null if there is no such dimension any more. */
    public static @Nullable ServerLevel level(MinecraftServer server, Fire fire) {
        return server.getLevel(fire.at().dimension());
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put(
                "fires",
                CODEC.encodeStart(NbtOps.INSTANCE, List.copyOf(fires.values())).getOrThrow());
        return tag;
    }

    /** As the game does, but a server killed meanwhile leaves the old file and no half one. */
    @Override
    public void save(File file, HolderLookup.Provider registries) {
        if (!isDirty()) {
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.put("data", save(new CompoundTag(), registries));
        NbtUtils.addCurrentDataVersion(tag);
        Path to = file.toPath();
        Path fresh = to.resolveSibling(to.getFileName() + ".new");
        try {
            Files.createDirectories(to.getParent());
            NbtIo.writeCompressed(tag, fresh);
            Files.move(fresh, to, StandardCopyOption.REPLACE_EXISTING);
            setDirty(false);
        } catch (IOException e) {
            SlopVigils.LOGGER.error("Could not save the fires", e);
        }
    }

    private static Fires load(CompoundTag tag, HolderLookup.Provider registries) {
        Fires all = new Fires();
        for (var entry : tag.getList("fires", CompoundTag.TAG_COMPOUND)) {
            // One that can't be read doesn't take the others with it.
            Fire.CODEC
                    .parse(NbtOps.INSTANCE, entry)
                    .resultOrPartial(why -> SlopVigils.LOGGER.warn("A fire is left out: {}", why))
                    .ifPresent(all::put);
        }
        all.setDirty(false);
        return all;
    }
}
