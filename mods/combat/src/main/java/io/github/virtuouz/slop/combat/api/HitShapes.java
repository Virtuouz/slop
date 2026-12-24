package io.github.virtuouz.slop.combat.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.data.DataCodecs;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The known shapes. In data, {@code "type": "arc"} without a namespace means a shape of this mod.
 */
public final class HitShapes {
    private static final Map<ResourceLocation, MapCodec<? extends HitShape>> TYPES =
            new ConcurrentHashMap<>();

    private static final Codec<ResourceLocation> TYPE =
            Codec.STRING.comapFlatMap(HitShapes::type, HitShapes::name);

    /** Reads and writes any registered shape. */
    public static final Codec<HitShape> CODEC =
            TYPE.dispatch("type", HitShape::type, id -> TYPES.get(id));

    static {
        register(Arc.TYPE, Arc.CODEC);
        register(Circle.TYPE, Circle.CODEC);
        register(Line.TYPE, Line.CODEC);
    }

    private HitShapes() {}

    /**
     * Adds a shape, during mod initialization. A field that the codec doesn't name is refused in
     * data, so that a typo doesn't pass as a default.
     */
    public static <S extends HitShape> void register(ResourceLocation id, MapCodec<S> codec) {
        if (TYPES.putIfAbsent(id, DataCodecs.strict(codec, "type")) != null) {
            throw new IllegalStateException("Hit shape registered twice: " + id);
        }
    }

    private static DataResult<ResourceLocation> type(String name) {
        ResourceLocation id =
                ResourceLocation.tryParse(
                        name.indexOf(':') < 0 ? SlopCombat.MOD_ID + ":" + name : name);
        if (id == null || !TYPES.containsKey(id)) {
            return DataResult.error(() ->
                    "type: unknown shape \""
                            + name
                            + "\", known: "
                            + new TreeMap<>(TYPES).keySet().stream().map(HitShapes::name).toList());
        }
        return DataResult.success(id);
    }

    private static String name(ResourceLocation id) {
        return id.getNamespace().equals(SlopCombat.MOD_ID) ? id.getPath() : id.toString();
    }
}
