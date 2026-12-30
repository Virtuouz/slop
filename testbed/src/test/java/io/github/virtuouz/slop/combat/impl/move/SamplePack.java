package io.github.virtuouz.slop.combat.impl.move;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.Lifecycle;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;

/** MoveSamples' pack overlay. Keep the same closed bundle and calibration checks as MoveData. */
public final class SamplePack {
    private final JsonObject job;
    private final Map<ResourceLocation, Plan> plans = new HashMap<>();
    public final Moves moves;
    public final Plan.Bundle bundle;
    public final Calibration main;
    public final Calibration off;

    public SamplePack(JsonObject job) {
        this.job = job;
        var id = ResourceLocation.parse(job.get("profile").getAsString());
        moves =
                data(id, "moveset", Moveset.CODEC)
                        .moves()
                        .orElseThrow(() -> new IllegalArgumentException(id + " has no graph"));
        var light = plan(moves.light());
        if (job.has("version") && job.get("version").getAsDouble() != light.profile().version())
            throw new IllegalArgumentException(id + " expected version " + job.get("version"));
        if (light.profile().rules().isEmpty()) {
            bundle = null;
            main = null;
            off = null;
            moves.heavy()
                    .ifPresent(key -> {
                        if (plan(key).profile().rules().isPresent())
                            throw new IllegalArgumentException("Mixed versions for " + id);
                    });
            return;
        }
        var binding = light.profile().rules().orElseThrow().binding();
        var manifest = data(binding.manifest(), "manifest", Plan.Manifest.CODEC);
        var staged =
                Plan.bind(
                                moves.light(),
                                manifest,
                                key -> DataResult.success(plan(key)),
                                key ->
                                        DataResult.success(
                                                data(key, "support", Plan.SupportIndex.CODEC)))
                        .getOrThrow();
        moves.heavy()
                .ifPresent(key -> {
                    if (!staged.plans().containsKey(key))
                        throw new IllegalArgumentException("Unbound heavy " + key);
                });
        var registry = new MappedRegistry<>(Calibration.KEY, Lifecycle.stable());
        main = calibration(registry, binding.main());
        off =
                binding.off()
                        .map(key -> key.equals(binding.main()) ? main : calibration(registry, key))
                        .orElse(null);
        bundle =
                Calibration.check(
                                new RegistryAccess.ImmutableRegistryAccess(
                                        List.of(registry.freeze())),
                                staged)
                        .getOrThrow();
    }

    private Calibration calibration(
            MappedRegistry<Loaded<Calibration>> registry, ResourceLocation id) {
        var value = data(id, "calibration", Calibration.CODEC);
        registry.register(
                ResourceKey.create(Calibration.KEY, id),
                new Loaded<>(Optional.of(value), ""),
                RegistrationInfo.BUILT_IN);
        return value;
    }

    public Plan plan(ResourceLocation id) {
        return plans.computeIfAbsent(
                id,
                key -> {
                    var graph = data(key, "graph", Graph.CODEC);
                    var path = file(key, "profile");
                    var bytes = resource("datapack", path);
                    var profile =
                            bytes == null ? Profile.LEGACY : decode(bytes, Profile.codec(path));
                    var base =
                            Plan.of(key, graph, clip -> data(clip, "path", BladePath.CODEC))
                                    .getOrThrow();
                    return new Plan(key, graph, base.paths(), profile);
                });
    }

    public Clip clip(ResourceLocation id) {
        String path = "assets/" + id.getNamespace() + "/slop_combat/clip/" + id.getPath() + ".clip";
        var bytes = required("resourcepack", path);
        var clip = Clip.read(bytes);
        if (bundle != null) {
            for (var bake : bundle.manifest().support().values()) {
                if (!bake.clip().equals(id)) continue;
                if (Math.abs(clip.ticks() - bake.ticks()) > 1e-5
                        || !bake.sha256().equals(hash(bytes)))
                    throw new IllegalArgumentException(
                            path + " differs from revision " + bundle.manifest().revision());
            }
        }
        return clip;
    }

    private static String hash(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String file(ResourceLocation id, String kind) {
        return "data/" + id.getNamespace() + "/slop_combat/" + kind + "/" + id.getPath() + ".json";
    }

    private <T> T data(ResourceLocation id, String kind, Codec<T> codec) {
        var path = file(id, kind);
        return decode(required("datapack", path), codec);
    }

    private static <T> T decode(byte[] bytes, Codec<T> codec) {
        return codec.parse(
                        JsonOps.INSTANCE,
                        JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)))
                .getOrThrow();
    }

    private byte[] required(String pack, String path) {
        var bytes = resource(pack, path);
        if (bytes == null) throw new IllegalArgumentException("Missing " + path);
        return bytes;
    }

    private byte[] resource(String pack, String path) {
        try {
            if (job.has(pack)) {
                Path root = Path.of(job.get(pack).getAsString()).toAbsolutePath().normalize();
                Path file = root.resolve(path).normalize();
                if (!file.startsWith(root) || !Files.isDirectory(root))
                    throw new IllegalArgumentException("Invalid pack path " + file);
                if (!Files.notExists(file)) return Files.readAllBytes(file);
            }
            try (var in = SamplePack.class.getResourceAsStream("/" + path)) {
                return in == null ? null : in.readAllBytes();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
