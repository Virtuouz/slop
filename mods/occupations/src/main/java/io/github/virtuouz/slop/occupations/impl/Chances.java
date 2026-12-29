package io.github.virtuouz.slop.occupations.impl;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import java.util.Map;
import java.util.Optional;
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

    private Chances() {}

    /** Called once for every mob, when it enters the world for the first time. */
    public static void onFirstSpawn(ServerLevel level, Mob mob) {
        Optional<MobSpawnType> reason = Mobs.spawnReason(mob);
        // Somebody chose a named one, or gave it an occupation already.
        if (reason.isEmpty()
                || !SlopOccupations.CONFIG.get().enabled()
                || mob.hasCustomName()
                || Occupied.of(mob).isPresent()) {
            return;
        }
        SimpleWeightedRandomList<ResourceLocation> suitable = suitable(mob);
        if (suitable.isEmpty()
                || !Occupied.mayHaveOne(mob)
                || !happens(level, mob, reason.get(), mob.getRandom())) {
            return;
        }
        suitable.getRandomValue(mob.getRandom()).ifPresent(id -> Occupied.give(mob, id));
    }

    private static SimpleWeightedRandomList<ResourceLocation> suitable(Mob mob) {
        SimpleWeightedRandomList.Builder<ResourceLocation> list =
                SimpleWeightedRandomList.builder();
        for (Map.Entry<ResourceLocation, Occupation> entry : OccupationFiles.all().entrySet()) {
            Occupation occupation = entry.getValue();
            if (occupation.weight() > 0 && occupation.suits(mob)) {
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
            case NATURAL -> {
                double wild = config.alonePercent();
                double left = Mobs.ordinaryShare(mob);
                // The minimum counts all suitable mobs. Only those without a tier roll here.
                if (wild > 0 && left > 0 && left < 1) {
                    wild = Math.max(wild, config.wildMinimumPercent() / left);
                }
                boolean outside = roll < wild;
                boolean inside = roll < config.placePercent();
                if (outside == inside) {
                    yield outside;
                }
                yield inPlace(level, mob) ? inside : outside;
            }
            case STRUCTURE -> roll < config.placePercent();
            case PATROL -> roll < config.patrolPercent();
            case EVENT -> roll < config.raidPercent();
            default -> false;
        };
    }

    private static boolean inPlace(ServerLevel level, Mob mob) {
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
