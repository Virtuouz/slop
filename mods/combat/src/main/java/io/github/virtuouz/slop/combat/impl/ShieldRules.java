package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.data.ShieldPartner;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class ShieldRules {
    private static final ResourceLocation SWORD = ResourceLocation.parse("slop_combat:sword");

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
        if (!Blocks.isShield(shield)) return Optional.empty();
        var data = player.registryAccess();
        var main = player.getMainHandItem();
        var style = Movesets.of(data, main);
        if (style.isEmpty() || style.get().moveset().twoHanded()) return Optional.empty();
        // A tagged sword can have its own solo moves. For untagged items like
        // modular swords, require a named assignment rather than guessed stats.
        if (!main.is(ItemTags.SWORDS)
                && !(main.getItem() instanceof net.minecraft.world.item.SwordItem)
                && !(style.get().id().equals(SWORD)
                        && CombatData.assignment(data, main)
                                .flatMap(entry -> entry.items())
                                .isPresent())) return Optional.empty();
        return data.registry(CombatData.SHIELD_PARTNERS)
                .flatMap(registry -> registry.getOptional(SWORD))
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
