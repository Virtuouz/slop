package io.github.virtuouz.slop.occupations.client.body;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.io.IOException;
import java.io.Reader;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;

/**
 * Which body a kind of mob has and what an occupation carries, from {@code
 * assets/slop_occupations/occupied/looks.json} and the models it names.
 */
final class Looks {
    private static final ResourceLocation FILE = SlopOccupations.id("occupied/looks.json");
    private static final FileToIdConverter BODIES = FileToIdConverter.json("occupied/body");
    private static final FileToIdConverter LOADS = FileToIdConverter.json("occupied/item");

    /**
     * @param rare in place of the usual one for a few of them
     */
    private record Body(ResourceLocation usual, Optional<ResourceLocation> rare) {
        private static final Codec<Body> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("usual")
                                                .forGetter(Body::usual),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("rare")
                                                .forGetter(Body::rare))
                                .apply(i, Body::new));
    }

    private record File(
            Map<ResourceLocation, Body> bodies, Map<ResourceLocation, ResourceLocation> items) {
        private static final File NONE = new File(Map.of(), Map.of());
        private static final Codec<File> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        Codec.unboundedMap(ResourceLocation.CODEC, Body.CODEC)
                                                .fieldOf("bodies")
                                                .forGetter(File::bodies),
                                        Codec.unboundedMap(
                                                        ResourceLocation.CODEC,
                                                        ResourceLocation.CODEC)
                                                .fieldOf("items")
                                                .forGetter(File::items))
                                .apply(i, File::new));
    }

    /** One mob's. The load may be missing, for an occupation that nobody drew one for. */
    record Look(
            BoxModel body,
            ResourceLocation bodyPicture,
            @Nullable BoxModel load,
            @Nullable ResourceLocation loadPicture) {}

    private record Key(ResourceLocation mob, ResourceLocation occupation, boolean rare) {}

    private final File file;
    private final Map<ResourceLocation, BoxModel> bodies;
    private final Map<ResourceLocation, BoxModel> loads;
    private final Map<Key, Optional<Look>> looks = new HashMap<>();

    private Looks(
            File file,
            Map<ResourceLocation, BoxModel> bodies,
            Map<ResourceLocation, BoxModel> loads) {
        this.file = file;
        this.bodies = bodies;
        this.loads = loads;
    }

    static Looks none() {
        return new Looks(File.NONE, Map.of(), Map.of());
    }

    static Looks read(ResourceManager resources) {
        File file =
                resources
                        .getResource(FILE)
                        .map(Looks::json)
                        .flatMap(json ->
                                File.CODEC
                                        .parse(JsonOps.INSTANCE, json)
                                        .resultOrPartial(problem ->
                                                SlopOccupations.LOGGER.error(
                                                        "Can't read {}: {}", FILE, problem)))
                        .orElse(File.NONE);
        return new Looks(file, models(resources, BODIES), models(resources, LOADS));
    }

    private static Map<ResourceLocation, BoxModel> models(
            ResourceManager resources, FileToIdConverter files) {
        Map<ResourceLocation, BoxModel> models = new HashMap<>();
        files.listMatchingResources(resources)
                .forEach((path, resource) -> {
                    JsonObject json = json(resource);
                    if (json == null) {
                        return;
                    }
                    try {
                        models.put(files.fileToId(path), BoxModel.read(json));
                    } catch (RuntimeException e) {
                        SlopOccupations.LOGGER.error("Can't read the model {}", path, e);
                    }
                });
        return models;
    }

    @Nullable
    private static JsonObject json(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            SlopOccupations.LOGGER.error("Can't read a file of {}", resource.sourcePackId(), e);
            return null;
        }
    }

    /** Empty for a mob without a body of ours: it looks as it always does. */
    Optional<Look> of(ResourceLocation mob, ResourceLocation occupation, boolean rare) {
        return looks.computeIfAbsent(new Key(mob, occupation, rare), this::find);
    }

    private Optional<Look> find(Key key) {
        Body body = file.bodies.get(key.mob);
        if (body == null) {
            return Optional.empty();
        }
        ResourceLocation id = key.rare ? body.rare.orElse(body.usual) : body.usual;
        BoxModel model = bodies.get(id);
        if (model == null) {
            return Optional.empty();
        }
        ResourceLocation carried = file.items.get(key.occupation);
        BoxModel load = carried == null ? null : loads.get(carried);
        return Optional.of(
                new Look(
                        model,
                        picture(id, "body"),
                        load,
                        load == null ? null : picture(carried, "item")));
    }

    private static ResourceLocation picture(ResourceLocation id, String kind) {
        return id.withPath(path -> "textures/entity/" + kind + "/" + path + ".png");
    }
}
