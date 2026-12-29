package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.gate.Gates;
import io.github.virtuouz.slop.core.api.placed.PlacedBlocks;
import java.util.Set;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

record Requirements(
        @Nullable ResourceLocation dimension,
        @Nullable ResourceLocation biome,
        int minY,
        int maxY,
        String floor,
        boolean surface,
        boolean lostItems,
        int players,
        int homeBlocks,
        int from,
        int to,
        int moon,
        String weather,
        @Nullable Condition facts,
        @Nullable ResourceLocation gate) {
    static Requirements read(MinecraftServer server, JsonObject json) {
        Fields f =
                new Fields(
                        json,
                        "dimension",
                        "biome",
                        "min_y",
                        "max_y",
                        "floor",
                        "surface",
                        "lost_items",
                        "players",
                        "home_blocks",
                        "from",
                        "to",
                        "moon",
                        "weather",
                        "facts",
                        "gate");
        var dim = f.optional("dimension");
        if (dim != null && server.getLevel(ResourceKey.create(Registries.DIMENSION, dim)) == null)
            throw new IllegalArgumentException("Unknown dimension " + dim);
        var biome = f.optional("biome");
        if (biome != null
                && !server.registryAccess().registryOrThrow(Registries.BIOME).containsKey(biome))
            throw new IllegalArgumentException("Unknown biome " + biome);
        var gate = f.optional("gate");
        if (gate != null && !Gates.exists(gate))
            throw new IllegalArgumentException("Unknown gate " + gate);
        String weather = json.has("weather") ? f.text("weather") : "any";
        if (!Set.of("any", "clear", "rain", "thunder").contains(weather))
            throw new IllegalArgumentException("Unknown weather " + weather);
        String floor = json.has("floor") ? f.text("floor") : "any";
        if (!Set.of("any", "placed", "natural").contains(floor))
            throw new IllegalArgumentException("Unknown floor " + floor);
        int min = f.number("min_y", -2048, 2048, -2048);
        return new Requirements(
                dim,
                biome,
                min,
                f.number("max_y", min, 2048, 2048),
                floor,
                f.flag("surface"),
                f.flag("lost_items"),
                f.number("players", 1, 1000, 1),
                f.number("home_blocks", 0, 64, 0),
                f.number("from", 0, 23999, 0),
                f.number("to", 0, 23999, 23999),
                json.has("moon") ? f.number("moon", 0, 7, -1) : -1,
                weather,
                json.has("facts")
                        ? Condition.CODEC.parse(JsonOps.INSTANCE, json.get("facts")).getOrThrow()
                        : null,
                gate);
    }

    @Nullable
    String reason(ServerPlayer anchor, int radius) {
        var level = anchor.serverLevel();
        var server = level.getServer();
        var pos = anchor.blockPosition();
        if (!anchor.isAlive() || anchor.isSpectator() || !level.players().contains(anchor))
            return "Needs a living player";
        if (lostItems && !SecondCampfire.ready(anchor))
            return "Needs lost items and a player fit to fight";
        if (dimension != null && !dimension.equals(level.dimension().location()))
            return "Needs " + dimension;
        if (pos.getY() < minY || pos.getY() > maxY) return "Needs height " + minY + ".." + maxY;
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) == null)
            return "Place is not loaded";
        if (biome != null && !level.getBiome(pos).is(ResourceKey.create(Registries.BIOME, biome)))
            return "Needs biome " + biome;
        if (!floor.equals("any")
                && PlacedBlocks.isPlaced(level, pos.below()) != floor.equals("placed"))
            return "Needs " + floor + " ground";
        if (surface
                && Math.abs(
                                level.getHeight(
                                                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                                pos.getX(),
                                                pos.getZ())
                                        - pos.getY())
                        > Swarm.CLIMB) return "Needs the surface";
        int time = Math.floorMod(level.getDayTime(), 24000);
        if (from <= to ? time < from || time > to : time < from && time > to)
            return "Needs time " + from + ".." + to;
        if (moon >= 0 && moon != level.getMoonPhase()) return "Needs moon " + moon;
        String now = level.isThundering() ? "thunder" : level.isRaining() ? "rain" : "clear";
        if (!weather.equals("any") && !weather.equals(now)) return "Needs weather " + weather;
        if (facts != null && facts.test(server, anchor.getUUID()) != Condition.Outcome.MET)
            return "Facts unmet";
        if (gate != null && !Gates.check(server, gate, anchor.getUUID()).open())
            return "Closed gate " + gate;
        if (level.players().stream()
                        .filter(p ->
                                p.isAlive()
                                        && !p.isSpectator()
                                        && pos.closerToCenterThan(p.position(), radius))
                        .count()
                < players) return "Needs " + players + " players nearby";
        // Last, as it looks at many blocks.
        if (homeBlocks > 0 && Wild.homeNear(level, pos, homeBlocks)) return "Too close to a home";
        return null;
    }
}
