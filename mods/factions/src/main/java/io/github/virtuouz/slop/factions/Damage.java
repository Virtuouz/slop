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

    private record Hit(long time, float lost, @Nullable UUID player, boolean mob) {}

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
                            by instanceof Mob || source.getDirectEntity() instanceof Mob));
        } finally {
            PERF.exit();
        }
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

    /** Return the player who earned credit, if this was a mob fight. */
    public static @Nullable UUID finish(Mob victim, DamageSource source) {
        Damage damage = victim.getAttached(HISTORY);
        if (damage == null && !(source.getEntity() instanceof Mob)) return null;
        if (Sides.boss(victim)) return null;
        if (damage == null) {
            damage = new Damage();
            victim.setAttached(HISTORY, damage);
        }
        damage.expire(victim.level().getGameTime());
        boolean fought = source.getEntity() instanceof Mob;
        double total = 0;
        Map<UUID, Double> players = new HashMap<>();
        for (Hit hit : damage.hits) {
            fought |= hit.mob();
            total += hit.lost();
            if (hit.player() != null) players.merge(hit.player(), (double) hit.lost(), Double::sum);
        }
        if (!fought) return null;
        var best = players.entrySet().stream().max(Map.Entry.comparingByValue());
        damage.denied =
                best.isEmpty()
                        || best.get().getValue() * 100
                                < total * SlopFactions.CONFIG.get().playerDamagePercent();
        return damage.denied ? null : best.orElseThrow().getKey();
    }

    static boolean allowsLoot(Mob victim) {
        Damage history = victim.getAttached(HISTORY);
        return history == null || !history.denied;
    }
}
