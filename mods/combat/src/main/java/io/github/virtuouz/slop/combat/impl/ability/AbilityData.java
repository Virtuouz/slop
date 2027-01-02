package io.github.virtuouz.slop.combat.impl.ability;

import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.core.api.combat.Abilities;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The files of abilities and states, and which abilities an item has. Abilities are sent to players
 * as they join, so both sides reckon the same slots. States are the server's alone.
 */
public final class AbilityData {
    /** A weapon has so many abilities at most. */
    public static final int SLOTS = Abilities.SLOTS;

    public static final ResourceKey<Registry<Loaded<Ability>>> ABILITIES = key("ability");
    public static final ResourceKey<Registry<Loaded<StateKind>>> STATES = key("state");

    public static final ResourceLocation WALL = ResourceLocation.parse("slop_combat:shield_wall");

    private AbilityData() {}

    public static final ResourceLocation RAM = ResourceLocation.parse("slop_combat:shield_ram");

    public static void register() {
        DynamicRegistries.registerSynced(
                ABILITIES, Loaded.codec(Ability.CODEC), Loaded.codec(Ability.SENT));
        DynamicRegistries.register(STATES, Loaded.codec(StateKind.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(
                server -> problems(server.registryAccess()).forEach(SlopCombat.LOGGER::warn));
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(
                ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, name));
    }

    /** The ability with this ID, or empty if there is none or it or its move has a mistake. */
    public static Optional<Ability> ability(RegistryAccess registries, ResourceLocation id) {
        if (WALL.equals(id))
            return Optional.of(new Ability(Ability.Sort.ALONE, 22, Optional.empty(), List.of()));
        if (RAM.equals(id))
            return Optional.of(new Ability(Ability.Sort.ALONE, 12, Optional.empty(), List.of()));
        var skill = Abilities.skill(registries, id);
        if (skill.isPresent()) {
            var begin =
                    new Ability.Does(
                            Ability.When.BEGIN,
                            Optional.empty(),
                            Optional.empty(),
                            Optional.empty(),
                            Optional.of(skill.get().action()),
                            1,
                            Optional.empty());
            return Optional.of(
                    new Ability(
                            Ability.Sort.WOVEN,
                            skill.get().cooldown(),
                            Optional.empty(),
                            List.of(begin)));
        }
        return registries
                .registry(ABILITIES)
                .flatMap(all -> all.getOptional(id))
                .flatMap(Loaded::value)
                .filter(ability -> wrong(registries, ability).isEmpty());
    }

    public static Optional<StateKind> state(RegistryAccess registries, ResourceLocation id) {
        return registries
                .registry(STATES)
                .flatMap(all -> all.getOptional(id))
                .flatMap(Loaded::value);
    }

    /** Whether an ability plays this move. */
    public static boolean isMove(RegistryAccess registries, ResourceLocation move) {
        return registries
                .registry(ABILITIES)
                .map(all ->
                        all.stream()
                                .anyMatch(loaded ->
                                        loaded.value()
                                                .flatMap(Ability::move)
                                                .filter(move::equals)
                                                .isPresent()))
                .orElse(false);
    }

    /** What is wrong with an ability's move, if anything. */
    private static Optional<String> wrong(RegistryAccess registries, Ability ability) {
        if (ability.move().isEmpty()) {
            return Optional.empty();
        }
        Plan plan = MoveData.plan(registries, ability.move().get()).orElse(null);
        if (plan == null) {
            return Optional.of("its move " + ability.move().get() + " is missing or wrong");
        }
        // One press, one ability: nothing in it waits for another press.
        return plan.graph().nodes().values().stream().anyMatch(node -> !node.links().isEmpty())
                ? Optional.of("its move " + ability.move().get() + " has links")
                : Optional.empty();
    }

    /**
     * The abilities of what the player holds in the main hand, by slot: the first is the base
     * ability of its kind, the others are the item's own. A slot may be empty. The same on the
     * server and in the player's game.
     */
    public static List<Optional<ResourceLocation>> slots(Player player) {
        var partner = ShieldRules.partner(player);
        if (partner.isPresent()) {
            var id = partner.get().ability();
            return List.of(
                    ability(player.registryAccess(), id).map(value -> id),
                    Optional.of(RAM),
                    Optional.of(WALL));
        }
        return slots(player.registryAccess(), player.getMainHandItem());
    }

    public static List<Optional<ResourceLocation>> slots(
            RegistryAccess registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        Optional<ResourceLocation> base =
                Abilities.base(registries, stack)
                        .or(() ->
                                Movesets.of(registries, stack)
                                        .flatMap(found -> found.moveset().ability()));
        List<ResourceLocation> own = Abilities.own(registries, stack);
        if (base.isEmpty() && own.isEmpty()) {
            return List.of();
        }
        List<Optional<ResourceLocation>> slots = new ArrayList<>();
        slots.add(base.filter(id -> ability(registries, id).isPresent()));
        for (ResourceLocation id : own) {
            if (slots.size() == SLOTS) {
                break;
            }
            slots.add(Optional.of(id).filter(one -> ability(registries, one).isPresent()));
        }
        return slots;
    }

    /** The ability on a key of what the player holds. Slots count from 1. */
    public static Optional<ResourceLocation> slot(Player player, int slot) {
        if (slot < 1 || slot > SLOTS) {
            return Optional.empty();
        }
        List<Optional<ResourceLocation>> slots = slots(player);
        return slot <= slots.size() ? slots.get(slot - 1) : Optional.empty();
    }

    /**
     * The kind of weapon in the main hand: its moveset, or the item itself without one. Two swords
     * are one kind.
     */
    public static ResourceLocation kind(Player player) {
        ItemStack stack = player.getMainHandItem();
        return Movesets.of(player.level().registryAccess(), stack)
                .map(Movesets.Found::id)
                .orElseGet(() -> BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** What the author of a pack should hear about: each line names the file. */
    public static List<String> problems(RegistryAccess registries) {
        List<String> problems = new ArrayList<>();
        registries
                .registry(ABILITIES)
                .ifPresent(all ->
                        all.entrySet()
                                .forEach(entry -> {
                                    Loaded<Ability> loaded = entry.getValue();
                                    loaded.value()
                                            .map(ability -> wrong(registries, ability))
                                            .orElseGet(() -> Optional.of(loaded.error()))
                                            .ifPresent(why ->
                                                    problems.add(skipped(entry.getKey(), why)));
                                    loaded.value()
                                            .ifPresent(ability ->
                                                    states(registries, entry.getKey(), ability)
                                                            .forEach(problems::add));
                                }));
        registries
                .registry(CombatData.MOVESETS)
                .ifPresent(all ->
                        all.entrySet()
                                .forEach(entry ->
                                        entry.getValue()
                                                .value()
                                                .flatMap(moveset -> moveset.ability())
                                                .filter(id -> ability(registries, id).isEmpty())
                                                .ifPresent(id ->
                                                        problems.add(
                                                                file(entry.getKey())
                                                                        + ": ability: there is no"
                                                                        + " ability "
                                                                        + id
                                                                        + ". It has none"))));
        registries
                .registry(STATES)
                .ifPresent(all ->
                        all.entrySet()
                                .forEach(entry -> {
                                    Loaded<StateKind> loaded = entry.getValue();
                                    if (loaded.value().isEmpty()) {
                                        problems.add(skipped(entry.getKey(), loaded.error()));
                                    } else if (loaded.value()
                                            .get()
                                            .hurt()
                                            .filter(id -> state(registries, id).isEmpty())
                                            .isPresent()) {
                                        problems.add(
                                                file(entry.getKey())
                                                        + ": hurt: there is no state "
                                                        + loaded.value().get().hurt().get());
                                    }
                                }));
        return problems;
    }

    private static List<String> states(
            RegistryAccess registries, ResourceKey<?> key, Ability ability) {
        return ability.does().stream()
                .flatMap(does -> does.state().stream())
                .filter(id -> state(registries, id).isEmpty())
                .map(id -> file(key) + ": does: there is no state " + id)
                .toList();
    }

    private static String skipped(ResourceKey<?> key, String why) {
        return file(key) + " is skipped: " + why;
    }

    private static String file(ResourceKey<?> key) {
        return "data/"
                + key.location().getNamespace()
                + "/"
                + SlopCombat.MOD_ID
                + "/"
                + key.registry().getPath()
                + "/"
                + key.location().getPath()
                + ".json";
    }
}
