package io.github.virtuouz.slop.factions;

import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** A rolling window on each victim. No references to attackers survive a hit. */
public final class Damage {
    private static final AttachmentType<Damage> HISTORY =
            AttachmentRegistry.create(SlopFactions.id("damage"));
    private static final Perf.Part PERF = Perf.part(SlopFactions.MOD_ID, "damage");

    private record Hit(long time, float lost, @Nullable UUID player, boolean enemies) {}

    private final ArrayDeque<Hit> hits = new ArrayDeque<>();
    private boolean denied;

    private Damage() {}

    public static void lost(Mob victim, DamageSource source, float amount) {
        if (amount <= 0 || !SlopFactions.CONFIG.get().enabled()) return;
        PERF.enter();
        try {
            Damage damage = victim.getAttached(HISTORY);
            if (damage == null) {
                damage = new Damage();
                victim.setAttached(HISTORY, damage);
            }
            long now = victim.level().getGameTime();
            damage.expire(now);
            Entity by = source.getEntity();
            UUID player = owner(by);
            if (player == null) player = owner(source.getDirectEntity());
            damage.hits.add(
                    new Hit(
                            now,
                            amount,
                            player,
                            player == null
                                    && enemies(
                                            victim, by != null ? by : source.getDirectEntity())));
        } finally {
            PERF.exit();
        }
    }

    /** Remember the relation now, before a name, occupation or data pack can change it. */
    private static boolean enemies(Mob victim, @Nullable Entity by) {
        if (!(by instanceof Mob attacker)) return false;
        var from = Sides.of(attacker);
        var to = Sides.of(victim);
        return from != null && to != null && (Sides.enemies(from, to) || Sides.enemies(to, from));
    }

    private static @Nullable UUID owner(@Nullable Entity entity) {
        // A projectile can itself belong to a pet. Stop on broken owner cycles.
        for (int depth = 0; entity != null && depth < 8; depth++) {
            if (entity instanceof Player) return entity.getUUID();
            if (entity instanceof OwnableEntity pet) return pet.getOwnerUUID();
            entity = entity instanceof TraceableEntity shot ? shot.getOwner() : null;
        }
        return null;
    }

    private void expire(long now) {
        long cutoff = now - 20L * SlopFactions.CONFIG.get().damageSeconds();
        while (!hits.isEmpty() && hits.getFirst().time() <= cutoff) hits.removeFirst();
    }

    /** Everyone contributes, but the largest contributor gets the game's loot credit. */
    public static @Nullable UUID finish(Mob victim) {
        Damage damage = victim.getAttached(HISTORY);
        if (damage == null) return null;
        damage.expire(victim.level().getGameTime());
        if (damage.hits.stream().noneMatch(Hit::enemies)) return null;
        double total = 0;
        double helped = 0;
        Map<UUID, Double> players = new HashMap<>();
        for (Hit hit : damage.hits) {
            total += hit.lost();
            if (hit.player() != null) {
                helped += hit.lost();
                players.merge(hit.player(), (double) hit.lost(), Double::sum);
            }
        }
        damage.denied = helped * 100 < total * SlopFactions.CONFIG.get().playerDamagePercent();
        if (damage.denied) return null;
        return players.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey();
    }

    static boolean allowsLoot(Mob victim) {
        Damage history = victim.getAttached(HISTORY);
        return history == null || !history.denied;
    }
}
