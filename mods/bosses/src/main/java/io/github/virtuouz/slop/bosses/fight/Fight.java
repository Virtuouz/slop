package io.github.virtuouz.slop.bosses.fight;

import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.possession.Possessions;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Who takes part in a boss's fight, what grows with their number, and whom it turns to. All but the
 * recent damage is saved with the boss.
 */
public final class Fight {
    /** Whom a move can be aimed at. */
    public enum Pick {
        /** The boss's target. */
        MAIN,
        /** Whoever is farthest away. */
        FARTHEST,
        /** Someone other than the target, or the target if alone. */
        OTHER,
        /** Everyone. */
        ALL
    }

    // Of the recent damage, what is left after half a second.
    private static final float FADE = 0.9F;
    // How much more someone has to do than the target to take its place.
    private static final float TURN = 1.3F;

    // The health each took from it, 0 for one it has only noticed.
    private final Map<UUID, Float> dealt = new LinkedHashMap<>();
    // Whom it or its followers have hurt, and who has hurt a follower.
    private final Set<UUID> traded = new HashSet<>();
    private final Map<UUID, Float> recent = new HashMap<>();
    private long lastSeen;
    private double group = 1;

    /** Whether anybody is in the fight, there or not. */
    public boolean engaged() {
        return !dealt.isEmpty();
    }

    /** Everyone in the fight, there or not. */
    public Set<UUID> fighters() {
        return Set.copyOf(dealt.keySet());
    }

    public void join(UUID player, long now) {
        if (dealt.isEmpty()) {
            lastSeen = now;
        }
        dealt.putIfAbsent(player, 0F);
    }

    /** They were hurt by its side, or hurt one of its followers. */
    public void traded(UUID player, long now) {
        join(player, now);
        traded.add(player);
    }

    /** Those who took part: all but who it has only noticed. */
    public Set<UUID> participants() {
        Set<UUID> participants = new LinkedHashSet<>();
        dealt.forEach((id, amount) -> {
            if (amount > 0 || traded.contains(id)) {
                participants.add(id);
            }
        });
        return participants;
    }

    /** A player took this much health. */
    public void dealt(UUID player, float amount) {
        dealt.merge(player, amount, Float::sum);
        recent.merge(player, amount, Float::sum);
    }

    /** Those in the fight who are there: alive, in its level and within range. */
    public List<ServerPlayer> present(Mob boss, double range) {
        return present((ServerLevel) boss.level(), boss.position(), range);
    }

    /** The same around a place, while there is no boss. */
    public List<ServerPlayer> present(ServerLevel level, Vec3 at, double range) {
        List<ServerPlayer> present = new ArrayList<>();
        for (UUID id : dealt.keySet()) {
            ServerPlayer player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null
                    && player.level() == level
                    && player.isAlive()
                    && !player.isSpectator()
                    && player.distanceToSqr(at) <= range * range) {
                present.add(player);
            }
        }
        return present;
    }

    public void seen(long now) {
        lastSeen = now;
    }

    public long unseen(long now) {
        return now - lastSeen;
    }

    /** How many times its health counts for because of the group. It only grows during a fight. */
    public double group() {
        return group;
    }

    public void grow(Mob boss, double range, GroupRules rules) {
        long players =
                present(boss, range).stream()
                        .filter(player -> dealt.get(player.getUUID()) > 0)
                        .count();
        long extra = Math.clamp(players - 1, 0, rules.maxExtraPlayers());
        group = Math.max(group, 1 + rules.health(CombatSignals.isActive()) / 100 * extra);
    }

    /** A new life begins: it counts for those who are there now, by the rules of this boss. */
    public void recount(Mob boss, double range, GroupRules rules) {
        group = 1;
        grow(boss, range, rules);
    }

    /** It is over: nobody is in it any more. */
    public void clear() {
        dealt.clear();
        traded.clear();
        recent.clear();
        group = 1;
    }

    /**
     * The one to turn to: whoever it can see that did it the most damage lately, and among equals
     * the nearest. It keeps its target unless another did clearly more. Creative players are left
     * alone. Call twice a second.
     */
    @Nullable
    public ServerPlayer choose(Mob boss, double range, @Nullable LivingEntity current) {
        recent.replaceAll((id, amount) -> amount * FADE);
        recent.values().removeIf(amount -> amount < 0.05F);
        List<ServerPlayer> fighters = targets(boss, range);
        List<ServerPlayer> seen = fighters.stream().filter(boss::hasLineOfSight).toList();
        if (!seen.isEmpty()) {
            fighters = seen;
        }
        // Those who are down are left to bleed, as long as somebody stands.
        fighters = Downed.standingFirst(fighters);
        ServerPlayer best =
                fighters.stream()
                        .min(
                                Comparator.<ServerPlayer>comparingDouble(p -> -lately(p))
                                        .thenComparingDouble(boss::distanceToSqr))
                        .orElse(null);
        if (best != null
                && current instanceof ServerPlayer target
                && fighters.contains(target)
                && lately(best) <= lately(target) * TURN) {
            return target;
        }
        return best;
    }

    private float lately(ServerPlayer player) {
        return recent.getOrDefault(player.getUUID(), 0F);
    }

    private List<ServerPlayer> targets(Mob boss, double range) {
        return present(boss, range).stream()
                .filter(player -> !player.isCreative() && !Possessions.isPossessed(player))
                .filter(BossBlows::mayTarget)
                .toList();
    }

    /** Those a move is aimed at, out of the fighters there. */
    public List<ServerPlayer> picks(Mob boss, double range, Pick pick) {
        List<ServerPlayer> fighters = targets(boss, range);
        LivingEntity main = boss.getTarget();
        List<ServerPlayer> others =
                Downed.standingFirst(fighters.stream().filter(player -> player != main).toList());
        List<ServerPlayer> mains = fighters.stream().filter(player -> player == main).toList();
        return switch (pick) {
            case MAIN -> mains;
            case FARTHEST ->
                    Downed.standingFirst(fighters).stream()
                            .max(Comparator.comparingDouble(boss::distanceToSqr))
                            .stream()
                            .toList();
            case OTHER ->
                    others.isEmpty()
                            ? mains
                            : List.of(others.get(boss.getRandom().nextInt(others.size())));
            case ALL -> fighters;
        };
    }

    public void save(CompoundTag tag) {
        ListTag players = new ListTag();
        dealt.forEach((id, amount) -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("player", id);
            entry.putFloat("dealt", amount);
            entry.putBoolean("traded", traded.contains(id));
            players.add(entry);
        });
        tag.put("fighters", players);
        tag.putLong("last_seen", lastSeen);
        tag.putDouble("group", group);
    }

    public void load(CompoundTag tag) {
        clear();
        for (Tag each : tag.getList("fighters", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) each;
            dealt.put(entry.getUUID("player"), entry.getFloat("dealt"));
            if (entry.getBoolean("traded")) {
                traded.add(entry.getUUID("player"));
            }
        }
        lastSeen = tag.getLong("last_seen");
        group = Math.max(1, tag.getDouble("group"));
    }
}
