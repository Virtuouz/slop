package io.github.virtuouz.slop.combat.impl.weapon;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import java.io.IOException;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;

/** One typed, reloadable file per rule. Codecs belong to the weapon. */
public final class WeaponSettings<T> {
    private final ResourceLocation file;
    private final Codec<T> codec;
    private final Map<ResourceManager, T> cache = new WeakHashMap<>();

    public WeaponSettings(String kind, Codec<T> codec) {
        file =
                ResourceLocation.parse(kind)
                        .withPath(name -> "slop_combat/settings/" + name + ".json");
        this.codec = codec;
    }

    public T get(ServerPlayer owner) {
        return cache.computeIfAbsent(
                owner.server.getResourceManager(),
                manager -> {
                    try (var reader = manager.openAsReader(file)) {
                        return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader))
                                .getOrThrow(message ->
                                        new IllegalArgumentException(file + " " + message));
                    } catch (IOException ex) {
                        throw new IllegalStateException("Cannot read " + file, ex);
                    }
                });
    }
}
