package io.github.virtuouz.slop.mobaffixes.client.model;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.mob.LookMotion;
import io.github.virtuouz.slop.mobaffixes.mob.LookNames;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/** The tier looks that the resource packs hold. */
final class LookFiles {
    /** A settings file as written. Gson leaves out what isn't there as null. */
    private record Settings(
            boolean placeholder,
            @Nullable Float size,
            @Nullable Float shadow,
            @Nullable Map<String, Float> strikes,
            @Nullable Map<String, Float> speeds,
            @Nullable Map<String, List<List<String>>> warnings,
            @Nullable Map<String, PartSettings> parts,
            @Nullable TrackingSettings tracking) {}

    private record PartSettings(@Nullable List<String> show, @Nullable List<String> hide) {}

    private record TrackingSettings(
            @Nullable String bone,
            @Nullable Float range,
            @Nullable Float yaw,
            @Nullable Float pitch) {}

    private final ResourceManager resources;
    private final Map<String, Settings> looks = new HashMap<>();
    private final Map<String, LookMotion> motions = new HashMap<>();

    LookFiles(ResourceManager resources) {
        this.resources = resources;
        resources.listResources("looks", id -> id.getPath().endsWith(".json")).keySet().stream()
                .filter(id -> id.getNamespace().equals(SlopMobAffixes.MOD_ID))
                .forEach(this::read);
    }

    private void read(ResourceLocation file) {
        String path = file.getPath();
        String name = path.substring(path.lastIndexOf('/') + 1, path.length() - ".json".length());
        try (Reader reader = resources.openAsReader(file)) {
            JsonObject json = new Gson().fromJson(reader, JsonObject.class);
            Settings settings = new Gson().fromJson(json, Settings.class);
            // Another pack's stray file without a mob and a tier in its name is left alone.
            if (settings != null
                    && name.indexOf('_') > 0
                    && exists(LookSpec.geo("look/" + folder(name)))) {
                looks.put(name, settings);
                motions.put(
                        name,
                        LookMotion.read(
                                json,
                                mistake ->
                                        SlopMobAffixes.LOGGER.error("In {}: {}", file, mistake)));
            }
        } catch (IOException | JsonParseException e) {
            SlopMobAffixes.LOGGER.error("Could not read {}", file, e);
        }
    }

    boolean has(String look) {
        return looks.containsKey(look);
    }

    /** Whether this very look is there and is more than a placeholder. */
    boolean isFinished(String look) {
        return has(look) && !looks.get(look).placeholder;
    }

    boolean exists(ResourceLocation file) {
        return resources.getResource(file).isPresent();
    }

    /** Whether the glow picture has any pixel to show. Drawing an empty one costs a whole model. */
    private boolean glows(ResourceLocation file) {
        if (!exists(file)) {
            return false;
        }
        try (InputStream in = resources.open(file);
                NativeImage image = NativeImage.read(in)) {
            for (int x = 0; x < image.getWidth(); x++) {
                for (int y = 0; y < image.getHeight(); y++) {
                    if ((image.getPixelRGBA(x, y) >>> 24) != 0) {
                        return true;
                    }
                }
            }
        } catch (IOException e) {
            SlopMobAffixes.LOGGER.error("Could not read {}", file, e);
        }
        return false;
    }

    private static String folder(String look) {
        return LookNames.mob(look) + "/" + look;
    }

    /** What draws this look, which must exist. */
    LookSpec spec(String look, BossModels.Title boss) {
        Settings settings = looks.get(look);
        float size = settings.size == null ? 1 : settings.size;
        List<ResourceLocation> animations = new ArrayList<>();
        Map<String, Float> strikes = new HashMap<>(boss.look().strikes());
        Map<String, Float> speeds = new HashMap<>();
        // Highest first: each look adds to the ones below it, and then to the boss.
        for (String below : LookNames.chain(look).reversed()) {
            if (has(below)) {
                animations.addFirst(LookSpec.animation("look/" + folder(below)));
                Settings lower = looks.get(below);
                if (lower.strikes != null) {
                    strikes.putAll(lower.strikes);
                }
                // The chain starts at this look, whose own speeds come first.
                if (lower.speeds != null) {
                    lower.speeds.forEach(speeds::putIfAbsent);
                }
            }
        }
        animations.add(LookSpec.animation("entity/" + boss.look().title()));
        Map<String, LookSpec.Part> parts = new HashMap<>();
        if (settings.parts != null) {
            settings.parts.forEach((condition, part) ->
                    parts.put(
                            condition,
                            new LookSpec.Part(
                                    part.show == null ? List.of() : part.show,
                                    part.hide == null ? List.of() : part.hide)));
        }
        LookSpec.Tracking tracking = null;
        TrackingSettings t = settings.tracking;
        if (t != null) {
            tracking =
                    new LookSpec.Tracking(
                            t.bone == null ? "look" : t.bone,
                            t.range == null ? 16 : t.range,
                            t.yaw == null ? 70 : t.yaw,
                            t.pitch == null ? 40 : t.pitch);
        }
        return new LookSpec(
                false,
                LookSpec.geo("look/" + folder(look)),
                LookSpec.image("look/" + folder(look)),
                animations,
                size,
                settings.shadow == null ? 0.5F * size : settings.shadow,
                glows(LookSpec.image("look/" + folder(look) + "_glowmask")),
                strikes,
                speeds,
                settings.warnings == null ? Map.of() : settings.warnings,
                parts,
                tracking,
                Map.of(),
                Map.of(),
                motions.get(look));
    }
}
