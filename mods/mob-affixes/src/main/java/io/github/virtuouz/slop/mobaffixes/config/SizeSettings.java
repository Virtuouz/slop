package io.github.virtuouz.slop.mobaffixes.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.core.api.config.Settings;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/**
 * How large one mob is at one tier. The hitbox's two numbers stand on their own, so a boss may be
 * much wider than it is tall, or the other way round.
 *
 * @param scale its size compared with the vanilla mob: of the model, and of the distances of a
 *     boss's moves
 * @param width of its hitbox in blocks, which is as deep as it is wide. 0 is the vanilla width
 *     grown with {@code scale}.
 * @param height of its hitbox in blocks. 0 is the vanilla height grown with {@code scale}.
 */
public record SizeSettings(double scale, double width, double height) {
    public static final SizeSettings VANILLA = new SizeSettings(1, 0, 0);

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
                                            .forGetter(SizeSettings::width),
                                    Settings.setting("height", Codec.doubleRange(0, 16), 0.0)
                                            .forGetter(SizeSettings::height))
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
        // One line per boss: the scale from Leather to Nether Star, then the width and height of
        // the hitbox at Netherite and at Nether Star, after the model the game has today. 0 is
        // where the scaled vanilla box already fits it. MINIBOSS_SPEC.md has the numbers for the
        // bodies still to come.
        boss(all, "creeper", of(1, 1.1, 1.25, 1.5, 2.2, 3.5), of(3.5, 0), of(5.8, 0));
        boss(all, "zombie", of(1, 1.1, 1.25, 1.5, 2.2, 3.4), of(3.5, 3.3), of(3, 5));
        boss(all, "skeleton", of(1, 1.1, 1.25, 1.5, 2.2, 3.4), of(2.2, 5.5), of(3, 4));
        boss(all, "spider", of(1, 1.1, 1.3, 1.6, 2.6, 4.2), of(3.5, 2.8), of(6, 4.2));
        boss(all, "enderman", of(1, 1.05, 1.15, 1.3, 1.8, 3.1), of(1.8, 0), of(1.6, 9));
        boss(all, "witch", of(1, 1.1, 1.25, 1.45, 2.1, 3.2), of(3, 5.2), of(5.1, 5.5));
        boss(all, "evoker", of(1, 1.1, 1.25, 1.45, 2.1, 3.2), of(3, 4.9), of(2.9, 0));
        all.put(OTHERS, tiers(of(1, 1.05, 1.1, 1.2, 1.5, 2)));
        return all;
    }

    /**
     * A boss's size that a newer version changed: the default an older file has, then the new one.
     */
    record Resize(String mob, Tier tier, SizeSettings old, SizeSettings now) {}

    /**
     * Every change to the default sizes since files are upgraded, oldest first. A new line goes
     * with a new version in {@link AffixConfig#UPGRADE}.
     */
    private static final List<Resize> RESIZED =
            List.of(
                    new Resize(
                            "minecraft:creeper",
                            Tier.NETHERITE,
                            new SizeSettings(2.2, 2.3, 0),
                            new SizeSettings(2.2, 3.5, 0)),
                    new Resize(
                            "minecraft:creeper",
                            Tier.NETHER_STAR,
                            new SizeSettings(3.5, 3.6, 0),
                            new SizeSettings(3.5, 5.8, 0)),
                    new Resize(
                            "minecraft:evoker",
                            Tier.NETHERITE,
                            new SizeSettings(2.1, 1.9, 0),
                            new SizeSettings(2.1, 3, 4.9)),
                    new Resize(
                            "minecraft:enderman",
                            Tier.NETHER_STAR,
                            new SizeSettings(2.6, 2.7, 0),
                            new SizeSettings(3.1, 1.6, 9)),
                    // The Charnel Titan is lower and wider than the old body.
                    new Resize(
                            "minecraft:zombie",
                            Tier.NETHERITE,
                            new SizeSettings(2.2, 2.8, 5),
                            new SizeSettings(2.2, 3.5, 3.3)),
                    // The Grave of Nations has its own body.
                    new Resize(
                            "minecraft:zombie",
                            Tier.NETHER_STAR,
                            new SizeSettings(3.4, 4.3, 7.7),
                            new SizeSettings(3.4, 3, 5)),
                    // The Ossuary Leviathan's box follows its model.
                    new Resize(
                            "minecraft:skeleton",
                            Tier.NETHER_STAR,
                            new SizeSettings(3.4, 3.4, 8.4),
                            new SizeSettings(3.4, 3, 4)),
                    spider(Tier.NETHERITE, 2.6, 2.8, 3.5, 2.8),
                    spider(Tier.NETHER_STAR, 4.2, 4.5, 6, 4.2),
                    new Resize(
                            "minecraft:witch",
                            Tier.NETHERITE,
                            new SizeSettings(2.1, 2.2, 0),
                            new SizeSettings(2.1, 3, 5.2)),
                    new Resize(
                            "minecraft:witch",
                            Tier.NETHER_STAR,
                            new SizeSettings(3.2, 3.4, 0),
                            new SizeSettings(3.2, 5.1, 5.5)));

    /** The spider bosses had the vanilla width until their own bodies came. */
    private static Resize spider(
            Tier tier, double scale, double oldHeight, double width, double height) {
        return new Resize(
                "minecraft:spider",
                tier,
                new SizeSettings(scale, 0, oldHeight),
                new SizeSettings(scale, width, height));
    }

    /** Gives an older file the new sizes, where it still has the old ones. */
    static void resize(JsonObject file) {
        resize(file, RESIZED);
    }

    static void resize(JsonObject file, List<Resize> resized) {
        if (!(file.get("sizes") instanceof JsonObject sizes
                && sizes.get("mobs") instanceof JsonObject mobs)) {
            return;
        }
        for (Resize change : resized) {
            if (mobs.get(change.mob()) instanceof JsonObject tiers
                    && tiers.get(change.tier().getSerializedName()) instanceof JsonObject size
                    && has(size, "scale", change.old().scale(), 1)
                    && has(size, "width", change.old().width(), 0)
                    && has(size, "height", change.old().height(), 0)) {
                size.addProperty("scale", change.now().scale());
                size.addProperty("width", change.now().width());
                size.addProperty("height", change.now().height());
            }
        }
    }

    /**
     * @param missing what a file that leaves it out means
     */
    private static boolean has(JsonObject size, String name, double value, double missing) {
        JsonElement found = size.get(name);
        if (found == null) {
            return value == missing;
        }
        return found instanceof JsonPrimitive number
                && number.isNumber()
                && number.getAsDouble() == value;
    }

    private static double[] of(double... numbers) {
        return numbers;
    }

    /** A mob with a boss variant. Up to Diamond its hitbox is as its scale says. */
    private static void boss(
            Map<String, Map<Tier, SizeSettings>> all,
            String mob,
            double[] scales,
            double[] netherite,
            double[] netherStar) {
        Map<Tier, SizeSettings> tiers = tiers(scales);
        tiers.compute(Tier.NETHERITE, (tier, size) -> size.boxed(netherite));
        tiers.compute(Tier.NETHER_STAR, (tier, size) -> size.boxed(netherStar));
        all.put(ResourceLocation.withDefaultNamespace(mob).toString(), tiers);
    }

    private SizeSettings boxed(double[] box) {
        return new SizeSettings(scale, box[0], box[1]);
    }

    private static Map<Tier, SizeSettings> tiers(double[] scales) {
        Map<Tier, SizeSettings> result = new LinkedHashMap<>();
        for (int i = 0; i < TIERS.size(); i++) {
            result.put(TIERS.get(i), new SizeSettings(scales[i], 0, 0));
        }
        return result;
    }
}
