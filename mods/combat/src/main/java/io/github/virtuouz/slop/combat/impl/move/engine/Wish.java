package io.github.virtuouz.slop.combat.impl.move.engine;

import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.ShieldRules;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.combat.impl.dual.HandSwap;
import io.github.virtuouz.slop.combat.impl.move.Ask;
import io.github.virtuouz.slop.combat.impl.move.Calibration;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.move.Plan;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;

/** Makes a player's {@link Ask}, the same on the server and in the player's game. */
public final class Wish {
    /** Vanilla's reach for entities. What a weapon has beyond it makes its edge longer. */
    private static final double PLAIN_REACH = 3;

    /** So near above the ground, as on the way down stairs, nobody is in the air. */
    private static final double NEAR_GROUND = 0.6;

    /** What vanilla adds in creative mode. No blade grows by that. */
    private static final ResourceLocation CREATIVE =
            ResourceLocation.withDefaultNamespace("creative_mode_entity_range");

    private Wish() {}

    /**
     * What the player's weapon does from its beginning, or empty if it has no move for that.
     *
     * @param held the movement keys at the press
     * @param rolled whether a roll ended a moment ago and nothing used it yet
     * @param blocked the same for a perfect block
     */
    public static Optional<Ask> of(
            Player player, Graph.Input input, Steering held, boolean rolled, boolean blocked) {
        return Weapon.of(player)
                .flatMap(weapon -> weapon.move(input))
                .flatMap(move -> of(player, move, held, rolled, blocked));
    }

    /**
     * The same for any move with what the player holds, such as an ability's. Empty if there is no
     * such move.
     */
    public static Optional<Ask> of(
            Player player, ResourceLocation move, Steering held, boolean rolled, boolean blocked) {
        Optional<DualWielding.Pair> pair = DualWielding.of(player);
        double speed =
                pair.map(DualWielding.Pair::speed)
                        .orElseGet(() -> player.getAttributeValue(Attributes.ATTACK_SPEED));
        double creative = creative(player);
        double main = player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE) - creative;
        double off =
                pair.isEmpty()
                        ? PLAIN_REACH
                        : HandSwap.swappedValue(player, Attributes.ENTITY_INTERACTION_RANGE)
                                - creative;
        return MoveData.plan(player.level().registryAccess(), move)
                .map(plan ->
                        new Ask(
                                move,
                                speed,
                                length(player, plan, Graph.Side.MAIN, main - PLAIN_REACH),
                                length(player, plan, Graph.Side.OFF, off - PLAIN_REACH),
                                player.getMainArm() == HumanoidArm.LEFT,
                                entry(player, plan, rolled, blocked),
                                held,
                                io.github.virtuouz.slop.core.api.combat.MoveDriver.Entry.NONE,
                                ShieldRules.equipped(player) ? ShieldRules.tempo() : 1));
    }

    // Only graphs with crowd or boss variants need to inspect the opening space.
    private static Set<Graph.From> entry(
            Player player, Plan plan, boolean rolled, boolean blocked) {
        var result = from(player, rolled, blocked);
        if (plan.graph().ways().stream()
                .noneMatch(way ->
                        way.from()
                                .filter(f -> f == Graph.From.BOSS || f == Graph.From.CROWD)
                                .isPresent())) return result;
        int count = 0;
        for (var target :
                player.level()
                        .getEntitiesOfClass(
                                LivingEntity.class, player.getBoundingBox().inflate(3))) {
            if (target == player
                    || !target.isAlive()
                    || !Targets.sweptUp(player, target)
                    || player.getLookAngle().dot(target.position().subtract(player.position())) <= 0
                    || !player.hasLineOfSight(target)) continue;
            if (Harm.isBoss(target)) result.add(Graph.From.BOSS);
            if (++count >= 2) result.add(Graph.From.CROWD);
        }
        return result;
    }

    private static double creative(Player player) {
        AttributeInstance range = player.getAttribute(Attributes.ENTITY_INTERACTION_RANGE);
        AttributeModifier modifier = range == null ? null : range.getModifier(CREATIVE);
        return modifier == null ? 0 : modifier.amount();
    }

    private static double length(Player player, Plan plan, Graph.Side side, double more) {
        if (plan.profile().rules().isEmpty()) return length(plan, side, more);
        var binding = plan.profile().rules().get().binding();
        boolean main = side == Graph.Side.MAIN;
        var id = main ? Optional.of(binding.main()) : binding.off();
        if (id.isEmpty()) return 1;
        var c = Calibration.find(player.registryAccess(), id.get()).orElseThrow();
        return c.length(main ? player.getMainHandItem() : player.getOffhandItem()) / c.base();
    }

    /** The factor that makes a hand's longest edge so many blocks longer. */
    static double length(Plan plan, Graph.Side side, double more) {
        double tip =
                plan.graph().nodes().values().stream()
                        .flatMap(node ->
                                node.blows().stream().filter(blow -> plan.side(node, blow) == side))
                        .flatMap(blow -> plan.edge(blow).stream())
                        .mapToDouble(point -> point.z)
                        .max()
                        .orElse(0);
        return tip <= 0 ? 1 : (tip + more) / tip;
    }

    static Set<Graph.From> from(Player player, boolean rolled, boolean blocked) {
        EnumSet<Graph.From> from = EnumSet.noneOf(Graph.From.class);
        if (rolled) {
            from.add(Graph.From.ROLL);
        }
        if (blocked) {
            from.add(Graph.From.PERFECT_BLOCK);
        }
        if (player.isShiftKeyDown()) from.add(Graph.From.CROUCH);
        if (player.isPassenger()) {
            return from;
        }
        if (player.onGround()
                || !player.level()
                        .noBlockCollision(
                                player,
                                player.getBoundingBox().expandTowards(0, -NEAR_GROUND, 0))) {
            from.add(Graph.From.GROUND);
            if (player.isSprinting()) {
                from.add(Graph.From.SPRINT);
            }
        } else if (!player.isInWater()
                && !player.isInLava()
                && !player.onClimbable()
                && !player.isFallFlying()
                && !player.getAbilities().flying) {
            from.add(Graph.From.AIR);
        }
        return from;
    }
}
