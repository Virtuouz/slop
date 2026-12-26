package io.github.virtuouz.slop.titles.client;

import io.github.virtuouz.slop.titles.impl.Kinds;
import io.github.virtuouz.slop.titles.impl.Stay;
import io.github.virtuouz.slop.titles.impl.data.Names;
import io.github.virtuouz.slop.titles.impl.data.Of;
import io.github.virtuouz.slop.titles.impl.data.Trigger;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;

/** Notices biomes, dimensions and creatures nearby, with nothing from the server. */
final class Watcher {
    private static final int LOOK_EVERY = 5;
    private static final int MOBS_EVERY = 10;

    private static Stay<ResourceLocation> biome = new Stay<>();
    @Nullable private static ResourceLocation dimension;
    private static Set<ResourceLocation> near = new HashSet<>();

    private Watcher() {}

    static void reset() {
        biome = new Stay<>();
        dimension = null;
        near = new HashSet<>();
    }

    static void tick(Minecraft client) {
        LocalPlayer player = client.player;
        ClientLevel level = client.level;
        if (player == null || level == null || !player.isAlive()) {
            return;
        }
        long now = Cards.now();
        if (now % LOOK_EVERY == 0) {
            dimension(level);
            biome(player, level, now);
        }
        if (now % MOBS_EVERY == 0) {
            mobs(player, level);
        }
    }

    private static void dimension(ClientLevel level) {
        ResourceLocation here = level.dimension().location();
        if (here.equals(dimension)) {
            return;
        }
        // The one a player joins in is nothing new.
        if (dimension != null) {
            Cards.withdraw(Kinds.BIOME);
            Cards.moment(Kinds.DIMENSION, here, Names.of("dimension", here), tag -> false);
        }
        dimension = here;
        biome = new Stay<>();
    }

    private static void biome(LocalPlayer player, ClientLevel level, long now) {
        if (!level.isLoaded(player.blockPosition())) {
            return;
        }
        Holder<Biome> holder = level.getBiome(player.blockPosition());
        ResourceLocation here = holder.unwrapKey().map(key -> key.location()).orElse(null);
        if (here == null) {
            return;
        }
        Predicate<ResourceLocation> hasTag = tag -> holder.is(TagKey.create(Registries.BIOME, tag));
        long needed =
                Trigger.select(Library.triggers(), Kinds.BIOME, here, hasTag)
                        .map(found -> Math.round(found.getValue().staySeconds() * 20))
                        .orElse(0L);
        if (biome.update(here, now, needed)) {
            Cards.moment(Kinds.BIOME, here, Names.of("biome", here), hasTag);
        }
    }

    private static void mobs(LocalPlayer player, ClientLevel level) {
        List<Trigger> wanted =
                Library.triggers().values().stream()
                        .filter(trigger -> trigger.on().equals(Kinds.MOB))
                        .toList();
        if (wanted.isEmpty()) {
            return;
        }
        double widest = wanted.stream().mapToDouble(Trigger::range).max().orElse(0);
        Set<ResourceLocation> found = new HashSet<>();
        for (Entity mob :
                level.getEntities(
                        player,
                        player.getBoundingBox().inflate(widest),
                        entity -> entity instanceof LivingEntity && entity.isAlive())) {
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
            Predicate<ResourceLocation> hasTag = tagsOf(mob.getType());
            // Known ones are looked for a little farther, so that one at the edge isn't new again.
            double more = near.contains(id) ? 8 : 0;
            boolean fits =
                    wanted.stream()
                            .anyMatch(trigger ->
                                    trigger.of().match(id, hasTag) > Of.NO
                                            && player.distanceTo(mob) <= trigger.range() + more);
            // A card must not give away what is behind a wall or invisible.
            if (fits
                    && !found.contains(id)
                    && (near.contains(id)
                            || !mob.isInvisibleTo(player) && player.hasLineOfSight(mob))) {
                found.add(id);
                if (!near.contains(id)) {
                    Cards.moment(Kinds.MOB, id, mob.getType().getDescription(), hasTag);
                }
            }
        }
        near = found;
    }

    private static Predicate<ResourceLocation> tagsOf(EntityType<?> type) {
        return tag -> type.is(TagKey.create(Registries.ENTITY_TYPE, tag));
    }
}
