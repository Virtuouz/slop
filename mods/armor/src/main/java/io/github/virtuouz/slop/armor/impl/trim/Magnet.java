package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.armor.mixin.ItemEntityAccessor;
import io.github.virtuouz.slop.core.api.combat.Held;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Items on the ground come to the wearer, who picks them up as always. */
public record Magnet(List<Double> blocks) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("pull_items");
    static final MapCodec<Magnet> CODEC =
            TrimRules.steps("blocks", 0, 32).fieldOf("blocks").xmap(Magnet::new, Magnet::blocks);

    private static final int SEARCH = 10;
    // The players' games fly an item on by themselves until they hear more.
    private static final int STEER = 5;
    private static final int MOST = 64;
    private static final double SPEED = 0.45;
    // What an item falls in a tick, on average over the time between two pushes.
    private static final double FALL = 0.12;

    private record Pulled(ItemEntity item, boolean toEyes) {}

    private static final Map<UUID, List<Pulled>> PULLED = new HashMap<>();

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(RuleText.number(blocks, step));
    }

    static void tick(ServerPlayer player, int turn) {
        if (turn % STEER != 0) {
            return;
        }
        double reach = reach(player);
        if (reach <= 0) {
            PULLED.remove(player.getUUID());
            return;
        }
        if (turn % SEARCH == 0) {
            PULLED.put(player.getUUID(), search(player, reach));
        }
        for (Pulled pulled : PULLED.getOrDefault(player.getUUID(), List.of())) {
            if (pulled.item.isAlive() && pulled.item.level() == player.level()) {
                pull(pulled, player);
            }
        }
    }

    private static double reach(ServerPlayer player) {
        if (!player.isAlive()
                || player.isSpectator()
                || player.isShiftKeyDown()
                || Held.is(player)) {
            return 0;
        }
        return Trims.rule(player, Magnet.class)
                .map(magnet -> magnet.rule().blocks.get(magnet.step() - 1))
                .orElse(0.0);
    }

    private static List<Pulled> search(ServerPlayer player, double reach) {
        List<Pulled> found = new ArrayList<>();
        Vec3 middle = middle(player);
        for (ItemEntity item :
                player.level()
                        .getEntitiesOfClass(
                                ItemEntity.class,
                                player.getBoundingBox().inflate(reach),
                                each ->
                                        each.distanceToSqr(middle) <= reach * reach
                                                && mayTake(player, each)
                                                && !closerToAnother(player, each))) {
            if (found.size() >= MOST) {
                break;
            }
            // Through a wall it would only press against it.
            if (free(item, middle)) {
                found.add(new Pulled(item, false));
            } else if (free(item, player.getEyePosition())) {
                found.add(new Pulled(item, true));
            }
        }
        return found;
    }

    private static boolean mayTake(ServerPlayer player, ItemEntity item) {
        ItemEntityAccessor access = (ItemEntityAccessor) item;
        UUID owner = access.slopArmor$target();
        if (item.hasPickUpDelay() || owner != null && !owner.equals(player.getUUID())) {
            return false;
        }
        // What a player threw stays where they wanted it. A piglin's or an allay's gift is fine.
        if (access.slopArmor$thrower() != null) {
            Entity thrower = item.getOwner();
            if (thrower == null || thrower instanceof Player) {
                return false;
            }
        }
        Inventory inventory = player.getInventory();
        return inventory.getFreeSlot() >= 0
                || inventory.getSlotWithRemainingSpace(item.getItem()) >= 0;
    }

    /** Two wearers don't tear at one item. */
    private static boolean closerToAnother(ServerPlayer player, ItemEntity item) {
        double own = item.distanceToSqr(player);
        for (ServerPlayer other : player.serverLevel().players()) {
            if (other != player && item.distanceToSqr(other) < own) {
                double reach = reach(other);
                if (reach > 0
                        && item.distanceToSqr(middle(other)) <= reach * reach
                        && mayTake(other, item)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean free(ItemEntity item, Vec3 to) {
        return item.level()
                        .clip(
                                new ClipContext(
                                        item.position().add(0, item.getBbHeight() / 2, 0),
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        item))
                        .getType()
                == HitResult.Type.MISS;
    }

    private static Vec3 middle(ServerPlayer player) {
        return player.position().add(0, player.getBbHeight() / 2, 0);
    }

    private static void pull(Pulled pulled, ServerPlayer player) {
        ItemEntity item = pulled.item;
        Vec3 way =
                (pulled.toEyes ? player.getEyePosition() : middle(player))
                        .subtract(item.position());
        double speed = Math.min(SPEED, way.length() / STEER);
        item.setDeltaMovement(way.normalize().scale(speed).add(0, FALL, 0));
        // Told to everyone who sees it now, not only at the item's next turn.
        item.hasImpulse = true;
    }

    static void forget(ServerPlayer player) {
        PULLED.remove(player.getUUID());
    }

    static void clear() {
        PULLED.clear();
    }
}
