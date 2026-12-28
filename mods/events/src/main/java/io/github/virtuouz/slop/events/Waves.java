package io.github.virtuouz.slop.events;

import com.google.gson.JsonObject;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.fortune.Fortune;
import io.github.virtuouz.slop.core.api.gate.Gates;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The roster, including requests still looking for a place. Never save creatures in chunks. */
final class Waves {
    private static final int HIDDEN = 20;
    private static final int EDGE = 40;
    private static final int LIMIT = 64;
    private static final int COLUMNS = 4;
    // After a restart, for the chunks around the players to load.
    private static final int SETTLE = 200;

    static void register() {
        EventActions.offerMob(EntityType.SPIDER);
        EventActions.offerMob(EntityType.CAVE_SPIDER);
        EventActions.offerMob(EntityType.ENDERMITE);
        EventActions.register(SlopEvents.id("wave"), Waves::read);
        EventActions.register(SlopEvents.id("swarm"), Swarm::read);
    }

    private static final class Entry {
        final EntityType<? extends Mob> type;
        final int wave;
        Swarm swarm;
        @Nullable ResourceLocation leader;
        Swarm.Progress progress;
        boolean placed;
        int tries;
        float health;
        Mob mob;
        BlockPos edge;
        double separation;

        Entry(EntityType<? extends Mob> type, int wave) {
            this.type = type;
            this.wave = wave;
        }

        void recall() {
            if (swarm != null) swarm.breach.forget(mob);
            health = mob.getHealth();
            if (!mob.isRemoved()) mob.discard();
            mob = null;
            tries = 0;
            edge = null;
            separation = 0;
        }
    }

    private final EventRun run;
    private final Map<Integer, Swarm> swarms = new HashMap<>();
    private final List<Entry> roster = new ArrayList<>();
    // Bodies finish their vanilla animation unless cleanup has to happen first.
    private final List<Mob> dying = new ArrayList<>();
    private final ServerLevel level;
    private final UUID owner;
    private final BlockPos origin;
    private final int radius;
    private int sequence;
    private int settling;
    private @Nullable String failure;

    Waves(EventRun run) {
        this.run = run;
        level = run.level;
        owner = run.run;
        origin = run.origin;
        radius = run.event.radius();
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

    void request(
            EntityType<? extends Mob> type,
            int count,
            @Nullable Swarm swarm,
            @Nullable ResourceLocation leader) {
        if (swarm == null && EventActions.mob(EntityType.getKey(type)) != type)
            throw new IllegalArgumentException("Unsafe mob " + EntityType.getKey(type));
        int wave = ++sequence;
        if (count > 0 && roster.size() >= SlopEvents.CONFIG.get().maxMobs())
            failure = "The mob limit left no room for a wave of " + EntityType.getKey(type) + ".";
        for (int i = 0; i < count && roster.size() < SlopEvents.CONFIG.get().maxMobs(); i++) {
            var entry = new Entry(type, wave);
            entry.swarm = swarm;
            if (i == 0) entry.leader = leader;
            roster.add(entry);
        }
        if (swarm != null) swarms.put(wave, swarm);
    }

    boolean clear() {
        return roster.isEmpty();
    }

    @Nullable
    String failure() {
        if (failure != null) return failure;
        for (var entry : roster)
            if (!entry.placed)
                return "Time ran out before the wave of "
                        + EntityType.getKey(entry.type)
                        + " appeared.";
        return null;
    }

    private void reconcile() {
        dying.removeIf(Mob::isRemoved);
        roster.removeIf(entry -> {
            var mob = entry.mob;
            if (mob == null) return false;
            if (mob.isDeadOrDying()) {
                if (entry.swarm != null) entry.swarm.breach.forget(mob);
                if (!mob.isRemoved()) dying.add(mob);
                return true;
            }
            if (mob.isRemoved() || mob.distanceToSqr(origin.getCenter()) > radius * radius)
                entry.recall();
            return false;
        });
    }

    boolean tick() {
        reconcile();
        while (roster.size() > SlopEvents.CONFIG.get().maxMobs()) {
            var last = roster.removeLast();
            if (last.mob != null) last.recall();
            if (!last.placed && roster.stream().noneMatch(e -> e.wave == last.wave))
                failure = "The new mob limit removed an entire wave.";
        }
        swarms.entrySet()
                .removeIf(wave -> {
                    if (roster.stream().anyMatch(e -> e.swarm == wave.getValue())) return false;
                    wave.getValue().pause();
                    return true;
                });
        swarms.values().forEach(Swarm::tick);
        if (settling > 0) settling--;
        for (var entry : roster)
            if (entry.mob != null && entry.swarm != null)
                entry.swarm.direct(entry.mob, entry.progress);
        for (var iterator = roster.iterator(); iterator.hasNext(); ) {
            var entry = iterator.next();
            if (entry.mob != null || entry.swarm != null && !entry.swarm.ready()) continue;
            boolean allowed = Gates.check(level.getServer(), Gates.spawnGate(entry.type)).open();
            if (!allowed) entry.tries = LIMIT;
            for (int i = 0; i < COLUMNS && entry.tries < LIMIT; i++) {
                var site = search(entry);
                if (site != null && spawn(entry, site)) {
                    for (var other : roster) if (other.wave == entry.wave) other.placed = true;
                    break;
                }
            }
            // Nothing can appear in a chunk that is still loading, so that isn't held against it.
            if (allowed && entry.tries >= LIMIT && settling > 0 && !settled())
                entry.tries = LIMIT - COLUMNS;
            if (entry.mob == null && entry.tries >= LIMIT) {
                // Never silently count an absent survivor or a whole missing wave as beaten.
                iterator.remove();
                if (entry.leader != null
                        || entry.health > 0
                        || !entry.placed
                                && (entry.swarm != null
                                        || roster.stream().noneMatch(e -> e.wave == entry.wave))) {
                    var what = entry.health > 0 ? "a surviving " : "the wave of ";
                    failure =
                            allowed && entry.swarm != null
                                    ? "The swarm found no hidden approach on dry surface ground near your height."
                                    : (allowed ? "No safe site for " : "The spawn gate blocked ")
                                            + what
                                            + EntityType.getKey(entry.type)
                                            + ".";
                }
            }
            break;
        }
        return failure == null;
    }

    /** Whether entities tick everywhere that attackers may appear. */
    private boolean settled() {
        int reach = Math.min(radius - 1, 24);
        return ChunkPos.rangeClosed(
                        new ChunkPos(origin.offset(-reach, 0, -reach)),
                        new ChunkPos(origin.offset(reach, 0, reach)))
                .allMatch(chunk -> level.isPositionEntityTicking(chunk.getWorldPosition()));
    }

    private BlockPos search(Entry entry) {
        int attempt = entry.tries++;
        if (entry.swarm != null) return entry.swarm.site(entry.type, attempt);
        boolean edge = radius <= 24 && attempt >= EDGE;
        double angle =
                edge
                        ? (attempt - EDGE) * 2 * Math.PI / (LIMIT - EDGE)
                        : level.random.nextDouble() * 2 * Math.PI;
        double distance =
                edge ? radius - 0.6 : 6 + level.random.nextDouble() * (Math.min(radius, 32) - 7);
        var column =
                origin.offset(
                        (int) Math.round(Math.cos(angle) * distance),
                        0,
                        (int) Math.round(Math.sin(angle) * distance));
        if (level.getChunkSource().getChunkNow(column.getX() >> 4, column.getZ() >> 4) != null) {
            for (int y = 4; y >= -4; y--) {
                var pos = column.above(y);
                if (!level.getBlockState(pos).isAir() || level.getBlockState(pos.below()).isAir())
                    continue;
                var feet = Vec3.atBottomCenterOf(pos);
                if (feet.distanceToSqr(origin.getCenter()) > radius * radius) continue;
                var box = entry.type.getDimensions().makeBoundingBox(feet);
                if (!SpawnSites.clear(level, pos, box, entry.type)) continue;
                if (SpawnSites.covered(level, box)
                        || attempt >= HIDDEN && SpawnSites.distant(level, feet)) return pos;
                if (edge) {
                    double separation = SpawnSites.nearest(level, feet);
                    if (separation > entry.separation) {
                        entry.separation = separation;
                        entry.edge = pos;
                    }
                }
            }
        }
        return entry.tries == LIMIT ? entry.edge : null;
    }

    private boolean spawn(Entry entry, BlockPos pos) {
        // finalizeSpawn can create an unowned rider.
        Mob mob = entry.type.create(level);
        if (mob == null) return false;
        var feet = Vec3.atBottomCenterOf(pos);
        mob.moveTo(feet.x, feet.y, feet.z, 0, 0);
        // Recheck the actual dimensions and any edge site chosen on a previous tick.
        if (!SpawnSites.clear(level, pos, mob.getBoundingBox(), entry.type, entry.swarm != null))
            return false;
        if (entry.swarm != null) {
            entry.progress = new Swarm.Progress();
            Swarm.prepare(mob);
        }
        if (entry.leader != null) {
            if (!EventActions.promote(entry.leader, mob)) {
                mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(mob.getMaxHealth() * 2);
                mob.setHealth(mob.getMaxHealth());
                mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                mob.setDropChance(EquipmentSlot.HEAD, 0);
            }
            if (!SpawnSites.clear(level, pos, mob.getBoundingBox(), entry.type, true)) return false;
        }
        mob.setPersistenceRequired();
        mob.setCanPickUpLoot(false);
        if (entry.health > 0) mob.setHealth(entry.health);
        ((EventMob) mob).slopEvents$own(owner);
        // Otherwise nobody can tell it was no mob of a farm. Fortune's odds leave it as before.
        Fortune.spawnedBy(mob, MobSpawnType.TRIGGERED);
        if (!level.addFreshEntity(mob)) return false;
        entry.mob = mob;
        return true;
    }

    boolean breaking() {
        for (var swarm : swarms.values()) if (swarm.breach.busy()) return true;
        return false;
    }

    void pause() {
        swarms.values().forEach(Swarm::pause);
    }

    void release() {
        pause();
        reconcile();
        dying.forEach(Mob::discard);
        dying.clear();
        for (var entry : roster) if (entry.mob != null) entry.recall();
    }

    ListTag save() {
        var list = new ListTag();
        for (var entry : roster) {
            if (entry.mob != null && entry.mob.isDeadOrDying()) continue;
            var tag = new CompoundTag();
            tag.putString("type", EntityType.getKey(entry.type).toString());
            tag.putFloat("health", entry.mob == null ? entry.health : entry.mob.getHealth());
            tag.putInt("tries", entry.mob == null ? Math.min(EDGE, entry.tries) : 0);
            tag.putInt("wave", entry.wave);
            tag.putBoolean("placed", entry.placed);
            if (entry.leader != null) tag.putString("leader", entry.leader.toString());
            if (entry.swarm != null) entry.swarm.save(tag);
            list.add(tag);
        }
        return list;
    }

    void load(ListTag list) {
        settling = SETTLE;
        for (int i = 0; i < list.size() && roster.size() < SlopEvents.CONFIG.get().maxMobs(); i++) {
            var tag = list.getCompound(i);
            var id = ResourceLocation.parse(tag.getString("type"));
            boolean siege = tag.contains("breakTicks");
            var entry =
                    new Entry(siege ? Swarm.type(id) : EventActions.mob(id), tag.getInt("wave"));
            if (siege) {
                if (tag.contains("leader"))
                    entry.leader = ResourceLocation.parse(tag.getString("leader"));
                entry.swarm =
                        swarms.computeIfAbsent(
                                entry.wave,
                                w ->
                                        new Swarm(
                                                run,
                                                entry.type,
                                                Math.clamp(tag.getInt("blocks"), 0, 8),
                                                Math.clamp(tag.getInt("breakTicks"), 60, 1200)));
            }
            sequence = Math.max(sequence, entry.wave);
            entry.health = tag.getFloat("health");
            entry.placed = tag.getBoolean("placed") || entry.health > 0;
            entry.tries = tag.getInt("tries");
            roster.add(entry);
        }
    }
}
