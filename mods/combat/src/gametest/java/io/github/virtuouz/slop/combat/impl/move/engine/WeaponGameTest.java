package io.github.virtuouz.slop.combat.impl.move.engine;

import com.mojang.serialization.Lifecycle;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.api.Moves;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Profile;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.RegistrationInfo;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class WeaponGameTest implements FabricGameTest {
    private static final ResourceLocation SWORD = ResourceLocation.parse("slop_combat:sword");
    private static final ResourceLocation HEAVY = ResourceLocation.parse("slop_combat:sword_heavy");
    private static final ResourceLocation CUT =
            ResourceLocation.parse("slop_combat:sword_kit/passing");
    private static final ResourceLocation STYLE = ResourceLocation.parse("trial:twins");

    @GameTest(template = EMPTY_STRUCTURE)
    public void declaredPairsKeepBrokenMovesOutOfSwings(GameTestHelper helper) {
        var data = helper.getLevel().registryAccess();
        var stock = Movesets.of(data, new ItemStack(Items.IRON_SWORD)).orElseThrow();
        // This fixture builds a legacy profile with the single sword path below.
        var moves = new Moves(SWORD, Optional.of(HEAVY));
        var solo = new Weapon(stock.id(), stock.moveset(), Optional.empty(), moves);
        var lightOnly =
                new Weapon(
                        stock.id(),
                        stock.moveset(),
                        Optional.empty(),
                        new Moves(SWORD, Optional.empty()));
        var v1 = replace(data, MoveData.PROFILES, Map.of(SWORD, Profile.LEGACY));
        for (var legacy : List.of(data, v1)) {
            helper.assertTrue(select(solo, legacy).isPresent(), "stock sword");
            var broken =
                    replace(
                            legacy,
                            MoveData.GRAPHS,
                            Map.of(SWORD, MoveData.plan(data, SWORD).orElseThrow().graph()));
            helper.assertTrue(select(solo, broken).isEmpty(), "v1 named broken heavy must swing");
            helper.assertTrue(
                    select(lightOnly, broken).isPresent(), "v1 omitted heavy keeps light");
            helper.assertTrue(
                    select(solo, replace(legacy, MoveData.PATHS, Map.of())).isEmpty(),
                    "v1 missing path must swing");
            helper.assertTrue(
                    select(solo, replace(legacy, AbilityData.ABILITIES, Map.of())).isPresent(),
                    "v1 missing ability keeps light");
        }

        var pair =
                new DualWielding.Pair(
                        new Movesets.Found(STYLE, stock.moveset()),
                        List.of(Hand.MAIN, Hand.OFF),
                        1,
                        1,
                        1);
        var weapon = new Weapon(STYLE, stock.moveset(), Optional.of(pair), moves);
        var graph = MoveData.plan(data, HEAVY).orElseThrow().graph();
        var tracks =
                new HashMap<>(
                        MoveData.plan(data, HEAVY).orElseThrow().paths().get("shoulder").tracks());
        tracks.put("stand", tracks.get("main"));
        tracks.put("off", tracks.get("main"));
        var path = new BladePath(tracks);
        var staged = replace(data, MoveData.PATHS, Map.of(SWORD, path));
        staged = replace(staged, MoveData.GRAPHS, Map.of(SWORD, graph, HEAVY, graph, CUT, graph));
        staged =
                replace(
                        staged,
                        MoveData.PROFILES,
                        Map.of(
                                SWORD,
                                profile(List.of(SWORD, HEAVY)),
                                HEAVY,
                                profile(List.of(HEAVY, CUT)),
                                CUT,
                                profile(List.of(CUT))));
        var art =
                new Plan.SupportIndex(
                        2,
                        Map.of(Graph.Side.MAIN, "main", Graph.Side.OFF, "off"),
                        Map.of("edge", "main"),
                        Map.of("blade", "main"),
                        Map.of());
        staged = replace(staged, MoveData.SUPPORT, Map.of(STYLE, art));
        String hash = "0".repeat(64);
        var bake =
                new Plan.Bake(
                        SWORD,
                        hash,
                        path.ticks(),
                        Map.of(Graph.Side.MAIN, SWORD, Graph.Side.OFF, SWORD),
                        List.of());
        var manifest = new Plan.Manifest("twins-2", STYLE, STYLE, hash, Map.of(STYLE, bake));
        staged = replace(staged, MoveData.MANIFESTS, Map.of(STYLE, manifest));
        var accepted = select(weapon, staged).orElseThrow();
        helper.assertTrue(accepted.refusal().isEmpty(), accepted.refusal().orElse("valid pair"));
        helper.assertValueEqual(accepted.move(Graph.Input.HEAVY), Optional.of(HEAVY), "heavy");
        for (var selected : List.of(solo, weapon)) {
            refused(
                    helper,
                    selected,
                    replace(staged, MoveData.GRAPHS, Map.of(SWORD, graph, CUT, graph)),
                    "sword_heavy");
            refused(
                    helper,
                    selected,
                    replace(staged, MoveData.PATHS, Map.of()),
                    "path slop_combat:sword");
            refused(
                    helper,
                    selected,
                    replace(staged, AbilityData.ABILITIES, Map.of()),
                    "ability/slop_combat:passing_cut");
            refused(
                    helper,
                    selected,
                    replace(
                            staged,
                            MoveData.PROFILES,
                            Map.of(SWORD, profile(List.of(SWORD, HEAVY)), HEAVY, Profile.LEGACY)),
                    "sword_heavy");
            refused(
                    helper,
                    selected,
                    replace(staged, MoveData.GRAPHS, Map.of(SWORD, graph, HEAVY, graph)),
                    "sword_kit/passing");
        }
        var omitted =
                replace(
                        staged,
                        MoveData.PROFILES,
                        Map.of(SWORD, profile(List.of(SWORD, CUT)), CUT, profile(List.of(CUT))));
        omitted = replace(omitted, MoveData.GRAPHS, Map.of(SWORD, graph, CUT, graph));
        refused(helper, weapon, omitted, "moves.heavy");
        var light = select(lightOnly, omitted).orElseThrow();
        helper.assertValueEqual(
                light.move(Graph.Input.LIGHT), Optional.of(SWORD), "v2 omitted heavy keeps light");
        helper.assertTrue(light.move(Graph.Input.HEAVY).isEmpty(), "v2 omitted heavy");
        helper.succeed();
    }

    private static Optional<Weapon> select(Weapon weapon, RegistryAccess data) {
        return weapon.whole(
                data, () -> List.of(ResourceLocation.parse("slop_combat:passing_cut")), false);
    }

    private static void refused(
            GameTestHelper helper, Weapon weapon, RegistryAccess data, String name) {
        var result = select(weapon, data).orElseThrow();
        var reason = result.refusal().orElseThrow();
        helper.assertTrue(
                reason.contains(name)
                        && reason.contains("style " + weapon.id())
                        && reason.contains("twins-2"),
                reason);
        for (var input : Graph.Input.values())
            helper.assertTrue(result.move(input).isEmpty(), reason);
    }

    private static Profile profile(List<ResourceLocation> required) {
        var binding =
                new Profile.Binding(
                        STYLE,
                        STYLE,
                        SWORD,
                        Optional.of(SWORD),
                        STYLE,
                        required,
                        Map.of(),
                        List.of());
        var one = new Profile.Budget(1, 1, 1, 1, 1, 1, 1);
        var blow = new Profile.Stroke(Graph.Side.MAIN, "edge", "blade", Optional.empty(), one);
        var node =
                new Profile.Node(
                        new Profile.Motion(STYLE, 0, 0, 0, 0),
                        List.of(),
                        List.of(),
                        one,
                        Map.of("shoulder", blow),
                        Optional.empty());
        return new Profile(
                2, Optional.of(new Profile.Companion(binding, Map.of("shoulder", node))));
    }

    private static <T> RegistryAccess replace(
            RegistryAccess data,
            ResourceKey<Registry<Loaded<T>>> key,
            Map<ResourceLocation, T> entries) {
        var registry = new MappedRegistry<>(key, Lifecycle.stable());
        entries.forEach((id, value) ->
                registry.register(
                        ResourceKey.create(key, id),
                        new Loaded<>(Optional.of(value), ""),
                        RegistrationInfo.BUILT_IN));
        return new RegistryAccess.ImmutableRegistryAccess(
                Stream.concat(
                        data.registries().filter(entry -> !entry.key().equals(key)),
                        Stream.of(new RegistryAccess.RegistryEntry<>(key, registry.freeze()))));
    }
}
