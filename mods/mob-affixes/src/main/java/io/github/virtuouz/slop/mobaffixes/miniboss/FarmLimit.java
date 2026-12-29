package io.github.virtuouz.slop.mobaffixes.miniboss;

import io.github.virtuouz.slop.core.api.mob.Mobs;
import io.github.virtuouz.slop.mobaffixes.SlopMobAffixes;
import io.github.virtuouz.slop.mobaffixes.config.FarmRules;
import io.github.virtuouz.slop.mobaffixes.mob.AffixedMobs;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Whether a kill still earns a tier's rewards: after many at one spot in a short time it less and
 * less does. Each player's kills are remembered until the server stops and never saved, as they
 * count for a few minutes only.
 */
final class FarmLimit {
    private record Kill(ResourceKey<Level> level, Vec3 at, int tick) {}

    private static final Map<UUID, Deque<Kill>> KILLS = new HashMap<>();
    // A farm needs no more than this to be told apart, and memory stays small.
    private static final int MOST = 1000;

    /** The answer for a mob that is dying, so that asking twice doesn't count it twice. */
    private static final AttachmentType<Boolean> ANSWER =
            AttachmentRegistry.create(SlopMobAffixes.id("earns_loot"));

    private FarmLimit() {}

    static void register() {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> KILLS.clear());
        Mobs.provideFarmLimit(FarmLimit::earns);
    }

    /**
     * Counts this kill of an ordinary mob, and says whether it earns. Mobs without a tier count
     * too, as a farm kills far more of them.
     */
    static boolean earns(Player killer, Mob mob) {
        Boolean answer = mob.getAttached(ANSWER);
        if (answer == null) {
            answer = count(killer, mob);
            if (mob.isDeadOrDying()) {
                mob.setAttached(ANSWER, answer);
            }
        }
        return answer;
    }

    private static boolean count(Player killer, Mob mob) {
        FarmRules rules = SlopMobAffixes.CONFIG.get().farmLimit();
        if (!rules.enabled() || AffixedMobs.alwaysEarns(mob) || !AffixedMobs.isEligible(mob)) {
            return true;
        }
        int now = mob.getServer().getTickCount();
        double lasts = rules.minutes() * 60 * 20;
        Deque<Kill> kills = KILLS.computeIfAbsent(killer.getUUID(), id -> new ArrayDeque<>());
        while (!kills.isEmpty() && now - kills.peekFirst().tick() >= lasts) {
            kills.removeFirst();
        }
        ResourceKey<Level> level = mob.level().dimension();
        Vec3 at = mob.position();
        double near = rules.radius() * rules.radius();
        int before = 0;
        for (Kill kill : kills) {
            if (kill.level() == level && kill.at().distanceToSqr(at) <= near) {
                before++;
            }
        }
        kills.addLast(new Kill(level, at, now));
        if (kills.size() > Math.max(MOST, rules.freeKills() + rules.fadingKills())) {
            kills.removeFirst();
        }
        double chance = rules.chance(before);
        // No luck is drawn for the usual kill, so it stays what it was.
        return chance >= 1 || mob.getRandom().nextDouble() < chance;
    }
}
