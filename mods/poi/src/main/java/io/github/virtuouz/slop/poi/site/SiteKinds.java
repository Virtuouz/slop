package io.github.virtuouz.slop.poi.site;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.poi.planner.data.SiteRules;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.resources.ResourceLocation;

/**
 * The kinds of site that a {@code poi} file can name. A mod registers its own while the game
 * starts, before the data packs are read.
 */
public final class SiteKinds {
    private static final Map<String, SiteKind<?>> KINDS = new ConcurrentHashMap<>();

    static {
        register(id("surface"), new SurfaceSite());
        register(id("underground"), new UndergroundSite());
        register(id("below_ceiling"), new BelowCeilingSite());
        register(id("floating_island"), new FloatingIslandSite());
    }

    private SiteKinds() {}

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_poi", path);
    }

    public static void register(ResourceLocation id, SiteKind<?> kind) {
        if (KINDS.putIfAbsent(id.toString(), kind) != null) {
            throw new IllegalArgumentException("There is already a kind of site " + id);
        }
    }

    public static Optional<SiteKind<?>> get(String id) {
        return Optional.ofNullable(KINDS.get(id));
    }

    /** What is wrong with a {@code site}, if anything. */
    public static Optional<String> check(SiteRules rules) {
        SiteKind<?> kind = KINDS.get(rules.kind());
        if (kind == null) {
            return Optional.of(
                    "there is no kind of site "
                            + rules.kind()
                            + ", only "
                            + String.join(", ", new TreeSet<>(KINDS.keySet())));
        }
        return read(kind, rules.settings()).error().map(e -> "settings: " + e.message());
    }

    static <S> DataResult<S> read(SiteKind<S> kind, JsonObject settings) {
        return kind.settings().parse(JsonOps.INSTANCE, settings);
    }
}
