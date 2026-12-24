package io.github.virtuouz.slop.mobaffixes.behavior;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

/**
 * Entities that only last as long as something a mob does. The mark on them is saved, so one that
 * comes back with the world, after a crash or an unload, is removed.
 */
final class Temporary {
    private static final AttachmentType<Boolean> MARK =
            AttachmentRegistry.createPersistent(SlopMobAffixes.id("temporary"), Codec.BOOL);
    private static final AttachmentType<List<Entity>> OWNED =
            AttachmentRegistry.create(SlopMobAffixes.id("temporaries"));

    // Removed at the end of the tick: not while the game is loading or unloading entities.
    private static final List<Entity> LEFT = new ArrayList<>();

    private Temporary() {}

    static void register() {
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) -> {
            // A new one gets its mark after this, so only saved ones have it here.
            if (entity.hasAttached(MARK)) {
                LEFT.add(entity);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            LEFT.forEach(Entity::discard);
            LEFT.clear();
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LEFT.clear());
    }

    static void add(ServerLevel level, Mob owner, Entity entity) {
        level.addFreshEntity(entity);
        entity.setAttached(MARK, true);
        owner.getAttachedOrCreate(OWNED, ArrayList::new).add(entity);
    }

    static void discardAll(Mob owner) {
        List<Entity> owned = owner.removeAttached(OWNED);
        if (owned != null) {
            LEFT.addAll(owned);
        }
    }
}
