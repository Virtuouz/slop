package io.github.virtuouz.slop.biomes.assemble;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.biomes.data.Ground;
import io.github.virtuouz.slop.biomes.data.Growth;
import io.github.virtuouz.slop.biomes.data.Life;
import io.github.virtuouz.slop.biomes.data.Mood;
import io.github.virtuouz.slop.biomes.world.GroundBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Consumer;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.Holder;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.Music;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.AmbientAdditionsSettings;
import net.minecraft.world.level.biome.AmbientMoodSettings;
import net.minecraft.world.level.biome.AmbientParticleSettings;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeGenerationSettings;
import net.minecraft.world.level.biome.BiomeSpecialEffects;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Turns the parts of one biome into the game's own things. What isn't in the game, such as a mob of
 * a mod that was removed, is reported and missing, and the rest of the biome stays.
 */
final class Maker {
    private final Assembler.Game game;
    private final GrowthOrder<PlacedFeature> order;
    private final Consumer<String> missing;

    Maker(Assembler.Game game, GrowthOrder<PlacedFeature> order, Consumer<String> missing) {
        this.game = game;
        this.order = order;
        this.missing = missing;
    }

    Biome biome(Growth growth, Mood mood, Life life) {
        return new Biome.BiomeBuilder()
                .temperature(mood.weather().temperature())
                .downfall(mood.weather().downfall())
                .hasPrecipitation(mood.weather().precipitation())
                .specialEffects(effects(mood))
                .generationSettings(growth(growth))
                .mobSpawnSettings(life(life))
                .build();
    }

    GroundBlocks ground(Ground ground) {
        List<GroundBlocks.Patch> patches = new ArrayList<>();
        MappedRegistry<NormalNoise.NoiseParameters> noises = game.registry(Registries.NOISE);
        ground.patches()
                .forEach((name, patch) -> {
                    ResourceLocation noise = ResourceLocation.parse(patch.noise());
                    if (!noises.containsKey(noise)) {
                        missing.accept("ground.patches: there is no noise " + noise);
                        return;
                    }
                    block("patches", Optional.of(name))
                            .ifPresent(block ->
                                    patches.add(
                                            new GroundBlocks.Patch(
                                                    block,
                                                    ResourceKey.create(Registries.NOISE, noise),
                                                    patch.min(),
                                                    patch.max())));
                });
        return new GroundBlocks(
                block("top", ground.top()).orElse(null),
                block("below", ground.below()).orElse(null),
                ground.depth(),
                block("cliff", ground.cliff()).orElse(null),
                block("under_water", ground.underWater()).orElse(null),
                patches);
    }

    private Optional<BlockState> block(String field, Optional<String> name) {
        return name.flatMap(block -> {
            try {
                return Optional.of(
                        BlockStateParser.parseForBlock(
                                        BuiltInRegistries.BLOCK.asLookup(), block, false)
                                .blockState());
            } catch (CommandSyntaxException e) {
                missing.accept("ground." + field + ": " + e.getMessage());
                return Optional.empty();
            }
        });
    }

    private BiomeGenerationSettings growth(Growth growth) {
        BiomeGenerationSettings.PlainBuilder builder = new BiomeGenerationSettings.PlainBuilder();
        MappedRegistry<PlacedFeature> known = game.registry(Registries.PLACED_FEATURE);
        Map<PlacedFeature, Holder<PlacedFeature>> holders = Assembler.values(known);
        Map<String, PlacedFeature> byId = Assembler.byId(known);
        Map<GenerationStep.Decoration, List<PlacedFeature>> steps = new TreeMap<>();
        growth.features()
                .forEach((id, step) -> {
                    PlacedFeature feature = byId.get(id);
                    if (feature == null) {
                        missing.accept("growth.features: there is no placed feature " + id);
                    } else {
                        steps.computeIfAbsent(step, s -> new ArrayList<>()).add(feature);
                    }
                });
        steps.forEach((step, features) ->
                order.sort(step.ordinal(), features)
                        .forEach(feature -> builder.addFeature(step, holders.get(feature))));

        MappedRegistry<ConfiguredWorldCarver<?>> carvers =
                game.registry(Registries.CONFIGURED_CARVER);
        growth.caves().entrySet().stream()
                .filter(Map.Entry::getValue)
                .forEach(cave ->
                        carvers.getHolder(ResourceLocation.parse(cave.getKey()))
                                .ifPresentOrElse(
                                        holder ->
                                                builder.addCarver(
                                                        GenerationStep.Carving.AIR, holder),
                                        () ->
                                                missing.accept(
                                                        "growth.caves: there is no carver "
                                                                + cave.getKey())));
        return builder.build();
    }

    private MobSpawnSettings life(Life life) {
        MobSpawnSettings.Builder builder =
                new MobSpawnSettings.Builder().creatureGenerationProbability(life.animals());
        life.mobs()
                .forEach((id, mob) -> {
                    Optional<EntityType<?>> type =
                            BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(id));
                    if (type.isEmpty()) {
                        missing.accept("life.mobs: there is no mob " + id);
                    } else if (type.get().getCategory() == MobCategory.MISC) {
                        // The game would send pigs instead.
                        missing.accept("life.mobs: " + id + " never appears by itself");
                    } else if (mob.weight() > 0) {
                        builder.addSpawn(
                                type.get().getCategory(),
                                new MobSpawnSettings.SpawnerData(
                                        type.get(),
                                        mob.weight(),
                                        mob.group().min(),
                                        mob.group().max()));
                        mob.cost()
                                .ifPresent(cost ->
                                        builder.addMobCharge(
                                                type.get(), cost.charge(), cost.budget()));
                    }
                });
        return builder.build();
    }

    private BiomeSpecialEffects effects(Mood mood) {
        Mood.Colors colors = mood.colors();
        BiomeSpecialEffects.Builder builder =
                new BiomeSpecialEffects.Builder()
                        .skyColor(colors.sky().orElseGet(() -> sky(mood.weather().temperature())))
                        .fogColor(colors.fog())
                        .waterColor(colors.water())
                        .waterFogColor(colors.waterFog());
        colors.grass().ifPresent(builder::grassColorOverride);
        colors.leaves().ifPresent(builder::foliageColorOverride);
        mood.particles().flatMap(this::particles).ifPresent(builder::ambientParticle);

        Mood.Sounds sounds = mood.sounds();
        sounds.loop().flatMap(id -> sound("loop", id)).ifPresent(builder::ambientLoopSound);
        AmbientMoodSettings cave = AmbientMoodSettings.LEGACY_CAVE_SETTINGS;
        builder.ambientMoodSound(
                sounds.mood()
                        .flatMap(id -> sound("mood", id))
                        .map(sound ->
                                new AmbientMoodSettings(
                                        sound,
                                        cave.getTickDelay(),
                                        cave.getBlockSearchExtent(),
                                        cave.getSoundPositionOffset()))
                        .orElse(cave));
        sounds.extra()
                .ifPresent(extra ->
                        sound("extra", extra.sound())
                                .map(sound -> new AmbientAdditionsSettings(sound, extra.chance()))
                                .ifPresent(builder::ambientAdditionsSound));
        // As long between two pieces as everywhere in the game.
        sounds.music()
                .flatMap(id -> sound("music", id))
                .map(sound -> new Music(sound, 12_000, 24_000, false))
                .ifPresent(builder::backgroundMusic);
        return builder.build();
    }

    /** The warmer, the paler, as the game does it for its own biomes. */
    private static int sky(float temperature) {
        float warmth = Mth.clamp(temperature / 3, -1, 1);
        return Mth.hsvToRgb(0.62222224F - warmth * 0.05F, 0.5F + warmth * 0.1F, 1);
    }

    private Optional<AmbientParticleSettings> particles(JsonElement json) {
        JsonObject options = json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
        JsonElement chance = options.get("chance");
        if (chance == null
                || !chance.isJsonPrimitive()
                || !chance.getAsJsonPrimitive().isNumber()) {
            missing.accept("mood.particles: needs a type and a chance, such as 0.01");
            return Optional.empty();
        }
        return ParticleTypes.CODEC
                .parse(JsonOps.INSTANCE, options)
                .resultOrPartial(error -> missing.accept("mood.particles: " + error))
                .map(particle -> new AmbientParticleSettings(particle, chance.getAsFloat()));
    }

    private Optional<Holder<SoundEvent>> sound(String field, String id) {
        Optional<Holder<SoundEvent>> sound =
                BuiltInRegistries.SOUND_EVENT
                        .getHolder(ResourceLocation.parse(id))
                        .map(holder -> holder);
        if (sound.isEmpty()) {
            missing.accept("mood.sounds." + field + ": there is no sound " + id);
        }
        return sound;
    }
}
