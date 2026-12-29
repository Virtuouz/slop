package io.github.virtuouz.slop.core.impl.gear;

import io.github.virtuouz.slop.core.SlopCore;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.GemData;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.core.api.gear.gem.GemSocket;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

/** Which gems are at work for a player, and what reaches them. */
public final class ActiveGems {
    private static final int WEAPON_GEMS = 2;
    // What a gem takes over from a friend is not shared again.
    private static boolean askingFriends;

    private ActiveGems() {}

    public record Active(GemContext context, GemBehavior behavior) {}

    /**
     * The gems of each piece, in order, and why each of them sleeps.
     *
     * @param weapons the most gems at work on weapons together
     * @param worn the most gems at work on everything that is worn
     */
    public static List<List<GemSocket>> sockets(
            HolderLookup.Provider registries, List<GearPiece> pieces, int weapons, int worn) {
        List<List<GemSocket>> all = new ArrayList<>();
        // A gem works once, wherever else it sits.
        Set<ResourceLocation> working = new HashSet<>();
        int held = 0;
        int armor = 0;
        for (GearPiece piece : pieces) {
            List<GemSocket> sockets = new ArrayList<>();
            all.add(sockets);
            List<ResourceLocation> gems = piece.gems();
            if (gems.isEmpty()) {
                continue;
            }
            boolean weapon = piece.slot() == GearSlot.WEAPON;
            int limit = weapon ? weapons : worn;
            int slots = piece.gemSlots();
            boolean broken = piece.broken();
            Optional<String> blocked = piece.gemsBlocked();
            for (int i = 0; i < gems.size(); i++) {
                ResourceLocation id = gems.get(i);
                Optional<GemData> gem = Gear.gem(registries, id);
                String why = null;
                if (gem.isEmpty()) {
                    why = "unknown";
                } else if (i >= slots) {
                    why = "no_slot";
                } else if (!gem.get().slots().contains(piece.gemSlot())) {
                    why = "wrong_slot";
                } else if (broken) {
                    why = "broken";
                } else if (gem.get().behavior().oneHanded()) {
                    // A matter of its own weapon: neither counted nor put to sleep by others.
                    if (!CombatSignals.isActive()) {
                        why = "needs";
                    }
                } else if (blocked.isPresent()) {
                    why = blocked.get();
                } else if (working.contains(id)) {
                    why = "twice";
                } else if ((weapon ? held : armor) >= limit) {
                    why = "too_many";
                } else {
                    working.add(id);
                    held += weapon ? 1 : 0;
                    armor += weapon ? 0 : 1;
                }
                sockets.add(new GemSocket(id, gem, reason(why, limit)));
            }
        }
        return all;
    }

    private static Optional<Component> reason(String why, int limit) {
        if (why == null) {
            return Optional.empty();
        }
        Object detail =
                why.equals("needs")
                        ? Component.translatableWithFallback(
                                "mod.slop_weapons.slop_combat", "slop_combat")
                        : limit;
        return Optional.of(Component.translatable("tooltip.slop_weapons.asleep." + why, detail));
    }

    /** The gems at work for this player, in the order of their pieces. None while they are down. */
    public static List<Active> of(ServerPlayer player) {
        if (Downed.is(player)) {
            return List.of();
        }
        List<GearPiece> pieces = Gear.worn(player);
        // Asked at every hit and every bit of damage, and almost no gear has a gem.
        if (pieces.stream().allMatch(piece -> piece.gems().isEmpty())) {
            return List.of();
        }
        List<List<GemSocket>> sockets =
                sockets(
                        player.registryAccess(),
                        pieces,
                        weaponLimit(),
                        SlopCore.CONFIG.get().armorGems());
        List<Active> active = new ArrayList<>();
        for (int i = 0; i < pieces.size(); i++) {
            for (GemSocket socket : sockets.get(i)) {
                if (socket.asleep().isEmpty()) {
                    GemContext context = new GemContext(player, socket.id(), pieces.get(i).stack());
                    active.add(new Active(context, socket.data().orElseThrow().behavior()));
                }
            }
        }
        return active;
    }

    /** The same with the limits of the server, as far as this game knows them. */
    public static List<List<GemSocket>> sockets(
            HolderLookup.Provider registries, List<GearPiece> pieces) {
        return sockets(registries, pieces, weaponLimit(), GearSettings.shown().armorGems());
    }

    private static int weaponLimit() {
        return GearMods.all().stream()
                .map(mod -> mod.weaponGemLimit())
                .flatMapToInt(OptionalInt::stream)
                .findFirst()
                .orElse(WEAPON_GEMS);
    }

    /** As the engine does: a swing that isn't ready is no hit. */
    public static void vanillaHit(
            ServerPlayer player, LivingEntity target, float strength, float damage) {
        if (!CombatSignals.isActive() && strength > EffectHooks.FULL_SWING) {
            hit(player, target, damage);
        }
    }

    /** The player's own attack took this much from the target. */
    static void hit(ServerPlayer player, LivingEntity target, float damage) {
        Parts.GEMS.enter();
        try {
            hitUnmeasured(player, target, damage);
        } finally {
            Parts.GEMS.exit();
        }
    }

    private static void hitUnmeasured(ServerPlayer player, LivingEntity target, float damage) {
        if (damage > 0 && Harm.allowed(player, target)) {
            // With a weapon in each hand, a hit is the striking one's: the other's gems stay out.
            var striking = DualWield.striking(player);
            var held =
                    Gear.worn(player).stream()
                            .filter(piece -> piece.slot() == GearSlot.WEAPON)
                            .map(GearPiece::stack)
                            .toList();
            of(player).stream()
                    .filter(gem ->
                            striking.isEmpty()
                                    || gem.context().weapon() == striking.orElseThrow()
                                    || held.stream().noneMatch(s -> s == gem.context().weapon()))
                    .forEach(gem -> gem.behavior().hit(gem.context(), target, damage));
        }
    }

    /** The player swung, struck or shot, whatever came of it. */
    public static void attacked(ServerPlayer player) {
        Parts.GEMS.enter();
        try {
            of(player).forEach(gem -> gem.behavior().attacked(gem.context()));
        } finally {
            Parts.GEMS.exit();
        }
    }

    /** The armor key never reaches either hand. */
    public static void wornSkill(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        List<Active> worn =
                of(player).stream()
                        .filter(gem ->
                                gem.context().weapon() != player.getMainHandItem()
                                        && gem.context().weapon() != player.getOffhandItem())
                        .toList();
        skill(player, worn);
    }

    public static void skill(ServerPlayer player) {
        if (player.isAlive() && !player.isSpectator()) {
            skill(player, of(player));
        }
    }

    private static void skill(ServerPlayer player, List<Active> gems) {
        boolean sneak = sneakSkill(player, gems);
        gems.stream()
                .filter(gem -> gem.behavior().sneakSkill() == sneak)
                .forEach(gem -> gem.behavior().skill(gem.context()));
    }

    /** Whether the skill key belongs to a gem that wants it with sneaking, and to nothing else. */
    public static boolean sneakSkill(ServerPlayer player) {
        return sneakSkill(player, of(player));
    }

    private static boolean sneakSkill(ServerPlayer player, List<Active> gems) {
        return player.isShiftKeyDown()
                && gems.stream().anyMatch(gem -> gem.behavior().sneakSkill());
    }

    /** How much of the health a player is about to lose they lose now. */
    public static float damaged(ServerPlayer player, DamageSource source, float amount) {
        for (Active gem : of(player)) {
            amount = gem.behavior().damaged(gem.context(), source, amount);
        }
        return amount > 0 ? friendsAsked(player, source, amount) : amount;
    }

    private static float friendsAsked(ServerPlayer player, DamageSource source, float amount) {
        if (askingFriends) {
            return amount;
        }
        askingFriends = true;
        try {
            // A copy: what a gem does to its owner may make a player leave.
            for (ServerPlayer owner : List.copyOf(player.serverLevel().players())) {
                if (!owner.isAlive() || owner.isSpectator() || !Friends.are(owner, player)) {
                    continue;
                }
                for (Active gem : of(owner)) {
                    amount = gem.behavior().friendDamaged(gem.context(), player, source, amount);
                }
            }
        } finally {
            askingFriends = false;
        }
        return amount;
    }
}
