package io.github.virtuouz.slop.titles.impl.data;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.resources.ResourceLocation;

/**
 * Which things a file is about: IDs, {@code #tags}, {@code namespace:*} for all of one mod, or
 * {@code *} for all.
 */
public record Of(List<String> entries) {
    /** How exactly something is meant. The most exact file wins. */
    public static final int NO = 0;

    private static final int ALL = 1;
    private static final int NAMESPACE = 2;
    private static final int TAG = 3;
    private static final int ID = 4;

    public static final Of NOTHING = new Of(List.of());

    static final Codec<Of> CODEC =
            Codec.STRING.validate(Of::check).listOf().xmap(Of::new, Of::entries);

    private static DataResult<String> check(String entry) {
        String id = entry.startsWith("#") ? entry.substring(1) : entry;
        boolean fine =
                entry.equals("*")
                        || (entry.endsWith(":*")
                                ? ResourceLocation.isValidNamespace(
                                        entry.substring(0, entry.length() - 2))
                                : ResourceLocation.tryParse(id) != null);
        return fine
                ? DataResult.success(entry)
                : DataResult.error(() -> "Not an ID, #tag, namespace:* or *: " + entry);
    }

    /** How exactly it is meant, or {@link #NO}. */
    public int match(ResourceLocation id, Predicate<ResourceLocation> hasTag) {
        int best = NO;
        for (String entry : entries) {
            int level = level(entry, id, hasTag);
            best = Math.max(best, level);
        }
        return best;
    }

    private static int level(
            String entry, ResourceLocation id, Predicate<ResourceLocation> hasTag) {
        if (entry.equals("*")) {
            return ALL;
        }
        if (entry.endsWith(":*")) {
            return entry.equals(id.getNamespace() + ":*") ? NAMESPACE : NO;
        }
        if (entry.startsWith("#")) {
            return hasTag.test(ResourceLocation.parse(entry.substring(1))) ? TAG : NO;
        }
        return ResourceLocation.parse(entry).equals(id) ? ID : NO;
    }
}
