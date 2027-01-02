package io.github.virtuouz.slop.combat.impl.data;

import com.google.common.collect.MapMaker;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

/**
 * The engine's two data pack registries. They are synced, so players get the server's values, and
 * like all such registries they are read when the world starts.
 */
public final class CombatData {
    public static final ResourceKey<Registry<Loaded<Moveset>>> MOVESETS = key("moveset");
    public static final ResourceKey<Registry<Loaded<WeaponEntry>>> WEAPONS = key("weapon");

    public static final ResourceKey<Registry<Loaded<ShieldMove>>> SHIELD_MOVES = key("shield_move");
    public static final ResourceKey<Registry<Loaded<DualEntry>>> DUALS = key("dual");

    public static final ResourceKey<Registry<Loaded<ShieldPartner>>> SHIELD_PARTNERS =
            key("shield_partner");

    private CombatData() {}

    public static void register() {
        DynamicRegistries.registerSynced(MOVESETS, Loaded.codec(Moveset.CODEC));
        DynamicRegistries.registerSynced(WEAPONS, Loaded.codec(WeaponEntry.CODEC));
        DynamicRegistries.registerSynced(DUALS, Loaded.codec(DualEntry.CODEC));
        DynamicRegistries.registerSynced(SHIELD_PARTNERS, Loaded.codec(ShieldPartner.CODEC));
        DynamicRegistries.registerSynced(SHIELD_MOVES, Loaded.codec(ShieldMove.CODEC));
        ServerLifecycleEvents.SERVER_STARTING.register(
                server -> problems(server.registryAccess()).forEach(SlopCombat.LOGGER::warn));
    }

    private static <T> ResourceKey<Registry<T>> key(String name) {
        return ResourceKey.createRegistryKey(
                ResourceLocation.fromNamespaceAndPath(SlopCombat.MOD_ID, name));
    }

    /** What a pack's author should hear about: each line names the file. */
    public static List<String> problems(RegistryAccess registries) {
        List<String> problems = new ArrayList<>();
        all(registries, SHIELD_PARTNERS)
                .forEach((id, loaded) -> {
                    if (loaded.value().isEmpty())
                        problems.add(file(SHIELD_PARTNERS, id) + " is skipped: " + loaded.error());
                    else
                        missing(
                                registries,
                                file(SHIELD_PARTNERS, id),
                                loaded.value().get().blows(),
                                problems);
                });
        all(registries, SHIELD_MOVES)
                .forEach((id, loaded) -> {
                    if (loaded.value().isEmpty())
                        problems.add(file(SHIELD_MOVES, id) + " is skipped: " + loaded.error());
                });
        Map<ResourceLocation, Loaded<Moveset>> movesets = all(registries, MOVESETS);
        movesets.forEach((id, loaded) -> {
            if (loaded.value().isEmpty()) {
                problems.add(file(MOVESETS, id) + " is skipped: " + loaded.error());
            } else if (!loaded.value().get().balanced()) {
                problems.add(
                        file(MOVESETS, id)
                                + ": the light combo isn't balanced. Its damage divided by"
                                + " its duration is "
                                + loaded.value().get().comboDamagePerTime()
                                + ", not 0.98 to 1.02"
                                + (loaded.value().get().light().stream()
                                                .anyMatch(a -> a.choices().isPresent())
                                        ? ", with the choices that make it so"
                                        : ""));
            }
            loaded.value()
                    .flatMap(Moveset::moves)
                    .ifPresent(moves -> missing(registries, file(MOVESETS, id), moves, problems));
        });
        all(registries, WEAPONS)
                .forEach((id, loaded) -> {
                    if (loaded.value().isEmpty()) {
                        problems.add(file(WEAPONS, id) + " is skipped: " + loaded.error());
                        return;
                    }
                    loaded.value()
                            .get()
                            .calibration()
                            .ifPresent(key -> {
                                if (Calibration.find(registries, key).isEmpty())
                                    problems.add(
                                            file(WEAPONS, id) + " has no valid calibration " + key);
                            });
                    ResourceLocation moveset = loaded.value().get().moveset();
                    if (!moveset.equals(Movesets.NONE) && moveset(registries, moveset).isEmpty()) {
                        problems.add(
                                file(WEAPONS, id) + " is skipped: moveset: there is no " + moveset);
                    }
                });
        all(registries, DUALS)
                .forEach((id, loaded) -> {
                    if (loaded.value().isEmpty()) {
                        problems.add(file(DUALS, id) + " is skipped: " + loaded.error());
                    }
                    loaded.value()
                            .flatMap(entry -> entry.style().moves())
                            .ifPresent(
                                    moves -> missing(registries, file(DUALS, id), moves, problems));
                });
        return problems;
    }

    private static void missing(
            RegistryAccess registries, String file, Moves moves, List<String> problems) {
        Stream.concat(Stream.of(moves.light()), moves.heavy().stream())
                .filter(move -> MoveData.plan(registries, move).isEmpty())
                .forEach(move ->
                        problems.add(
                                file
                                        + ": moves: there is no move "
                                        + move
                                        + ". It swings as without them"));
    }

    /** The pair files that could be read. */
    public static Map<ResourceLocation, DualEntry> duals(RegistryAccess registries) {
        Map<ResourceLocation, DualEntry> duals = new LinkedHashMap<>();
        all(registries, DUALS)
                .forEach((id, loaded) -> loaded.value().ifPresent(e -> duals.put(id, e)));
        return duals;
    }

    private static String file(ResourceKey<?> registry, ResourceLocation id) {
        return "data/"
                + id.getNamespace()
                + "/"
                + SlopCombat.MOD_ID
                + "/"
                + registry.location().getPath()
                + "/"
                + id.getPath()
                + ".json";
    }

    private static <T> Map<ResourceLocation, T> all(
            RegistryAccess registries, ResourceKey<Registry<T>> key) {
        Map<ResourceLocation, T> all = new LinkedHashMap<>();
        // A player's game on a server without the engine has no such registry.
        registries
                .registry(key)
                .ifPresent(registry ->
                        registry.holders()
                                .forEach(holder ->
                                        all.put(holder.key().location(), holder.value())));
        return all;
    }

    public static Optional<Moveset> moveset(RegistryAccess registries, ResourceLocation id) {
        return registries
                .registry(MOVESETS)
                .flatMap(registry -> registry.getOptional(id))
                .flatMap(Loaded::value);
    }

    public static Optional<ResourceLocation> choose(RegistryAccess registries, ItemStack stack) {
        return assignment(registries, stack).map(WeaponEntry::moveset);
    }

    // The renderer asks for every stack. Only resolve the full priority order for candidates.
    private static final Map<Registry<Loaded<WeaponEntry>>, List<WeaponEntry.ItemRef>> CALIBRATED =
            new MapMaker().weakKeys().makeMap();

    public static Optional<WeaponEntry> calibrated(RegistryAccess data, ItemStack stack) {
        var registry = data.registry(WEAPONS);
        if (registry.isEmpty()) return Optional.empty();
        var items =
                CALIBRATED.computeIfAbsent(
                        registry.get(),
                        r ->
                                r.stream()
                                        .flatMap(loaded -> loaded.value().stream())
                                        .filter(entry -> entry.calibration().isPresent())
                                        .flatMap(entry -> entry.items().stream())
                                        .flatMap(List::stream)
                                        .toList());
        for (var item : items) {
            if (item.tag()
                    ? stack.is(TagKey.create(Registries.ITEM, item.id()))
                    : item.id().equals(BuiltInRegistries.ITEM.getKey(stack.getItem())))
                return assignment(data, stack).filter(entry -> entry.calibration().isPresent());
        }
        return Optional.empty();
    }

    private static Optional<WeaponEntry> assignment(RegistryAccess registries, ItemStack stack) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        Map<ResourceLocation, WeaponEntry> entries = new LinkedHashMap<>();
        all(registries, WEAPONS)
                .forEach((id, loaded) -> loaded.value().ifPresent(e -> entries.put(id, e)));
        return Assignments.assignment(
                entries,
                BuiltInRegistries.ITEM.getKey(stack.getItem()),
                tag -> stack.is(TagKey.create(Registries.ITEM, tag)),
                attackStats(stack),
                id -> moveset(registries, id).isPresent());
    }

    /** Empty unless holding the item raises the player's attack damage. */
    private static Optional<WeaponEntry.AttackStats> attackStats(ItemStack stack) {
        // Value added, factor on the base, factor on the total: how vanilla combines modifiers.
        double[] speed = {0, 1, 1};
        double[] damage = {0, 1, 1};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    double[] sum =
                            attribute.equals(Attributes.ATTACK_SPEED)
                                    ? speed
                                    : attribute.equals(Attributes.ATTACK_DAMAGE) ? damage : null;
                    if (sum == null) {
                        return;
                    }
                    switch (modifier.operation()) {
                        case ADD_VALUE -> sum[0] += modifier.amount();
                        case ADD_MULTIPLIED_BASE -> sum[1] += modifier.amount();
                        case ADD_MULTIPLIED_TOTAL -> sum[2] *= 1 + modifier.amount();
                    }
                });
        // A player's own attack speed is 4 and damage 1.
        double hit = (1 + damage[0]) * damage[1] * damage[2];
        return hit > 1
                ? Optional.of(
                        new WeaponEntry.AttackStats((4 + speed[0]) * speed[1] * speed[2], hit))
                : Optional.empty();
    }
}
