package io.github.virtuouz.slop.core.api.gear.gem;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.core.impl.gear.ActiveGems;
import io.github.virtuouz.slop.core.impl.gear.GemTypes;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class GemBehaviors {
    private GemBehaviors() {}

    /**
     * @param codec reads the fields next to {@code type} in a gem file's {@code behavior}
     * @throws IllegalStateException if the ID is taken
     */
    public static void register(ResourceLocation id, MapCodec<? extends GemBehavior> codec) {
        GemTypes.BEHAVIORS.register(id, codec);
    }

    /** The gems at work for this player right now, main hand first. */
    public static List<GemContext> active(ServerPlayer player) {
        return ActiveGems.of(player).stream().map(ActiveGems.Active::context).toList();
    }
}
