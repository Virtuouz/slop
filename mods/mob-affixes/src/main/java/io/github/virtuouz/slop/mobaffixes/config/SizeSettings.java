package io.github.virtuouz.slop.mobaffixes.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How large one mob is at one tier.
 *
 * @param scale its size compared with the vanilla mob
 * @param width of its hitbox in blocks, which is as deep as it is wide. 0 is the vanilla width
 *     grown with {@code scale}.
 */
public record SizeSettings(double scale, double width) {
    public static final SizeSettings VANILLA = new SizeSettings(1, 0);

    /** The entry for every mob without one of its own. */
    public static final String OTHERS = "other";

    private static final List<Tier> TIERS =
            List.of(
                    Tier.LEATHER,
                    Tier.GOLD,
                    Tier.IRON,
                    Tier.DIAMOND,
                    Tier.NETHERITE,
                    Tier.NETHER_STAR);

    /** By entity ID, then by tier. */
    static final Map<String, Map<Tier, SizeSettings>> DEFAULTS = defaults();

    private static final Codec<SizeSettings> ONE =
            RecordCodecBuilder.create(i ->
                    i.group(
                                    Settings.setting("scale", Codec.doubleRange(0.1, 16), 1.0)
                                            .forGetter(SizeSettings::scale),
                                    Settings.setting("width", Codec.doubleRange(0, 16), 0.0)
                                            .forGetter(SizeSettings::width))
                            .apply(i, SizeSettings::new));

    /** Anything the file leaves out gets its default. */
    static final Codec<Map<String, Map<Tier, SizeSettings>>> ALL =
            Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Tier.CODEC, ONE))
                    .xmap(SizeSettings::complete, map -> map);

    private static Map<String, Map<Tier, SizeSettings>> complete(
            Map<String, Map<Tier, SizeSettings>> file) {
        Map<String, Map<Tier, SizeSettings>> result = new LinkedHashMap<>(DEFAULTS);
        file.forEach((mob, tiers) -> {
            Map<Tier, SizeSettings> merged =
                    new LinkedHashMap<>(result.getOrDefault(mob, DEFAULTS.get(OTHERS)));
            merged.putAll(tiers);
            result.put(mob, merged);
        });
        return result;
    }

    private static Map<String, Map<Tier, SizeSettings>> defaults() {
        Map<String, Map<Tier, SizeSettings>> all = new LinkedHashMap<>();
        // Bosses are as wide as their bodies in the models. Widths of models still to come are
        // estimates from their looks.
        boss(all, "creeper", 4.6, 5.8, 1, 1.1, 1.25, 1.5, 2.2, 3.5);
        boss(all, "zombie", 3.4, 6, 1, 1.1, 1.25, 1.5, 2.2, 3.4);
        boss(all, "skeleton", 2.8, 5, 1, 1.1, 1.25, 1.5, 2.2, 3.4);
        boss(all, "spider", 3.5, 6, 1, 1.1, 1.3, 1.6, 2.6, 4.2);
        boss(all, "enderman", 1.6, 3, 1, 1.05, 1.15, 1.3, 1.8, 2.6);
        boss(all, "witch", 2.6, 3, 1, 1.1, 1.25, 1.45, 2.1, 3.2);
        boss(all, "evoker", 2, 3.7, 1, 1.1, 1.25, 1.45, 2.1, 3.2);
        all.put(OTHERS, tiers(1, 1.05, 1.1, 1.2, 1.5, 2));
        return all;
    }

    /** A mob with a boss variant. Up to Diamond it is as wide as its scale says. */
    private static void boss(
            Map<String, Map<Tier, SizeSettings>> all,
            String mob,
            double netheriteWidth,
            double netherStarWidth,
            double... scales) {
        Map<Tier, SizeSettings> tiers = tiers(scales);
        tiers.compute(Tier.NETHERITE, (tier, size) -> new SizeSettings(size.scale, netheriteWidth));
        tiers.compute(
                Tier.NETHER_STAR, (tier, size) -> new SizeSettings(size.scale, netherStarWidth));
        all.put(ResourceLocation.withDefaultNamespace(mob).toString(), tiers);
    }

    private static Map<Tier, SizeSettings> tiers(double... scales) {
        Map<Tier, SizeSettings> result = new LinkedHashMap<>();
        for (int i = 0; i < TIERS.size(); i++) {
            result.put(TIERS.get(i), new SizeSettings(scales[i], 0));
        }
        return result;
    }
}
