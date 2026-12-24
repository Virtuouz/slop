package io.github.virtuouz.slop.weapons.api.gem;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.weapons.impl.gem.GemTypes;
import io.github.virtuouz.slop.weapons.impl.gem.Gems;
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
        return Gems.active(player).stream().map(Gems.Active::context).toList();
    }
}
