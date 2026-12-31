package io.github.virtuouz.slop.combat.impl.move;

import com.mojang.datafixers.util.Function3;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.data.CombatData;
import io.github.virtuouz.slop.combat.impl.data.Loaded;
import io.github.virtuouz.slop.combat.impl.data.WeaponEntry;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.core.api.combat.MoveView;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import net.fabricmc.fabric.api.event.registry.DynamicRegistries;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** Grip at zero, blade along +Z. Section points are in blocks at the base length. */
public record Calibration(double min, double base, double max, Map<String, List<Vec3>> sections) {
    public static final ResourceKey<Registry<Loaded<Calibration>>> KEY =
            ResourceKey.createRegistryKey(ResourceLocation.parse("slop_combat:calibration"));
    static final Codec<Calibration> CODEC =
            Codecs.record(
                    b ->
                            b.group(
                                            Codecs.field("min", .01, 32)
                                                    .fieldOf("min")
                                                    .forGetter(Calibration::min),
                                            Codecs.field("base", .01, 32)
                                                    .fieldOf("base")
                                                    .forGetter(Calibration::base),
                                            Codecs.field("max", .01, 32)
                                                    .fieldOf("max")
                                                    .forGetter(Calibration::max),
                                            Codec.unboundedMap(Codecs.NAME, Vec3.CODEC.listOf())
                                                    .fieldOf("sections")
                                                    .forGetter(Calibration::sections))
                                    .apply(b, Calibration::new),
                    Calibration::problem);

    private String problem() {
        if (min > base || max < base || min / base < .1 || max / base > 4)
            return "invalid length range";
        for (var entry : sections.entrySet()) {
            var points = entry.getValue();
            if (points.size() < 2
                    || points.size() > 9
                    || points.stream().anyMatch(p -> !(p.length() <= base)))
                return "invalid section " + entry.getKey();
        }
        return null;
    }

    static void register() {
        DynamicRegistries.registerSynced(KEY, Loaded.codec(CODEC));
        Function3<RegistryAccess, ItemStack, LivingEntity, OptionalDouble> length =
                Calibration::visible;
        FabricLoader.getInstance().getObjectShare().put("slop_combat:blade_length", length);
    }

    public static Optional<Calibration> find(RegistryAccess data, ResourceLocation id) {
        return data.registry(KEY).flatMap(r -> r.getOptional(id)).flatMap(Loaded::value);
    }

    private static OptionalDouble visible(
            RegistryAccess data, ItemStack stack, @Nullable LivingEntity holder) {
        if (stack.isEmpty()) return OptionalDouble.empty();
        // The visit pins both hands. Spectators can receive it before the equipment update.
        if (holder != null && MoveView.of(holder).orElse(null) instanceof Seen seen) {
            var run = seen.run();
            var rules = run.plan().profile().rules();
            if (rules.isEmpty()) return OptionalDouble.empty();
            var binding = rules.get().binding();
            boolean off = stack == holder.getOffhandItem();
            if (off || stack == holder.getMainHandItem()) {
                var id = off ? binding.off() : Optional.of(binding.main());
                double scale = off ? run.ask().offLength() : run.ask().mainLength();
                return id.flatMap(key -> find(data, key))
                        .map(c -> OptionalDouble.of(c.base * scale))
                        .orElseGet(OptionalDouble::empty);
            }
        }
        // A legacy weapon can borrow swings while keeping its own calibrated dimensions.
        var entry = CombatData.calibrated(data, stack);
        if (entry.isPresent()
                && Overrides.current().item(stack).moveset().isEmpty()
                && CombatData.moveset(data, entry.get().moveset())
                        .filter(m -> m.moves().isEmpty())
                        .isPresent()) {
            return entry.flatMap(WeaponEntry::calibration)
                    .flatMap(key -> find(data, key))
                    .map(c -> OptionalDouble.of(c.length(stack)))
                    .orElseGet(OptionalDouble::empty);
        }
        if (data.registry(MoveData.PROFILES).filter(r -> r.size() > 0).isEmpty())
            return OptionalDouble.empty();
        return Movesets.of(data, stack)
                .flatMap(style -> style.moveset().moves())
                .filter(moves -> MoveData.declared(data, moves.light()))
                .flatMap(moves -> MoveData.plan(data, moves.light()))
                .flatMap(plan -> plan.profile().rules())
                .flatMap(rules -> find(data, rules.binding().main()))
                .map(c -> OptionalDouble.of(c.length(stack)))
                .orElseGet(OptionalDouble::empty);
    }

    /** Only the item's own additive reach travels with it, including in the other hand. */
    public double length(ItemStack stack) {
        if (min == max) return base;
        double[] extra = {0};
        stack.forEachModifier(
                EquipmentSlot.MAINHAND,
                (attribute, modifier) -> {
                    if (attribute.equals(Attributes.ENTITY_INTERACTION_RANGE)
                            && modifier.operation() == AttributeModifier.Operation.ADD_VALUE)
                        extra[0] += modifier.amount();
                });
        return Math.clamp(base + extra[0], min, max);
    }

    static DataResult<Plan.Bundle> check(RegistryAccess data, Plan.Bundle bundle) {
        for (var plan : bundle.plans().values()) {
            var rules = plan.profile().rules().orElseThrow();
            var binding = rules.binding();
            for (var side : Graph.Side.values()) {
                var id = side == Graph.Side.MAIN ? Optional.of(binding.main()) : binding.off();
                if (id.isEmpty()) continue;
                var found = find(data, id.get());
                String where = "calibration/" + id.get() + " for " + plan.id() + " ";
                if (found.isEmpty()) return DataResult.error(() -> where + "missing or invalid");
                var c = found.get();
                for (var node : plan.graph().nodes().entrySet()) {
                    for (var blow : node.getValue().blows()) {
                        var stroke = rules.nodes().get(node.getKey()).blows().get(blow.id());
                        if (stroke.hand() != side) continue;
                        String field = where + node.getKey() + "." + blow.id();
                        var edge = c.sections.get(stroke.surface());
                        if (!plan.edge(blow).equals(edge)
                                || !c.sections.containsKey(stroke.solid()))
                            return DataResult.error(() -> field + " section mismatch");
                        // Length measures the tip along +Z. A broad face can extend sideways.
                        for (Volume box : stroke.volumes()) {
                            if (box.max().z > c.base)
                                return DataResult.error(
                                        () -> field + " box beyond calibrated length");
                        }
                        // Sweep accepts another 1/64 block. Check even the shortest model.
                        if (edge.stream()
                                .anyMatch(p ->
                                        p.length() * c.min / c.base + blow.radius() + 1.0 / 64
                                                > c.min))
                            return DataResult.error(() -> field + " extends past the tip");
                    }
                }
            }
        }
        return DataResult.success(bundle);
    }
}
