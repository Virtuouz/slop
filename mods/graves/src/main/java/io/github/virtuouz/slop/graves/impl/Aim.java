package io.github.virtuouz.slop.graves.impl;

import java.util.OptionalDouble;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Whether the use button is meant for a grave. In the game of a player with the mod a grave is
 * nothing the crosshair finds, so that blows and blocks go through it, and this is asked instead.
 */
public final class Aim {
    // A little wider than a block, so that grass or a cobweb around it doesn't catch the click.
    private static final double WIDTH = 1.1;
    private static final double HEIGHT = 1.6;

    private Aim() {}

    /**
     * How far away the player aims at a grave there, or nothing if they don't, or if something else
     * comes first. A sneaking player always means what is behind it, as with a chest.
     *
     * @param hit what the crosshair finds without the grave
     */
    public static OptionalDouble at(Player player, Vec3 grave, HitResult hit) {
        if (player.isSecondaryUseActive()) {
            return OptionalDouble.empty();
        }
        AABB box = AABB.ofSize(grave.add(0, HEIGHT / 2, 0), WIDTH, HEIGHT, WIDTH);
        Vec3 eyes = player.getEyePosition();
        Vec3 reach = eyes.add(player.getLookAngle().scale(player.entityInteractionRange()));
        Vec3 there = box.contains(eyes) ? eyes : box.clip(eyes, reach).orElse(null);
        if (there == null || first(player, eyes, box, there, hit)) {
            return OptionalDouble.empty();
        }
        return OptionalDouble.of(there.distanceTo(eyes));
    }

    private static boolean first(Player player, Vec3 eyes, AABB box, Vec3 there, HitResult hit) {
        boolean nearer = hit.getLocation().distanceToSqr(eyes) < there.distanceToSqr(eyes);
        if (hit instanceof EntityHitResult one) {
            // Whoever stands in the grave is meant before it.
            Entity entity = one.getEntity();
            return nearer || entity.getBoundingBox().intersects(box);
        }
        if (!nearer
                || !(hit instanceof BlockHitResult block)
                || hit.getType() == HitResult.Type.MISS) {
            return false;
        }
        // Grass in front of it is nothing anybody would use.
        return !player.level().getBlockState(block.getBlockPos()).canBeReplaced()
                || player.level()
                                .clip(
                                        new ClipContext(
                                                eyes,
                                                there,
                                                ClipContext.Block.COLLIDER,
                                                ClipContext.Fluid.NONE,
                                                player))
                                .getType()
                        != HitResult.Type.MISS;
    }
}
