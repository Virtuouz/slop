package io.github.virtuouz.slop.core.impl.fortune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import org.jetbrains.annotations.Nullable;

/**
 * How a mob comes into the world, from its creation until it is there. Kept with the mob, because
 * those of a new chunk are saved and read once before they appear.
 */
public final class SpawnReasons {
    private static final AttachmentType<MobSpawnType> REASON =
            AttachmentRegistry.createPersistent(
                    ResourceLocation.fromNamespaceAndPath("slop_core", "spawn_reason"),
                    Codec.STRING.comapFlatMap(SpawnReasons::parse, MobSpawnType::name));

    private static final AttachmentType<Double> ORDINARY =
            AttachmentRegistry.create(
                    ResourceLocation.fromNamespaceAndPath("slop_core", "ordinary_share"));

    public static void ordinaryShare(Mob mob, double share) {
        mob.setAttached(ORDINARY, share);
    }

    public static double ordinaryShare(Mob mob) {
        return mob.getAttachedOrElse(ORDINARY, 1.0);
    }

    private SpawnReasons() {}

    public static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            if (entity instanceof Mob mob && mob.hasAttached(REASON)) {
                mob.removeAttached(REASON);
                mob.removeAttached(ORDINARY);
            }
        });
    }

    private static DataResult<MobSpawnType> parse(String name) {
        for (MobSpawnType reason : MobSpawnType.values()) {
            if (reason.name().equals(name)) {
                return DataResult.success(reason);
            }
        }
        return DataResult.error(() -> "No reason to spawn: " + name);
    }

    public static void set(Mob mob, MobSpawnType reason) {
        mob.setAttached(REASON, reason);
    }

    public static @Nullable MobSpawnType of(Mob mob) {
        return mob.getAttached(REASON);
    }
}
