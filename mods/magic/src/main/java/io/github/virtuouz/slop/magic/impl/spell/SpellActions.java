package io.github.virtuouz.slop.magic.impl.spell;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.magic.SlopMagic;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;

/** The actions that data can choose from. */
public final class SpellActions {
    private static final Map<ResourceLocation, MapCodec<? extends SpellAction>> TYPES =
            new TreeMap<>(
                    Map.of(
                            Missile.TYPE, Missile.CODEC,
                            Shove.TYPE, Shove.CODEC,
                            Boost.TYPE, Boost.CODEC));

    private static final Codec<ResourceLocation> TYPE =
            Codec.STRING.comapFlatMap(SpellActions::type, SpellActions::name);

    /** Reads and writes any of them. */
    public static final Codec<SpellAction> CODEC =
            TYPE.dispatch("type", SpellAction::type, TYPES::get);

    private SpellActions() {}

    private static DataResult<ResourceLocation> type(String name) {
        ResourceLocation id =
                ResourceLocation.tryParse(
                        name.indexOf(':') < 0 ? SlopMagic.MOD_ID + ":" + name : name);
        if (id == null || !TYPES.containsKey(id)) {
            return DataResult.error(
                    () -> "type: unknown action \"" + name + "\", known: " + names());
        }
        return DataResult.success(id);
    }

    private static String names() {
        return String.join(", ", TYPES.keySet().stream().map(SpellActions::name).toList());
    }

    private static String name(ResourceLocation id) {
        return id.getNamespace().equals(SlopMagic.MOD_ID) ? id.getPath() : id.toString();
    }
}
