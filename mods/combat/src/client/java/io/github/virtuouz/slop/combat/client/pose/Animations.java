package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * The drawn animations of the resource packs, by the moveset they belong to. A moveset without a
 * file, or with a broken one, moves by the poses worked out from its numbers.
 */
public final class Animations extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static Map<ResourceLocation, AnimationSet> sets = Map.of();

    private Animations() {
        super(new Gson(), "slop_combat/animation");
    }

    public static void register() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES)
                .registerReloadListener(new Animations());
        TrailFiles.register();
    }

    /**
     * What a player holds, if there are drawn animations for it.
     *
     * @param set how it moves
     */
    record Held(AnimationSet set, Holding holding) {}

    /** What the player holds now, by what the hands really do, or null. */
    @Nullable
    static Held of(Player player) {
        if (sets.isEmpty()
                || !ClientSettings.get().drawnAnimations()
                || player.getMainHandItem().isEmpty()) {
            return null;
        }
        Movesets.Found found =
                Movesets.of(player.level().registryAccess(), player.getMainHandItem()).orElse(null);
        AnimationSet set = found == null ? null : sets.get(found.id());
        if (found == null) return null;
        if (DualWielding.of(player).isPresent()) {
            // Large blades need a paired grip even when their own set only draws solo attacks.
            if ((set == null || set.pair() == null)
                    && found.id()
                            .equals(
                                    ResourceLocation.fromNamespaceAndPath(
                                            "slop_weapons", "ultra_greatsword"))) {
                set = sets.get(ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "hammer"));
            }
            return set == null || set.pair() == null ? null : new Held(set.pair(), Holding.PAIR);
        }
        if (set == null) return null;
        // A torch or a shield in the other hand leaves one for the weapon.
        boolean both = found.moveset().twoHanded() && player.getOffhandItem().isEmpty();
        return new Held(set, both ? Holding.BOTH : Holding.ONE);
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "animations");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager resources,
            ProfilerFiller profiler) {
        Map<ResourceLocation, AnimationSet> read = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                if (!json.isJsonObject()) {
                    throw new JsonParseException("it must be an object");
                }
                read.put(id, AnimationSet.read(json.getAsJsonObject()));
            } catch (JsonParseException e) {
                SlopCombat.LOGGER.error(
                        "Animation {}: {}. Its weapons use worked-out poses instead.",
                        id,
                        e.getMessage());
            }
        });
        sets = Map.copyOf(read);
    }
}
