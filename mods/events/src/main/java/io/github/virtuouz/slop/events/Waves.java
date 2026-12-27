package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** The roster, including requests still looking for a place. Never save creatures in chunks. */
final class Waves {
    static void register() {
        EventActions.offerMob(EntityType.SPIDER);
        EventActions.offerMob(EntityType.CAVE_SPIDER);
        EventActions.offerMob(EntityType.ENDERMITE);
        EventActions.register(SlopEvents.id("wave"), Waves::read);
    }

    private static final class Entry {
        final EntityType<? extends Mob> type;
        int tries;
        float health;
        Mob mob;

        Entry(EntityType<? extends Mob> type) {
            this.type = type;
        }
    }

    private final List<Entry> roster = new ArrayList<>();
    private final ServerLevel level;
    private final UUID owner;
    private final BlockPos origin;
    private final int radius;

    Waves(ServerLevel level, UUID owner, BlockPos origin, int radius) {
        this.level = level;
        this.owner = owner;
        this.origin = origin;
        this.radius = radius;
    }

    static Supplier<EventActions.Action> read(JsonObject json) {
        var f = new Fields(json, "mob", "count");
        var type = EventActions.mob(f.id("mob"));
        int count = f.number("count", 1, 128, 1);
        return () ->
                (context, resumed) -> {
                    if (!resumed) context.wave(type, count);
                };
    }

    void request(EntityType<? extends Mob> type, int count) {
        if (EventActions.mob(EntityType.getKey(type)) != type)
            throw new IllegalArgumentException("Unsafe mob " + EntityType.getKey(type));
        for (int i = 0; i < count && roster.size() < SlopEvents.CONFIG.get().maxMobs(); i++)
            roster.add(new Entry(type));
    }

    boolean clear() {
        return roster.isEmpty();
    }

    private void removeDead() {
        roster.removeIf(entry -> {
            if (entry.mob == null || entry.mob.isAlive()) return false;
            entry.mob.discard();
            return true;
        });
    }

    void tick() {
        removeDead();
        while (roster.size() > SlopEvents.CONFIG.get().maxMobs()) {
            var last = roster.removeLast();
            if (last.mob != null) last.mob.discard();
        }
        for (var iterator = roster.iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            if (entry.mob != null) continue;
            if (++entry.tries > 60) {
                iterator.remove();
                return;
            }
            attempt(entry);
            return;
        }
    }

    // At most one column each tick, even when no site is safe.
    private void attempt(Entry entry) {
        if (!Gates.check(level.getServer(), Gates.spawnGate(entry.type)).open()) return;
        double angle = level.random.nextDouble() * 2 * Math.PI;
        double distance = 6 + level.random.nextDouble() * (Math.min(radius, 32) - 7);
        var column =
                origin.offset(
                        (int) Math.round(Math.cos(angle) * distance),
                        0,
                        (int) Math.round(Math.sin(angle) * distance));
        if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) == null)
            return;
        for (int y = 4; y >= -4; y--) {
            var pos = column.above(y);
            if (!level.getBlockState(pos).isAir() || level.getBlockState(pos.below()).isAir())
                continue;
            var feet = Vec3.atBottomCenterOf(pos);
            var box = entry.type.getDimensions().makeBoundingBox(feet);
            if (!SpawnSites.fits(level, pos, box, entry.type)) continue;
            // finalizeSpawn can create an unowned rider.
            Mob mob = entry.type.create(level);
            if (mob == null) return;
            mob.moveTo(feet.x, feet.y, feet.z, 0, 0);
            if (!box.equals(mob.getBoundingBox())
                    && !SpawnSites.fits(level, pos, mob.getBoundingBox(), entry.type)) return;
            mob.setPersistenceRequired();
            mob.setCanPickUpLoot(false);
            if (entry.health > 0) mob.setHealth(entry.health);
            ((EventMob) mob).slopEvents$own(owner);
            entry.mob = mob;
            if (!level.addFreshEntity(mob)) entry.mob = null;
            return;
        }
    }

    void release() {
        removeDead();
        for (var entry : roster) {
            if (entry.mob != null) {
                entry.health = entry.mob.getHealth();
                entry.tries = 0;
                entry.mob.discard();
                entry.mob = null;
            }
        }
    }

    ListTag save() {
        var list = new ListTag();
        for (var entry : roster) {
            if (entry.mob != null && !entry.mob.isAlive()) continue;
            var tag = new CompoundTag();
            tag.putString("type", EntityType.getKey(entry.type).toString());
            tag.putFloat("health", entry.mob == null ? entry.health : entry.mob.getHealth());
            tag.putInt("tries", entry.mob == null ? entry.tries : 0);
            list.add(tag);
        }
        return list;
    }

    void load(ListTag list) {
        for (int i = 0; i < list.size() && roster.size() < SlopEvents.CONFIG.get().maxMobs(); i++) {
            var tag = list.getCompound(i);
            var entry = new Entry(EventActions.mob(ResourceLocation.parse(tag.getString("type"))));
            entry.health = tag.getFloat("health");
            entry.tries = tag.getInt("tries");
            roster.add(entry);
        }
    }
}
