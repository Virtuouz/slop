package io.github.virtuouz.slop.combat.impl.dual;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.DualStyle;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Guard;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.DamagePerTime;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.data.DualEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;

/** Which pair a player's hands make, the same on the server and in the player's game. */
public final class Dual {
    private static Holder<Attribute> grip;
    private static DataComponentType<Boolean> oneHanded;

    private Dual() {}

    /**
     * @param pair empty if the hands aren't a pair that fights
     * @param tooHeavy whether it would be one with a stronger grip
     */
    public record Result(Optional<DualWielding.Pair> pair, boolean tooHeavy) {
        static final Result NONE = new Result(Optional.empty(), false);
        static final Result TOO_HEAVY = new Result(Optional.empty(), true);
    }

    public static void register() {
        grip();
        oneHanded =
                Registry.register(
                        BuiltInRegistries.DATA_COMPONENT_TYPE,
                        id("one_handed"),
                        DataComponentType.<Boolean>builder()
                                .persistent(Codec.BOOL)
                                .networkSynchronized(ByteBufCodecs.BOOL)
                                .build());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, path);
    }

    /**
     * Registered when first asked for: the player's attributes may be put together before this mod
     * starts.
     */
    public static synchronized Holder<Attribute> grip() {
        if (grip == null) {
            grip =
                    Registry.registerForHolder(
                            BuiltInRegistries.ATTRIBUTE,
                            id("grip"),
                            new RangedAttribute("attribute.name.slop_combat.grip", 0, 0, 1024)
                                    .setSyncable(true));
        }
        return grip;
    }

    public static DataComponentType<Boolean> oneHanded() {
        return oneHanded;
    }

    /**
     * Whether the engine takes both hands for this weapon, before the stack or a mod makes it
     * one-handed.
     */
    public static boolean twoHanded(RegistryAccess registries, ItemStack stack) {
        Overrides.Item override = Overrides.current().item(stack);
        return override.moveset()
                .or(() -> CombatData.choose(registries, stack))
                .flatMap(id -> Movesets.get(registries, id))
                .map(moveset -> override.twoHanded().orElse(moveset.twoHanded()))
                .orElse(false);
    }

    public static Result of(Player player) {
        // The real hands, also while a hit reads them the other way round.
        ItemStack main = player.getInventory().items.get(player.getInventory().selected);
        ItemStack off = player.getInventory().offhand.getFirst();
        // What can be used, such as a shield, a bow or food, stays what it is.
        if (main.isEmpty()
                || off.isEmpty()
                || broken(main)
                || broken(off)
                || !main.isItemEnabled(player.level().enabledFeatures())
                || off.getUseAnimation() != UseAnim.NONE
                || !off.isItemEnabled(player.level().enabledFeatures())) {
            return Result.NONE;
        }
        var registries = player.level().registryAccess();
        Optional<Movesets.Found> first = Movesets.of(registries, main);
        Optional<Movesets.Found> second = Movesets.of(registries, off);
        if (first.isEmpty() || second.isEmpty()) {
            return Result.NONE;
        }
        Overrides overrides = Overrides.current();
        if (!overrides.item(main).dualWield().orElse(true)
                || !overrides.item(off).dualWield().orElse(true)) {
            return Result.NONE;
        }
        Moveset mainSet = first.get().moveset();
        Moveset offSet = second.get().moveset();
        TriState said = DualWielding.ALLOW.invoker().allow(player, main, off);
        if (said == TriState.FALSE) {
            return Result.NONE;
        }
        if (said == TriState.DEFAULT && !(held(player, mainSet) && held(player, offSet))) {
            return Result.TOO_HEAVY;
        }

        Optional<DualStyle> authored =
                style(player, main, off, first.get(), second.get(), overrides);
        DualStyle style = authored.orElseGet(() -> DualStyle.guess(mainSet, offSet));
        double mainSpeed = speed(player, main);
        double offSpeed = speed(player, off);
        ResourceLocation mainItem = BuiltInRegistries.ITEM.getKey(main.getItem());
        ResourceLocation offItem = BuiltInRegistries.ITEM.getKey(off.getItem());
        ResourceLocation pair =
                id(
                        "pair/"
                                + mainItem.getNamespace()
                                + "/"
                                + mainItem.getPath()
                                + "/"
                                + offItem.getNamespace()
                                + "/"
                                + offItem.getPath());
        Optional<Guard> block =
                style.block()
                        .or(() ->
                                mainSet.block()
                                        .map(guard ->
                                                new Guard(
                                                        guard.angle(),
                                                        Overrides.settings().blockReduction())));
        Moveset woven =
                new Moveset(
                        false,
                        style.moveSpeed(),
                        style.light().stream().map(DualStyle.Strike::attack).toList(),
                        style.heavy(),
                        block,
                        style.comboReset(),
                        1,
                        style.fullCombo(),
                        style.moves(),
                        Optional.empty(),
                        Optional.empty(),
                        mainSet.buffer());
        List<Hand> hands = style.light().stream().map(DualStyle.Strike::hand).toList();
        return new Result(
                Optional.of(
                        new DualWielding.Pair(
                                new Movesets.Found(pair, woven),
                                hands,
                                mainSpeed,
                                offSpeed,
                                (mainSpeed + offSpeed) / 2 * style.speed(),
                                authored.isPresent() ? Optional.empty() : Optional.of(offSet))),
                false);
    }

    private static boolean broken(ItemStack stack) {
        return stack.isDamageableItem() && stack.getDamageValue() >= stack.getMaxDamage();
    }

    private static boolean held(Player player, Moveset moveset) {
        if (!moveset.twoHanded()) {
            return true;
        }
        // Another mod's player-like entity may not have the attribute.
        return player.getAttributes().hasAttribute(grip)
                && player.getAttributeValue(grip) >= moveset.grip();
    }

    /** The attack speed the player would have with this stack in the main hand. */
    public static double speed(Player player, ItemStack stack) {
        ItemStack main = player.getInventory().items.get(player.getInventory().selected);
        return HandSwap.value(player, Attributes.ATTACK_SPEED, main, stack, ItemStack.EMPTY);
    }

    /** The config's pair, else the best pair file. */
    private static Optional<DualStyle> style(
            Player player,
            ItemStack main,
            ItemStack off,
            Movesets.Found mainSet,
            Movesets.Found offSet,
            Overrides overrides) {
        Map<ResourceLocation, DualEntry> files = CombatData.duals(player.level().registryAccess());
        Optional<DualStyle> said =
                overrides
                        .pair(main, off)
                        .flatMap(pair ->
                                pair.style()
                                        .map(
                                                // A file that doesn't exist leaves the pair to the
                                                // data.
                                                file ->
                                                        Optional.ofNullable(files.get(file))
                                                                .map(DualEntry::style),
                                                Optional::of));
        if (said.isPresent()) {
            return said;
        }
        DualEntry best = null;
        ResourceLocation bestId = null;
        int bestExactness = -1;
        for (Map.Entry<ResourceLocation, DualEntry> file : files.entrySet()) {
            DualEntry entry = file.getValue();
            int first = match(entry.main(), main, mainSet);
            int second = match(entry.off(), off, offSet);
            if (first < 0 || second < 0) {
                continue;
            }
            int exactness = first + second;
            boolean better =
                    best == null
                            || exactness > bestExactness
                            || exactness == bestExactness
                                    && (entry.priority() > best.priority()
                                            || entry.priority() == best.priority()
                                                    && file.getKey().compareTo(bestId) < 0);
            if (better) {
                best = entry;
                bestId = file.getKey();
                bestExactness = exactness;
            }
        }
        return Optional.ofNullable(best).map(DualEntry::style);
    }

    private static int match(DualEntry.Side side, ItemStack stack, Movesets.Found found) {
        return side.match(
                BuiltInRegistries.ITEM.getKey(stack.getItem()),
                tag -> stack.is(TagKey.create(Registries.ITEM, tag)),
                found.id());
    }

    /**
     * The factor on each attack's damage that one hand of a light combo takes, so that the pair
     * does {@code bonus} times its weapons' own damage over time, shared by how long each hand
     * strikes. A pair therefore never beats {@code bonus} times its stronger weapon.
     */
    public static double lightFactor(double bonus, DualWielding.Pair pair, Hand hand) {
        // Of attacks that the player can direct, the strongest choices count.
        List<Double> shares = pair.hands().stream().map(hand::share).toList();
        var attacks = pair.weapon().moveset().light();
        if (hand == Hand.OFF && pair.wovenOff().isPresent()) {
            var off = pair.wovenOff().get().light();
            attacks = new ArrayList<>(attacks);
            attacks.set(attacks.size() - 1, off.get(2 % off.size()));
        }
        DamagePerTime own = DamagePerTime.most(attacks, shares);
        return own.damage() <= 0
                ? 0
                : bonus * ownSpeed(pair, hand) / pair.speed() * own.time() / own.damage();
    }

    /** The factor on the heavy attack's damage that one hand takes: half the weapon's own. */
    public static double heavyFactor(double bonus, DualWielding.Pair pair, Hand hand) {
        return bonus * ownSpeed(pair, hand) / pair.speed() / 2;
    }

    private static double ownSpeed(DualWielding.Pair pair, Hand hand) {
        return hand == Hand.OFF ? pair.offSpeed() : pair.mainSpeed();
    }
}
