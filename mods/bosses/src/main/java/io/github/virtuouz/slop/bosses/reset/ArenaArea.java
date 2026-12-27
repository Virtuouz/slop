package io.github.virtuouz.slop.bosses.reset;

import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * One arena, from {@code data/<namespace>/arena_reset/<name>.json}: an upright cylinder in one
 * dimension, and what belongs there. Everything else counts as built.
 */
public final class ArenaArea {
    static final int MAX_RADIUS = 512;

    /** Blocks that belong, everywhere or in one place. */
    record BlockRule(BlockSet blocks, ArenaPlace where) {}

    record EntityRule(EntityType<?> entity, ArenaPlace where) {}

    private final ResourceLocation id;
    private final String json;
    private final ResourceKey<Level> dimension;
    final int centerX;
    final int centerZ;
    final int radius;
    final int minY;
    final int maxY;
    final List<BlockRule> belongs = new ArrayList<>();
    final Set<EntityType<?>> removesEntities = new HashSet<>();
    final List<EntityRule> belongingEntities = new ArrayList<>();

    private ArenaArea(ResourceLocation id, JsonElement json) {
        this.id = id;
        this.json = json.toString();
        JsonFields fields = new JsonFields(json, id.toString());
        dimension = ResourceKey.create(Registries.DIMENSION, fields.id("dimension"));
        int[] center = fields.integers("center", 2);
        centerX = center[0];
        centerZ = center[1];
        radius = fields.integer("radius", 1, MAX_RADIUS);
        minY = fields.integer("min_y", -2048, 2047);
        maxY = fields.integer("max_y", minY, 2047);
        String list = fields.where("belongs");
        for (JsonElement entry : fields.array("belongs")) {
            JsonFields rule = new JsonFields(entry, list);
            belongs.add(new BlockRule(BlockSet.parse(rule.strings("blocks"), list), place(rule)));
            rule.done();
        }
        for (String name : fields.strings("removes_entities")) {
            removesEntities.add(entity(name, fields.where("removes_entities")));
        }
        list = fields.where("belonging_entities");
        for (JsonElement entry : fields.array("belonging_entities")) {
            JsonFields rule = new JsonFields(entry, list);
            belongingEntities.add(new EntityRule(entity(rule.string("entity"), list), place(rule)));
            rule.done();
        }
        fields.done();
    }

    /**
     * @throws JsonParseException if anything in it is missing, unknown or wrong
     */
    public static ArenaArea parse(ResourceLocation id, JsonElement json) {
        return new ArenaArea(id, json);
    }

    private static ArenaPlace place(JsonFields rule) {
        return rule.has("where")
                ? ArenaPlaces.parse(new JsonFields(rule.get("where"), rule.where("where")))
                : null;
    }

    private static EntityType<?> entity(String name, String where) {
        return BuiltInRegistries.ENTITY_TYPE
                .getOptional(JsonFields.id(name, where))
                .orElseThrow(() -> new JsonParseException(where + ": there is no entity " + name));
    }

    public ResourceLocation id() {
        return id;
    }

    public ResourceKey<Level> dimension() {
        return dimension;
    }

    /** The file's content. A running reset keeps it, so that it goes on with the same rules. */
    String json() {
        return json;
    }

    public int centerX() {
        return centerX;
    }

    public int centerZ() {
        return centerZ;
    }

    public int minY() {
        return minY;
    }

    public int maxY() {
        return maxY;
    }

    public boolean contains(int x, int y, int z) {
        return y >= minY && y <= maxY && covers(x, z);
    }

    boolean covers(int x, int z) {
        long dx = x - centerX;
        long dz = z - centerZ;
        return dx * dx + dz * dz <= (long) radius * radius;
    }
}
