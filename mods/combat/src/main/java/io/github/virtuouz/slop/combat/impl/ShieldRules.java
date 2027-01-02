package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.data.ShieldPartner;
import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class ShieldRules {
    private ShieldRules() {}

    public static double tempo() {
        return CombatConfig.file == null ? .8 : CombatConfig.get().knightTempo();
    }

    public static int ticks(int drawing) {
        return (int) Math.ceil(drawing / tempo());
    }

    public static int ramTicks(double factor) {
        return (int) Math.ceil(KnightClock.at("Ram", 1) / KnightClock.rate(factor));
    }

    public static boolean braced(Player player) {
        return player.isBlocking()
                && player.getUseItem() == player.getOffhandItem()
                && equipped(player);
    }

    // Vanilla refreshes onGround from the downward collision during travel.
    public static Vec3 plant(Vec3 velocity) {
        return new Vec3(0, Math.min(-.01, velocity.y), 0);
    }

    public static float pace(float forward, float left) {
        return forward > 0 && left == 0 ? .60F : .45F;
    }

    public static boolean equipped(Player player) {
        return partner(player).isPresent();
    }

    public static Optional<ShieldPartner> partner(Player player) {
        var shield = player.getOffhandItem();
        var mark = shield.get(DataComponents.CUSTOM_DATA);
        if (mark == null || !mark.copyTag().getBoolean("slop_knight") || !Blocks.isShield(shield))
            return Optional.empty();
        var data = player.registryAccess();
        return Movesets.of(data, player.getMainHandItem())
                .filter(found -> !found.moveset().twoHanded())
                .flatMap(found ->
                        data.registry(CombatData.SHIELD_PARTNERS)
                                .flatMap(registry -> registry.getOptional(found.id())))
                .flatMap(Loaded::value);
    }

    static final class Opening {
        long until;
        long bashUntil;

        boolean start(long now, boolean bash) {
            if (bash) {
                boolean repeated = now < bashUntil;
                bashUntil = now + 80;
                if (repeated) return false;
            }
            if (now < until) return false;
            until = now + 30;
            return true;
        }
    }
}
