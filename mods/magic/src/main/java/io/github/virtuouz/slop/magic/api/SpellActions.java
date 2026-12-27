package io.github.virtuouz.slop.magic.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.impl.gear.TypeRegistry;
import java.util.List;
import net.minecraft.resources.ResourceLocation;

/** The kinds of actions a spell's file can name. */
public final class SpellActions {
    private static final int MOST = 8;

    private static final TypeRegistry<SpellAction> TYPES =
            new TypeRegistry<>("action", SpellAction::type);

    private SpellActions() {}

    /**
     * Call once, while the mod starts, on the server and in players' games.
     *
     * @param codec reads the fields next to {@code type}
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends SpellAction> codec) {
        TYPES.register(id, codec);
    }

    /** For actions with others inside. Any may be in it, also ones added later. */
    public static Codec<List<SpellAction>> list() {
        // Counted afterwards: a list with limits would call one with a mistake in it too short, and
        // keep the mistake to itself.
        return Codec.lazyInitialized(TYPES::codec)
                .listOf()
                .validate(list ->
                        list.isEmpty() || list.size() > MOST
                                ? DataResult.error(() ->
                                        "actions: 1 to "
                                                + MOST
                                                + " may stand next to each other, but there are "
                                                + list.size())
                                : DataResult.success(list));
    }
}
