package io.github.virtuouz.slop.mobaffixes.mob;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.Mob;

/**
 * How many ticks a dead mob stays, so that a long death can be seen to its end. In {@code
 * data/<namespace>/slop_death_ticks/<mob>.json} of all data packs, by tier. Whatever isn't there
 * goes after the game's 20.
 */
public final class DeathTicks extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    static final int USUAL = 20;
    private static final int LONGEST = 1200;

    static final Codec<Map<Tier, Integer>> CODEC =
            Codec.unboundedMap(Tier.CODEC, Codec.intRange(USUAL, LONGEST));

    private static volatile Map<ResourceLocation, Map<Tier, Integer>> table = Map.of();

    private DeathTicks() {
        super(new Gson(), "slop_death_ticks");
    }

    public static void register() {
        ResourceManagerHelper.get(PackType.SERVER_DATA).registerReloadListener(new DeathTicks());
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopMobAffixes.id("death_ticks");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, Map<Tier, Integer>> read = new HashMap<>();
        files.forEach((mob, json) -> {
            if (!BuiltInRegistries.ENTITY_TYPE.containsKey(mob)) {
                SlopMobAffixes.LOGGER.warn("Death ticks for {}, which is no mob", mob);
            }
            CODEC.parse(JsonOps.INSTANCE, json)
                    .ifSuccess(ticks -> read.put(mob, ticks))
                    .ifError(error ->
                            SlopMobAffixes.LOGGER.error(
                                    "Death ticks of {} can't be loaded: {}", mob, error.message()));
        });
        table = Map.copyOf(read);
    }

    /**
     * @param usual what the game would do
     */
    public static int of(Mob mob, int usual) {
        Map<Tier, Integer> ticks = table.get(AffixedMobs.typeOf(mob));
        return ticks == null ? usual : ticks.getOrDefault(AffixedMobs.get(mob).tier(), usual);
    }
}
