package io.github.virtuouz.slop.combat.impl.pose;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.resources.ResourceLocation;

/** The same style can be used by several rarities. Only named weapons can ask for a painting. */
public final class TrailStyles {
    private static final ResourceLocation COMMON = id("common");
    private static final ResourceLocation RARE = id("rare");
    private static final ResourceLocation METAL = id("textures/trail/metal.png");
    private static final ResourceLocation BONE = id("textures/trail/bone.png");
    private static final ResourceLocation ARCANE = id("textures/trail/arcane.png");
    private static final Style PLAIN = new Style(.048, 1.8, .26, Profile.THREAD, Optional.empty());

    private final Map<ResourceLocation, Style> styles = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> rarity = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> named = new HashMap<>();

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, path);
    }

    public enum Profile {
        THREAD,
        EDGE,
        BAND,
        SPLIT,
        CROWN;

        static Profile read(JsonObject json) {
            if (!json.has("profile")) return BAND;
            for (Profile value : values()) {
                if (new JsonPrimitive(value.name().toLowerCase(Locale.ROOT))
                        .equals(json.get("profile"))) return value;
            }
            throw new JsonParseException("unknown trail profile");
        }
    }

    public record Style(
            double width,
            double ticks,
            double opacity,
            Profile profile,
            Optional<ResourceLocation> paint) {
        public ResourceLocation texture(String family) {
            return paint.orElseGet(() ->
                    switch (family) {
                        case "bone" -> BONE;
                        case "arcane" -> ARCANE;
                        default -> METAL;
                    });
        }

        /** Allow the heavier edge and drum to linger through the follow-through. */
        public double sweepTicks() {
            return switch (profile) {
                case THREAD, EDGE -> ticks;
                case BAND -> Math.min(4, ticks * 1.4);
                case SPLIT, CROWN -> Math.min(5, ticks * 1.25);
            };
        }

        private boolean normal() {
            return paint.isEmpty() && width <= .85 && ticks <= 4 && opacity <= .70;
        }
    }

    public TrailStyles(Map<ResourceLocation, JsonElement> files, Consumer<String> errors) {
        files.forEach((file, element) -> {
            try {
                if (!element.isJsonObject()) throw new JsonParseException("expected an object");
                JsonObject json = element.getAsJsonObject();
                String[] path = file.getPath().split("/", 2);
                if (path.length != 2)
                    throw new JsonParseException("expected style, rarity or named");
                ResourceLocation key = file.withPath(path[1]);
                switch (path[0]) {
                    case "style" ->
                            styles.put(
                                    key,
                                    new Style(
                                            number(json, "width", 2),
                                            number(json, "ticks", 5),
                                            number(json, "opacity", 1),
                                            Profile.read(json),
                                            json.has("texture")
                                                    ? Optional.of(reference(json, "texture"))
                                                    : Optional.empty()));
                    case "rarity" -> rarity.put(key, reference(json, "style"));
                    case "named" -> named.put(key, reference(json, "style"));
                    default -> throw new JsonParseException("expected style, rarity or named");
                }
            } catch (JsonParseException | NumberFormatException e) {
                errors.accept(file + " skipped. " + e.getMessage());
            }
        });
        if (!boss(COMMON).normal()) {
            styles.remove(COMMON);
            errors.accept("The common trail must be a normal style");
        }
        rarity.forEach((key, style) -> {
            if (!styles.containsKey(style) || !styles.get(style).normal())
                errors.accept(key + " needs a normal trail. Using common");
        });
    }

    public Style player(GearMod.Identity item) {
        Style style =
                item.named()
                        .map(named::get)
                        .map(styles::get)
                        .or(() ->
                                item.rarity()
                                        .map(rarity::get)
                                        .map(styles::get)
                                        .filter(Style::normal))
                        .orElseGet(() -> boss(COMMON));
        if (!item.crafted()) return style;
        Style limit = boss(RARE);
        if (!limit.normal()) limit = boss(COMMON);
        return new Style(
                Math.min(style.width, limit.width),
                Math.min(style.ticks, limit.ticks),
                Math.min(style.opacity, limit.opacity),
                style.profile.compareTo(limit.profile) > 0 ? limit.profile : style.profile,
                Optional.empty());
    }

    /** A boss chooses its own style directly, including painted sweeps. */
    public Style boss(ResourceLocation id) {
        return styles.getOrDefault(id, PLAIN);
    }

    private static double number(JsonObject json, String key, double max) {
        JsonElement value = json.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            double n = value.getAsDouble();
            if (n > 0 && n <= max) return n;
        }
        throw new JsonParseException(key + " must be positive and at most " + max);
    }

    private static ResourceLocation reference(JsonObject json, String key) {
        JsonElement value = json.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()) {
            var id = ResourceLocation.tryParse(value.getAsString());
            if (id != null) return id;
        }
        throw new JsonParseException("missing or invalid " + key);
    }
}
