package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

/**
 * The drawn bodies of moves: {@code assets/<pack>/slop_combat/clip/<id>.clip}. Only legacy moves
 * can use the usual body when the file is missing.
 */
public final class Clips extends SimplePreparableReloadListener<Clips.Art>
        implements IdentifiableResourceReloadListener {
    private static final String FOLDER = "slop_combat/clip";
    private static final String END = ".clip";
    // A clip is some ten thousand bytes. Nothing a pack brings may fill the memory.
    private static final int LARGEST = 4 << 20;

    private static final Map<ResourceLocation, Float> MOUNTS = new HashMap<>();

    static float mount(ResourceLocation graph, Clip clip) {
        var file = graph.withPath("slop_combat/mount/" + graph.getPath().split("/")[0] + ".json");
        float mount =
                MOUNTS.computeIfAbsent(
                        file,
                        key -> {
                            var resource =
                                    Minecraft.getInstance().getResourceManager().getResource(key);
                            if (resource.isEmpty()) return Float.NaN;
                            try (var reader = resource.get().openAsReader()) {
                                return JsonParser.parseReader(reader)
                                        .getAsJsonObject()
                                        .get("socket")
                                        .getAsFloat();
                            } catch (IOException | RuntimeException ex) {
                                com.mojang.logging.LogUtils.getLogger()
                                        .warn("Invalid socket {}", key, ex);
                                return Float.NaN;
                            }
                        });
        return Float.isFinite(mount) ? mount : clip.take().initialMount();
    }

    private static int revision;

    static int revision() {
        return revision;
    }

    private static Art current = new Art(Map.of(), Map.of(), Map.of());

    record Art(
            Map<ResourceLocation, Clip> clips,
            Map<ResourceLocation, String> hashes,
            Map<ResourceLocation, String> stances,
            Map<ResourceLocation, AnimationSet> animations,
            Map<ResourceLocation, Overlap> overlap) {
        Art(
                Map<ResourceLocation, Clip> clips,
                Map<ResourceLocation, String> hashes,
                Map<ResourceLocation, String> stances,
                Map<ResourceLocation, AnimationSet> animations) {
            this(clips, hashes, stances, animations, Map.of());
        }

        Art(
                Map<ResourceLocation, Clip> clips,
                Map<ResourceLocation, String> hashes,
                Map<ResourceLocation, String> stances) {
            this(clips, hashes, stances, Map.of());
        }

        Optional<String> problem(Plan.Bundle bundle) {
            var manifest = bundle.manifest();
            if (!manifest.stanceSha256().equals(stances.get(manifest.stance())))
                return Optional.of("animation/" + manifest.stance() + " missing or wrong SHA-256");
            var binding = bundle.root().profile().rules().orElseThrow().binding();
            var rows = binding.stance().rows();
            if (!rows.isEmpty()) {
                var animation = animations.get(manifest.stance());
                if (animation != null && binding.off().isPresent()) animation = animation.pair();
                if (animation == null
                        || animation.locomotion() == null
                        || !animation.locomotion().covers(rows))
                    return Optional.of(
                            "animation/"
                                    + manifest.stance()
                                    + " missing stance pose or hand layout");
            }
            for (var plan : bundle.plans().values()) {
                for (var entry : plan.profile().rules().orElseThrow().nodes().entrySet()) {
                    var bake = manifest.support().get(entry.getValue().motion().support());
                    var clip = clips.get(bake.clip());
                    String where =
                            plan.id()
                                    + " nodes."
                                    + entry.getKey()
                                    + " clip/"
                                    + bake.clip()
                                    + ".clip";
                    if (clip == null) return Optional.of(where + " missing");
                    if (!bake.sha256().equals(hashes.get(bake.clip())))
                        return Optional.of(where + " wrong SHA-256");
                    for (var tracks : java.util.List.of(clip.body(), clip.own())) {
                        for (var track : tracks.entrySet()) {
                            if (Math.abs(track.getValue().ticks() - bake.ticks()) > 1e-3)
                                return Optional.of(where + " wrong duration " + track.getKey());
                        }
                    }
                }
            }
            return Optional.empty();
        }

        boolean accepts(RegistryAccess data, Art previous) {
            boolean valid = true;
            var profiles = data.registry(MoveData.PROFILES);
            if (profiles.isEmpty()) return true;
            for (var id : profiles.get().keySet()) {
                if (!MoveData.declared(data, id)) continue;
                var staged = MoveData.bundle(data, id).result();
                if (staged.isEmpty()) continue;
                var problem = problem(staged.get());
                if (problem.isPresent()) {
                    SlopCombat.LOGGER.error(
                            "Refused {} revision {}: {}",
                            id,
                            staged.get().manifest().revision(),
                            problem.get());
                    // A different broken style must not let this reload replace a working one.
                    if (previous.problem(staged.get()).isEmpty()) valid = false;
                }
            }
            return valid;
        }
    }

    static String digest(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    // Those without a file, or with a broken one, that the log already names.
    private static final Set<ResourceLocation> MISSED = new HashSet<>();

    private Clips() {}

    static Art art() {
        return current;
    }

    public static void register() {
        MoveData.clientArt(bundle -> current.problem(bundle));
        ClientPlayConnectionEvents.JOIN.register(
                (handler, sender, client) -> current.accepts(handler.registryAccess(), current));
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(new Clips());
    }

    @Nullable
    static Clip get(ResourceLocation id) {
        Clip clip = current.clips.get(id);
        if (clip == null && MISSED.add(id)) {
            SlopCombat.LOGGER.warn("There is no clip {}. The usual body follows its blade.", id);
        }
        return clip;
    }

    @Override
    public ResourceLocation getFabricId() {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, "clips");
    }

    @Override
    protected Art prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, String> hashes = new HashMap<>();
        Map<ResourceLocation, String> stances = new HashMap<>();
        Map<ResourceLocation, Clip> read = new HashMap<>();
        for (Map.Entry<ResourceLocation, Resource> file :
                resources.listResources(FOLDER, path -> path.getPath().endsWith(END)).entrySet()) {
            String path = file.getKey().getPath();
            ResourceLocation id =
                    file.getKey()
                            .withPath(
                                    path.substring(
                                            FOLDER.length() + 1, path.length() - END.length()));
            try (var from = file.getValue().open()) {
                byte[] bytes = from.readNBytes(LARGEST + 1);
                if (bytes.length > LARGEST) throw new IOException("clip exceeds 4 MiB");
                read.put(id, Clip.read(bytes));
                hashes.put(id, digest(bytes));
            } catch (IOException | IllegalArgumentException e) {
                SlopCombat.LOGGER.error(
                        "Clip {} from {}: {}", id, file.getValue().sourcePackId(), e.getMessage());
            }
        }
        Map<ResourceLocation, AnimationSet> animations = new HashMap<>();
        String folder = "slop_combat/animation";
        resources
                .listResources(folder, key -> key.getPath().endsWith(".json"))
                .forEach((key, file) -> {
                    String path = key.getPath();
                    var id = key.withPath(path.substring(folder.length() + 1, path.length() - 5));
                    try (var from = file.open()) {
                        byte[] bytes = from.readNBytes(LARGEST + 1);
                        if (bytes.length > LARGEST) return;
                        animations.put(
                                id,
                                AnimationSet.read(
                                        JsonParser.parseString(
                                                        new String(bytes, StandardCharsets.UTF_8))
                                                .getAsJsonObject()));
                        stances.put(id, digest(bytes));
                    } catch (IOException | RuntimeException error) {
                        SlopCombat.LOGGER.warn(
                                "Cannot bind animation {} from {}: {}",
                                key,
                                file.sourcePackId(),
                                error.getMessage());
                    }
                });
        return new Art(
                Map.copyOf(read),
                Map.copyOf(hashes),
                Map.copyOf(stances),
                Map.copyOf(animations),
                Overlap.read(resources));
    }

    @Override
    protected void apply(Art read, ResourceManager resources, ProfilerFiller profiler) {
        var level = Minecraft.getInstance().level;
        if (level != null && !read.accepts(level.registryAccess(), current)) return;
        current = read;
        MOUNTS.clear();
        revision++;
        MISSED.clear();
    }
}
