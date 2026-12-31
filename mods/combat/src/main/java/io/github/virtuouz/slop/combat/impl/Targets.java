package io.github.virtuouz.slop.combat.impl;

import io.github.virtuouz.slop.combat.api.HitShape;
import io.github.virtuouz.slop.combat.impl.move.engine.Recovery;
import io.github.virtuouz.slop.core.api.combat.CombatOnly;
import io.github.virtuouz.slop.core.api.combat.EnemyHitboxes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What a swing can hit, asked the same way by the server and the player's game. */
public final class Targets {
    /** Vanilla's reach for entities, which the movesets' shapes are made for. */
    private static final double PLAIN_REACH = 3;

    private Targets() {}

    /** The shape, longer or shorter if something changed the attacker's reach. */
    public static HitShape reaching(Player attacker, HitShape shape) {
        return reaching(attacker.entityInteractionRange(), shape);
    }

    public static HitShape reaching(double reach, HitShape shape) {
        double more = reach - PLAIN_REACH;
        return more == 0 ? shape : shape.longer(Math.max(more, 0.5 - shape.range()));
    }

    /** Whether the attacker could attack it at all. */
    public static boolean attackable(Player attacker, Entity target) {
        return target != attacker
                && !target.isRemoved()
                && !target.isSpectator()
                && target.isPickable()
                && target.isAttackable()
                && !(target instanceof LivingEntity living && !living.isAlive());
    }

    /**
     * Whether a swing takes it along: enemies, other players and hitboxes standing in for a mob.
     * Everything else, such as villagers, animals, golems, armor stands, boats, one's own pets and
     * allies, is only hit when aimed at, so that a wide swing breaks and hurts nothing by accident.
     */
    public static boolean sweptUp(Player attacker, Entity target) {
        boolean meant =
                target instanceof Player
                        // Hitboxes standing in for a mob, ours or another mod's.
                        || target instanceof Interaction
                        || enemy(target);
        return meant
                && attackable(attacker, target)
                && !attacker.isAlliedTo(target)
                && !attacker.isPassengerOfSameVehicle(target)
                && !(target instanceof Player other && !attacker.canHarmPlayer(other))
                && !(target instanceof OwnableEntity pet
                        && attacker.getUUID().equals(pet.getOwnerUUID()));
    }

    /**
     * Whether it is a monster, or a mob that is attacking. Neutral monsters such as endermen only
     * count while they attack. Golems never do: one fighting beside the player is attacking too.
     * Only asks what the player's game also knows. A swing takes enemies along.
     */
    public static boolean enemy(Entity target) {
        // Another mob's hitbox, such as a part of a long boss.
        if (target instanceof EnderDragonPart || EnemyHitboxes.is(target)) {
            return true;
        }
        if (!(target instanceof Mob mob)
                || target instanceof AbstractGolem && !(target instanceof Enemy)) {
            return false;
        }
        boolean always =
                target instanceof Enemy
                        && !(target instanceof NeutralMob)
                        // Leaves players in gold alone.
                        && !(target instanceof Piglin);
        return always || mob.isAggressive();
    }

    /** Only items that can mine need to check for enemies in the way. */
    public static boolean mines(Player attacker, HitShape shape) {
        return !(attacker.getMainHandItem().getItem() instanceof CombatOnly)
                && in(attacker, reaching(attacker, shape)).stream().noneMatch(Targets::enemy);
    }

    /** Whether no block is between the eyes and at least one of a few points of the box. */
    public static boolean visible(Entity attacker, Vec3 eyes, AABB box) {
        Vec3 center = box.getCenter();
        List<Vec3> points =
                List.of(
                        new Vec3(
                                Math.clamp(eyes.x, box.minX, box.maxX),
                                Math.clamp(eyes.y, box.minY, box.maxY),
                                Math.clamp(eyes.z, box.minZ, box.maxZ)),
                        center,
                        new Vec3(center.x, box.maxY - 0.1, center.z));
        return box.contains(eyes)
                || points.stream()
                        .anyMatch(point ->
                                attacker.level()
                                                .clip(
                                                        new ClipContext(
                                                                eyes,
                                                                point,
                                                                ClipContext.Block.COLLIDER,
                                                                ClipContext.Fluid.NONE,
                                                                attacker))
                                                .getType()
                                        == HitResult.Type.MISS);
    }

    /** Everything the shape takes along that the attacker can see, the nearest first. */
    public static List<Entity> in(Player attacker, HitShape shape) {
        return in(attacker, shape, Recovery::parts);
    }

    public static List<Entity> in(
            Player attacker, HitShape shape, Function<Entity, List<AABB>> parts) {
        Vec3 eyes = attacker.getEyePosition();
        double around = shape.range() + 4;
        AABB search = attacker.getBoundingBox().inflate(around);
        var candidates =
                new ArrayList<>(
                        attacker.level()
                                .getEntities(
                                        attacker, search, target -> sweptUp(attacker, target)));
        for (Player player : attacker.level().players()) {
            if (!search.intersects(player.getBoundingBox())
                    && sweptUp(attacker, player)
                    && parts.apply(player).size() > 1) candidates.add(player);
        }
        return candidates.stream()
                .filter(target ->
                        parts.apply(target).stream()
                                .anyMatch(box ->
                                        shape.hits(
                                                        eyes,
                                                        attacker.getYRot(),
                                                        attacker.getXRot(),
                                                        box)
                                                && visible(attacker, eyes, box)))
                .sorted(Comparator.comparingDouble(attacker::distanceToSqr))
                .toList();
    }
}
