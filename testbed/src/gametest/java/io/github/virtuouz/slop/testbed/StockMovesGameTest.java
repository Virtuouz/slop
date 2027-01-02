package io.github.virtuouz.slop.testbed;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.api.StepWay;
import io.github.virtuouz.slop.combat.impl.ability.AbilityData;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Stand;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.combat.impl.move.engine.Wish;
import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** The actual assignments and pairs, with client clips from the combined class path. */
public final class StockMovesGameTest implements FabricGameTest {
    private final Map<ResourceLocation, Clip> clips = new HashMap<>();
    private final List<String> errors = new ArrayList<>();
    private final TreeSet<String> legacy = new TreeSet<>();
    private int pairs;
    private int nodes;

    @GameTest(template = EMPTY_STRUCTURE)
    public void swordSamplesUseTheEquippedGraph(GameTestHelper helper) throws IOException {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        try (var in = getClass().getResourceAsStream("/stand/combat.json")) {
            var jobs =
                    JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8))
                            .getAsJsonObject()
                            .getAsJsonObject("moves");
            for (String name : List.of("sword", "sword_heavy")) {
                var job = jobs.getAsJsonObject(name);
                var item =
                        BuiltInRegistries.ITEM.get(
                                ResourceLocation.parse(job.get("main").getAsString()));
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
                var actual = Weapon.of(player).orElseThrow();
                helper.assertTrue(
                        job.has("profile")
                                && actual.id().toString().equals(job.get("profile").getAsString()),
                        name + " must replay " + actual.id() + " instead of legacy keys");
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void stock(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var registries = player.registryAccess();
        errors.addAll(CombatData.problems(registries));
        var items =
                BuiltInRegistries.ITEM.stream()
                        .map(item -> item.getDefaultInstance())
                        .filter(stack -> Movesets.of(registries, stack).isPresent())
                        .toList();
        player.getAttribute(DualWielding.grip()).setBaseValue(1024);
        for (var main : items) {
            player.setItemInHand(InteractionHand.MAIN_HAND, main);
            player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            ((LivingEntityAccessor) player).slop_combat$updateEquipment();
            check(player, Movesets.of(registries, main).orElseThrow(), false);
            for (var off : items) {
                player.setItemInHand(InteractionHand.OFF_HAND, off.copy());
                ((LivingEntityAccessor) player).slop_combat$updateEquipment();
                DualWielding.of(player)
                        .ifPresent(pair -> {
                            pairs++;
                            check(player, pair.weapon(), true);
                        });
            }
        }
        var summary =
                items.size()
                        + " weapons, "
                        + pairs
                        + " pairs, "
                        + nodes
                        + " nodes, legacy "
                        + legacy;
        LoggerFactory.getLogger("stock-moves").info(summary);
        helper.assertTrue(pairs > 0 && nodes > 0, summary);
        helper.assertTrue(errors.isEmpty(), String.join("\n", errors));
        if (Boolean.getBoolean("slop.stockMoves")) helper.assertTrue(legacy.isEmpty(), summary);
        helper.succeed();
    }

    private void check(Player player, Movesets.Found found, boolean pair) {
        String loadout =
                player.getMainHandItem() + " / " + player.getOffhandItem() + " -> " + found.id();
        var moves = found.moveset().moves();
        if (!pair
                && found.id().toString().equals("slop_combat:sword")
                && (moves.isEmpty() || moves.get().heavy().isEmpty())) {
            errors.add(loadout + " lost a sword graph");
        }
        if (moves.isEmpty()) {
            legacy.add(pair ? "pairs" : found.id().toString());
        } else {
            var actual = Weapon.of(player);
            if (actual.isEmpty()
                    || !actual.get().id().equals(found.id())
                    || !actual.get().moves().equals(moves.get())) {
                errors.add(loadout + " fell back");
            }
            graph(player, loadout, moves.get().light(), pair);
            moves.get().heavy().ifPresent(id -> graph(player, loadout, id, pair));
        }
        var ra = player.registryAccess();
        for (var slot : AbilityData.slots(player)) {
            slot.flatMap(id -> AbilityData.ability(ra, id))
                    .flatMap(a -> a.move())
                    .ifPresent(id -> graph(player, loadout, id, false));
        }
    }

    private void graph(Player player, String loadout, ResourceLocation id, boolean paired) {
        var plan = MoveData.plan(player.registryAccess(), id);
        var ask = Wish.of(player, id, Steering.NONE, false, false);
        if (plan.isEmpty() || ask.isEmpty()) {
            errors.add(loadout + " missing " + id);
            return;
        }
        // A superset of all entries, links and landings. Never reuse the first node's clip.
        plan.get()
                .graph()
                .nodes()
                .forEach((name, node) -> {
                    nodes++;
                    try {
                        Run run =
                                Run.at(
                                        1,
                                        plan.get(),
                                        ask.get(),
                                        name,
                                        -1,
                                        StepWay.NONE,
                                        0,
                                        0,
                                        0,
                                        false);
                        checkNode(run, paired);
                    } catch (IOException | RuntimeException e) {
                        errors.add(loadout + " " + id + "/" + name + " " + node.clip() + " " + e);
                    }
                });
    }

    private void checkNode(Run run, boolean paired) throws IOException {
        Plan plan = run.plan();
        String name = run.node();
        Graph.Node node = run.part();
        var id = node.clip();
        Clip clip = clips.get(id);
        if (clip == null) {
            String path =
                    "/assets/" + id.getNamespace() + "/slop_combat/clip/" + id.getPath() + ".clip";
            try (var in = getClass().getResourceAsStream(path)) {
                if (in == null) throw new IOException("missing clip");
                clip = Clip.read(in.readAllBytes());
                // Every weapon at once would fill the test server's memory.
                if (clips.size() >= 32) clips.clear();
                clips.put(id, clip);
            }
        }
        double end =
                Math.max(node.from() + node.ticks(), node.rest().map(Graph.Span::end).orElse(0.0));
        if (clip.ticks() + 0.001 < end) throw new IllegalStateException("short clip");
        if (clip.take() == null) {
            if (Drawing.own(clip, node.from(), false) == null) {
                // One timed swing can drive multiple surfaces of a weapon
                // (head, haft and ground impact). Each still needs its own contact.
                if (plan.profile().version() != 2
                        || node.blows().isEmpty()
                        || node.blows().stream()
                                .anyMatch(blow ->
                                        blow.contact().isEmpty()
                                                || node.blows().stream()
                                                        .noneMatch(swing ->
                                                                swing.track().equals(blow.track())
                                                                        && swing.swing()
                                                                                .isPresent())))
                    throw new IllegalStateException("fallback own view");
            }
            Drawing.body(clip, plan, name, node.from(), false).solve(1, false, true);
        } else {
            // Package clips use the built-in first-person swings and measured joints.
            for (var blow : node.blows()) {
                if (node.thrown().isEmpty() && (blow.swing().isEmpty() || blow.contact().isEmpty()))
                    throw new IllegalStateException("missing timed swing " + blow.id());
            }
            for (boolean mirror : new boolean[] {false, true}) {
                var take = clip.take();
                var pose = take.pose(node.from(), mirror);
                if (!take.item(pose, node.from(), mirror).main().fist().isFinite())
                    throw new IllegalStateException("non-finite grip");
            }
        }
        for (var side : Graph.Side.values()) {
            if ((paired || side == Graph.Side.MAIN) && plan.track(name, side.track()) == null)
                throw new IllegalStateException("missing attachment " + side);
        }
        for (var blow : node.blows()) {
            var side = plan.side(node, blow);
            boolean thrown = node.thrown().filter(t -> t.track().equals(blow.track())).isPresent();
            // Plan.bind verifies strike and solid against the support manifest.
            // The pole-spin boot has its own measured path, outside both hands.
            boolean boot =
                    plan.profile().version() == 2
                            && blow.track().equals("boot")
                            && blow.edge().equals("boot")
                            && plan.track(name, blow.track()) != null;
            double time = run.time((blow.at().first() + blow.at().end()) / 2);
            var edge = run.edge(blow, new Stand(Vec3.ZERO, 0, 0), time);
            if (edge.isEmpty()
                    || edge.stream().anyMatch(p -> !Double.isFinite(p.lengthSqr()))
                    || (!thrown && !boot && !side.track().equals(blow.track()))
                    || (side == Graph.Side.OFF && !paired))
                throw new IllegalStateException("unattached edge " + blow.id());
        }
    }
}
