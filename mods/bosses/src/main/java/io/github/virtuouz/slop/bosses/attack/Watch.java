package io.github.virtuouz.slop.bosses.attack;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;

/** What players did lately. Only kept for a boss whose file asks for it, and not saved. */
final class Watch {
    /** Between two looks. Eating, drinking and drawing a bow all take longer. */
    static final int LOOK_TICKS = 10;

    /** Health gained between two looks that no saturation gives. */
    private static final float SUDDEN = 4;

    private static final class Seen {
        float health = Float.MAX_VALUE;
        long healed = Long.MIN_VALUE;
        long shot = Long.MIN_VALUE;
    }

    private final Map<UUID, Seen> seen = new HashMap<>();

    void look(List<ServerPlayer> players, long now) {
        seen.keySet().removeIf(id -> players.stream().noneMatch(one -> one.getUUID().equals(id)));
        for (ServerPlayer player : players) {
            Seen one = of(player);
            if (player.getHealth() - one.health >= SUDDEN) {
                one.healed = now;
            }
            one.health = player.getHealth();
            if (player.isUsingItem()) {
                switch (player.getUseItem().getUseAnimation()) {
                    case EAT, DRINK -> one.healed = now;
                    case BOW, CROSSBOW, SPEAR -> one.shot = now;
                    default -> {}
                }
            }
        }
    }

    void hitBy(Projectile projectile) {
        if (projectile.getOwner() instanceof Player player) {
            of(player).shot = projectile.level().getGameTime();
        }
    }

    boolean healed(Player player, long since) {
        Seen one = seen.get(player.getUUID());
        return one != null && one.healed >= since;
    }

    boolean shot(Player player, long since) {
        Seen one = seen.get(player.getUUID());
        return one != null && one.shot >= since;
    }

    void clear() {
        seen.clear();
    }

    private Seen of(Player player) {
        return seen.computeIfAbsent(player.getUUID(), any -> new Seen());
    }
}
