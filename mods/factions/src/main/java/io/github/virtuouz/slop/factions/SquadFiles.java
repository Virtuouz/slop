package io.github.virtuouz.slop.factions;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.LoggerFactory;

final class SquadFiles extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    record Slot(ResourceLocation mob, Optional<ResourceLocation> occupation) {
        static final Codec<Slot> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC.fieldOf("mob").forGetter(Slot::mob),
                                        ResourceLocation.CODEC
                                                .optionalFieldOf("occupation")
                                                .forGetter(Slot::occupation))
                                .apply(i, Slot::new));
    }

    record Line(ResourceLocation side, Slot leader, List<Slot> followers) {
        static final Codec<Line> CODEC =
                RecordCodecBuilder.create(i ->
                        i.group(
                                        ResourceLocation.CODEC
                                                .fieldOf("side")
                                                .forGetter(Line::side),
                                        Slot.CODEC.fieldOf("leader").forGetter(Line::leader),
                                        Slot.CODEC
                                                .listOf(3, 8)
                                                .fieldOf("followers")
                                                .forGetter(Line::followers))
                                .apply(i, Line::new));
    }

    static volatile Map<ResourceLocation, Line> lines = Map.of();

    SquadFiles() {
        super(new Gson(), "slop_squad");
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopFactions.id("squads");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Map<ResourceLocation, Line> read = new HashMap<>();
        files.forEach((id, json) ->
                Line.CODEC
                        .parse(JsonOps.INSTANCE, json)
                        .mapError(error -> {
                            LoggerFactory.getLogger(SlopFactions.MOD_ID)
                                    .error("Skipping squad {}: {}", id, error);
                            return error;
                        })
                        .result()
                        .ifPresent(line -> read.put(id, line)));
        lines = Map.copyOf(read);
    }
}
