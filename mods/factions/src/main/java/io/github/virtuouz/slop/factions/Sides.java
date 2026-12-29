package io.github.virtuouz.slop.factions;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.Called;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.core.api.mob.Occupations;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalEntityTypeTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.monster.EnderMan;
import org.jetbrains.annotations.Nullable;
import org.slf4j.LoggerFactory;

/** Resolve tags at use time. During data reload they can still have their old values. */
final class Sides extends SimpleJsonResourceReloadListener
        implements IdentifiableResourceReloadListener {
    private static volatile Sides current = new Sides();
    private final Map<ResourceLocation, Side> sides = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> types = new HashMap<>();
    private final Map<ResourceLocation, ResourceLocation> occupations = new HashMap<>();
    private final Map<TagKey<EntityType<?>>, ResourceLocation> tags = new LinkedHashMap<>();

    Sides() {
        super(new Gson(), "slop_faction");
    }

    @Override
    public ResourceLocation getFabricId() {
        return SlopFactions.id("files");
    }

    @Override
    protected void apply(
            Map<ResourceLocation, JsonElement> files,
            ResourceManager manager,
            ProfilerFiller profiler) {
        Sides read = new Sides();
        new TreeMap<>(files)
                .forEach((id, json) -> {
                    var result = Side.CODEC.parse(JsonOps.INSTANCE, json);
                    result.error()
                            .ifPresent(error ->
                                    LoggerFactory.getLogger(SlopFactions.MOD_ID)
                                            .error("Skipping faction {}: {}", id, error.message()));
                    result.result().ifPresent(side -> read.add(id, side));
                });
        current = read;
    }

    private void add(ResourceLocation id, Side side) {
        sides.put(id, side);
        side.occupations().forEach(job -> occupations.putIfAbsent(job, id));
        for (var entry : side.mobs()) {
            if (entry.tag())
                tags.putIfAbsent(TagKey.create(Registries.ENTITY_TYPE, entry.id()), id);
            else types.putIfAbsent(entry.id(), id);
        }
    }

    static boolean boss(Mob mob) {
        return mob.getType() == EntityType.WITHER
                || mob.getType() == EntityType.ENDER_DRAGON
                || mob.getType().is(ConventionalEntityTypeTags.BOSSES)
                || Called.is(mob)
                || Effects.isBoss(mob);
    }

    static @Nullable ResourceLocation of(Mob mob) {
        if (mob instanceof EnderMan
                || mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null
                || mob instanceof TraceableEntity called && called.getOwner() != null
                || boss(mob)) return null;
        Sides data = current;
        if (Mobs.hasTier(mob)) {
            if (!Mobs.hasOrdinaryTier(mob)) return null;
        } else {
            if (mob.hasCustomName()) return null;
            if (!data.occupations.isEmpty()) {
                ResourceLocation job = Occupations.of(mob).map(data.occupations::get).orElse(null);
                if (job != null) return job;
            }
        }
        ResourceLocation exact = data.types.get(EntityType.getKey(mob.getType()));
        if (exact != null) return exact;
        for (var entry : data.tags.entrySet()) {
            if (mob.getType().is(entry.getKey())) return entry.getValue();
        }
        return null;
    }

    static boolean enemies(ResourceLocation side, @Nullable ResourceLocation other) {
        return other != null && !side.equals(other) && current.sides.get(side).hostileTo(other);
    }
}
