package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.SimpleWeightedRandomList;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;

/** Which new mobs get an occupation without anybody giving it to them. */
public final class Chances {
    /** Structures where mobs are at home and more of them have an occupation. */
    private static final TagKey<Structure> MANNED =
            TagKey.create(Registries.STRUCTURE, SlopOccupations.id("manned"));

    static final AttachmentType<Boolean> DECIDED =
            AttachmentRegistry.create(SlopOccupations.id("decided"));

    private Chances() {}

    /** Called once for every mob, when it enters the world for the first time. */
    public static void onFirstSpawn(ServerLevel level, Mob mob) {
        Optional<MobSpawnType> reason = Mobs.spawnReason(mob);
        // Somebody chose a named one, or gave it an occupation already.
        if (mob.removeAttached(DECIDED) != null
                || reason.isEmpty()
                || !SlopOccupations.CONFIG.get().enabled()
                || mob.hasCustomName()
                || Occupied.of(mob).isPresent()) {
            return;
        }
        if (!Occupied.mayHaveOne(mob) || !hasJobs(mob)) return;
        var group = Ranks.group(mob, reason.get());
        if (happens(level, mob, reason.get(), mob.getRandom())) {
            var jobs = group.jobs(mob);
            if (!jobs.isEmpty()) Occupied.give(mob, group.pick(jobs, mob));
        }
    }

    static boolean hasJobs(Mob mob) {
        return OccupationFiles.all().values().stream()
                .anyMatch(job -> job.weight() > 0 && job.suits(mob));
    }

    static SimpleWeightedRandomList<ResourceLocation> suitable(
            Mob mob, Set<ResourceLocation> taken) {
        SimpleWeightedRandomList.Builder<ResourceLocation> list =
                SimpleWeightedRandomList.builder();
        for (Map.Entry<ResourceLocation, Occupation> entry : OccupationFiles.all().entrySet()) {
            Occupation occupation = entry.getValue();
            if (occupation.weight() > 0
                    && occupation.suits(mob)
                    && !taken.contains(entry.getKey())
                    && SlopOccupations.CONFIG.get().spawns().allows(entry.getKey(), mob)) {
                list.add(entry.getKey(), occupation.weight());
            }
        }
        return list.build();
    }

    static boolean happens(ServerLevel level, Mob mob, MobSpawnType reason, RandomSource random) {
        OccupationConfig config = SlopOccupations.CONFIG.get();
        double roll = random.nextDouble() * 100;
        return switch (reason) {
            // Mobs of outposts spawn like any other. Looking for the place comes last, as it costs
            // the most. Those that come with a new chunk must not ask: it isn't there yet.
            case NATURAL ->
                    roll < config.alonePercent()
                            || roll < config.placePercent() && inPlace(level, mob);
            case STRUCTURE -> roll < config.placePercent();
            case PATROL -> roll < config.patrolPercent();
            case EVENT -> roll < config.raidPercent();
            default -> false;
        };
    }

    static boolean inPlace(ServerLevel level, Mob mob) {
        Registry<Structure> structures =
                level.registryAccess().registryOrThrow(Registries.STRUCTURE);
        // All of it, not only its walls: an outpost's pillagers stand around the tower.
        return level
                .structureManager()
                .startsForStructure(
                        new ChunkPos(mob.blockPosition()),
                        structure -> structures.wrapAsHolder(structure).is(MANNED))
                .stream()
                .anyMatch(start -> start.getBoundingBox().isInside(mob.blockPosition()));
    }
}
