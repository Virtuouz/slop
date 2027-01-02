package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.data.ShieldPartner;
import io.github.virtuouz.slop.combat.impl.move.hit.Strike;
import io.github.virtuouz.slop.combat.impl.net.KnightCue;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/** Earned on contact. Later changes of movement keys do not steer a cut. */
final class ShieldCounter {
    private final long caught;
    private final StepWay way;
    private final float yaw;
    private final ItemStack weapon;
    private final ItemStack shield;
    private final ShieldPartner.Blow blow;
    private final Mob fixed;
    private boolean committed;
    private int struck;
    private long next;

    ShieldCounter(ServerPlayer player, StepWay way) {
        this(player, way, null);
    }

    ShieldCounter(ServerPlayer player, StepWay way, Mob fixed) {
        this.fixed = fixed;
        this.way = way;
        caught = player.server.getTickCount();
        yaw =
                player.getYRot()
                        + switch (way) {
                            case LEFT -> -90;
                            case RIGHT -> 90;
                            case BACK -> 180;
                            default -> 0;
                        };
        weapon = player.getMainHandItem();
        shield = player.getOffhandItem();
        blow = ShieldRules.partner(player).orElseThrow().counter().by(way);
    }

    static boolean within(long elapsed) {
        return elapsed >= 0 && elapsed < ShieldRules.ticks(15);
    }

    boolean ready() {
        return !committed;
    }

    boolean valid(ServerPlayer player) {
        return player.getMainHandItem() == weapon
                && player.getOffhandItem() == shield
                && ShieldRules.braced(player)
                && (committed || within(player.server.getTickCount() - caught));
    }

    void begin(ServerPlayer player) {
        committed = true;
        var clip = "Counter-" + KnightCue.direction(player, way);
        next = player.server.getTickCount() + KnightClock.delay(clip, 0);
        KnightCue.play(player, clip, 0);
    }

    boolean hit(ServerPlayer player) {
        long now = player.server.getTickCount();
        if (now < next) return true;
        KnightClock.mark(player, "Counter-" + KnightCue.direction(player, way));
        ++struck;
        next = now + ShieldRules.ticks(blow.interval());
        player.swing(InteractionHand.MAIN_HAND, true);
        var targets = ShieldAttack.targets(player, blow.reach(), blow.angle(), yaw);
        targets.sort(Comparator.comparingDouble(mob -> mob.distanceToSqr(player)));
        float damage = (float) (player.getAttributeValue(Attributes.ATTACK_DAMAGE) * blow.damage());
        boolean worn = false;
        for (Mob mob : targets) {
            // An anchored attacker cannot enter Open. Pay its perfect guard bonus
            // on the earned reply only, and only against the attacker itself.
            float dealt =
                    mob == fixed && !StaggerBars.open(mob)
                            ? (float)
                                    (damage
                                            * 1.17
                                            * ShieldRules.partner(player)
                                                    .orElseThrow()
                                                    .punish()
                                                    .damage())
                            : damage;
            if (Strike.unprotected(
                    mob, () -> mob.hurt(player.damageSources().playerAttack(player), dealt))) {
                Stagger.add(mob, player, blow.stagger());
                if (!worn && weapon.hurtEnemy(mob, player)) {
                    weapon.postHurtEnemy(mob, player);
                    worn = true;
                }
            }
            if (way == StepWay.NONE || way == StepWay.FORWARD || weapon.isEmpty()) break;
        }
        return struck < blow.count();
    }
}
