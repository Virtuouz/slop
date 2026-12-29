package io.github.virtuouz.slop.core.api.mob;

import io.github.virtuouz.slop.core.impl.Guard;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** On the server thread. Without a provider a mob has no side and kills pay as usual. */
public final class Factions {
    public interface Provider {
        Optional<ResourceLocation> of(Mob mob);

        boolean allowsLoot(Mob victim);
    }

    private static volatile @Nullable Provider provider;

    private Factions() {}

    public static void provide(Provider factions) {
        provider = factions;
    }

    public static Optional<ResourceLocation> of(Mob mob) {
        Provider asked = provider;
        return asked == null
                ? Optional.empty()
                : Guard.get(asked, () -> asked.of(mob), Optional.empty());
    }

    /** Ask at death, including for extra rewards that bypass the game's loot tables. */
    public static boolean allowsLoot(Mob victim) {
        Provider asked = provider;
        return asked == null || Guard.get(asked, () -> asked.allowsLoot(victim), true);
    }
}
