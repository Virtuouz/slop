package io.github.virtuouz.slop.weapons.impl.gem;

import com.mojang.serialization.DynamicOps;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.weapons.api.gem.GemBehavior;
import io.github.virtuouz.slop.weapons.api.gem.GemContext;
import io.github.virtuouz.slop.weapons.impl.Parts;
import io.github.virtuouz.slop.weapons.impl.WeaponConfig;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.GemData;
import io.github.virtuouz.slop.weapons.impl.data.Loaded;
import io.github.virtuouz.slop.weapons.impl.data.Rarity;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.data.WeaponType;
import io.github.virtuouz.slop.weapons.impl.effect.Harm;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** Which gems are at work for a player, and what reaches them. */
public final class Gems {
    private Gems() {}

    /**
     * One gem in a weapon.
     *
     * @param data empty if no file describes it
     * @param asleep why it does nothing, if so
     */
    public record Socket(ResourceLocation id, Optional<GemData> data, Optional<Component> asleep) {}

    public record Active(GemContext context, GemBehavior behavior) {}

    public static void register() {
        GemTypes.register();
        GemItem.register();
        BloodDebt.register();
        Shade.register();
        GemParticles.register();
        GemLoot.register();
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            if (attacker instanceof ServerPlayer player) {
                hit(player, target, damage);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(
                Parts.GEMS.server(server -> {
                    for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                        BloodDebt.tick(player);
                        Shade.tick(player);
                    }
                }));
    }

    /** What is wrong with a gem file, or nothing. */
    public static <D> String codecError(DynamicOps<D> ops, D file) {
        return Loaded.codec(GemData.CODEC).parse(ops, file).result().map(Loaded::error).orElse("");
    }

    /** Where a player's gems count, the first first. Trinkets would be added here. */
    public static List<ItemStack> places(Player player) {
        return List.of(player.getMainHandItem(), player.getOffhandItem());
    }

    /** How many gems this weapon can have at work. */
    public static int slots(HolderLookup.Provider registries, ItemStack weapon, int perWeapon) {
        int rolled =
                Weapons.data(weapon)
                        .rarity()
                        .flatMap(id ->
                                WeaponRegistries.get(registries, WeaponRegistries.RARITIES, id))
                        .map(Rarity::gems)
                        .orElse(0);
        return Math.min(rolled, perWeapon);
    }

    /** As {@link #sockets} for hands that aren't a pair of weapons. */
    public static List<List<Socket>> sockets(
            HolderLookup.Provider registries, List<ItemStack> places, int perWeapon, int atOnce) {
        return sockets(registries, places, perWeapon, atOnce, false);
    }

    /**
     * The gems of each place, in order, and why each of them sleeps.
     *
     * @param perWeapon the most gems one weapon has at work
     * @param atOnce the most gems at work for one player
     * @param paired whether the off hand's weapon fights too, so that a two-handed one doesn't take
     *     that hand
     */
    public static List<List<Socket>> sockets(
            HolderLookup.Provider registries,
            List<ItemStack> places,
            int perWeapon,
            int atOnce,
            boolean paired) {
        List<List<Socket>> all = new ArrayList<>();
        Set<ResourceLocation> working = new HashSet<>();
        boolean bothHands = false;
        for (ItemStack stack : places) {
            List<Socket> sockets = new ArrayList<>();
            all.add(sockets);
            WeaponData data = Weapons.data(stack);
            Optional<WeaponType> type =
                    stack.isEmpty()
                            ? Optional.empty()
                            : WeaponRegistries.typeOf(registries, stack.getItem());
            boolean offHandTaken = all.size() == 2 && bothHands && !paired;
            if (all.size() == 1) {
                bothHands =
                        type.map(WeaponType::twoHanded).orElse(false)
                                && !Weapons.oneHanded(registries, stack);
            }
            if (type.isEmpty() && !Weapons.isRolled(stack) || data.gems().isEmpty()) {
                continue;
            }
            int slots = slots(registries, stack, perWeapon);
            boolean broken = Weapons.isBroken(stack);
            for (int i = 0; i < data.gems().size(); i++) {
                ResourceLocation id = data.gems().get(i);
                Optional<GemData> gem = WeaponRegistries.get(registries, WeaponRegistries.GEMS, id);
                String why = null;
                if (gem.isEmpty()) {
                    why = "unknown";
                } else if (i >= slots) {
                    why = "no_slot";
                } else if (broken) {
                    why = "broken";
                } else if (gem.get().behavior().oneHanded()) {
                    // A matter of its own weapon: neither counted nor put to sleep by others.
                    if (!CombatSignals.isActive()) {
                        why = "needs";
                    }
                } else if (offHandTaken) {
                    why = "two_handed";
                } else if (working.contains(id)) {
                    why = "twice";
                } else if (working.size() >= atOnce) {
                    why = "too_many";
                } else {
                    working.add(id);
                }
                Optional<Component> reason =
                        why == null
                                ? Optional.empty()
                                : Optional.of(
                                        Component.translatable(
                                                "tooltip.slop_weapons.asleep." + why,
                                                why.equals("needs")
                                                        ? Component.translatableWithFallback(
                                                                "mod.slop_weapons.slop_combat",
                                                                "slop_combat")
                                                        : atOnce));
                sockets.add(new Socket(id, gem, reason));
            }
        }
        return all;
    }

    /** The gems at work for this player, main hand first. */
    public static List<Active> active(ServerPlayer player) {
        List<ItemStack> places = places(player);
        // Asked at every hit and every bit of damage, and almost no weapon has a gem.
        if (places.stream().allMatch(stack -> Weapons.data(stack).gems().isEmpty())) {
            return List.of();
        }
        WeaponConfig config = WeaponConfig.file().get();
        List<List<Socket>> sockets =
                sockets(
                        player.registryAccess(),
                        places,
                        config.gemsPerWeapon(),
                        config.activeGems(),
                        DualWield.paired(player));
        List<Active> active = new ArrayList<>();
        for (int place = 0; place < places.size(); place++) {
            for (Socket socket : sockets.get(place)) {
                if (socket.asleep().isEmpty()) {
                    GemContext context = new GemContext(player, socket.id(), places.get(place));
                    active.add(new Active(context, socket.data().orElseThrow().behavior()));
                }
            }
        }
        return active;
    }

    /** The player's own attack took this much from the target. */
    public static void hit(ServerPlayer player, LivingEntity target, float damage) {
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
            Optional<ItemStack> striking = DualWield.striking(player);
            active(player).stream()
                    .filter(gem ->
                            striking.isEmpty() || gem.context().weapon() == striking.orElseThrow())
                    .forEach(gem -> gem.behavior().hit(gem.context(), target, damage));
        }
    }

    public static void skill(ServerPlayer player) {
        if (player.isAlive() && !player.isSpectator()) {
            active(player).forEach(gem -> gem.behavior().skill(gem.context()));
        }
    }

    /** How much of the health a player is about to lose they lose now. */
    public static float damaged(ServerPlayer player, DamageSource source, float amount) {
        for (Active gem : active(player)) {
            amount = gem.behavior().damaged(gem.context(), source, amount);
        }
        return amount;
    }
}
