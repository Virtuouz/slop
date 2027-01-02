package io.github.virtuouz.slop.combat.impl.weapon;

import io.github.virtuouz.slop.combat.mixin.LivingEntityAccessor;
import java.util.*;
import net.fabricmc.fabric.api.attachment.v1.*;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.Vec3;

/** Wearer and stack identity own the timer. A display has no inventory, pickup or second throw. */
public final class Torn {
    private record Key(LivingEntity body, EquipmentSlot slot) {}

    private static final Map<Key, Torn> pieces = new HashMap<>();
    private static final AttachmentType<Integer> MASK =
            AttachmentRegistry.create(
                    ResourceLocation.parse("slop_combat:torn"),
                    b -> b.syncWith(ByteBufCodecs.VAR_INT, AttachmentSyncPredicate.all()));
    private final Key key;
    private final ItemStack stack;
    private final Display.ItemDisplay copy;
    private final ServerLevel level;
    private final long start;
    private Vec3 velocity;
    private boolean restored;

    private Torn(Key key, Vec3 throwVelocity, ServerLevel level) {
        this.key = key;
        this.level = level;
        velocity = throwVelocity;
        start = level.getGameTime();
        stack = key.body.getItemBySlot(key.slot);
        copy =
                new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level) {
                    @Override
                    public boolean shouldBeSaved() {
                        return false;
                    }
                };
        copy.getSlot(0).set(stack.copyWithCount(1));
        copy.setPos(key.body.getEyePosition());
        level.addFreshEntity(copy);
    }

    public static boolean tear(LivingEntity body, EquipmentSlot slot, Vec3 velocity) {
        if (!(body.level() instanceof ServerLevel level)
                || !body.isAlive()
                || hidden(body, slot)
                || !Double.isFinite(velocity.lengthSqr())) return false;
        var stack = body.getItemBySlot(slot);
        if (stack.isEmpty()
                || !(slot.isArmor()
                        ? stack.getItem() instanceof ArmorItem
                        : stack.getItem() instanceof ShieldItem)) return false;
        var key = new Key(body, slot);
        var piece = new Torn(key, velocity, level);
        pieces.put(key, piece);
        body.setAttached(MASK, body.getAttachedOrElse(MASK, 0) | (1 << slot.ordinal()));
        if (body.getUseItem() == stack) body.stopUsingItem();
        piece.update();
        return true;
    }

    public static boolean hidden(LivingEntity body, EquipmentSlot slot) {
        return (body.getAttachedOrElse(MASK, 0) & (1 << slot.ordinal())) != 0;
    }

    public static boolean inactive(LivingEntity body, EquipmentSlot slot) {
        if (body.level().isClientSide() || !hidden(body, slot)) return false;
        Torn p = pieces.get(new Key(body, slot));
        return p != null
                && p.stack == body.getItemBySlot(slot)
                && p.level == body.level()
                && p.level.getGameTime() - p.start < 50;
    }

    private void update() {
        ((LivingEntityAccessor) key.body).slop_combat$updateEquipment();
    }

    private void end() {
        pieces.remove(key);
        copy.discard();
        var body = key.body;
        int mask = body.getAttachedOrElse(MASK, 0) & ~(1 << key.slot.ordinal());
        if (mask == 0) body.removeAttached(MASK);
        else body.setAttached(MASK, mask);
        if (!restored && !body.isRemoved() && body.isAlive()) update();
    }

    private void tick() {
        LivingEntity body = key.body;
        long age = level.getGameTime() - start;
        if (!body.isAlive()
                || body.isRemoved()
                || body.level() != level
                || age >= 100
                || stack.isEmpty()
                || stack != body.getItemBySlot(key.slot)) {
            end();
            return;
        }
        if (age >= 50 && !restored) {
            restored = true;
            update();
            body.playSound(net.minecraft.sounds.SoundEvents.ARMOR_EQUIP_IRON.value(), .5f, .7f);
            level.sendParticles(
                    net.minecraft.core.particles.ParticleTypes.ENCHANTED_HIT,
                    body.getX(),
                    body.getY(.65),
                    body.getZ(),
                    8,
                    .2,
                    .3,
                    .2,
                    .01);
        }
        if (velocity != Vec3.ZERO) {
            var end = copy.position().add(velocity);
            var result =
                    level.clip(
                            new net.minecraft.world.level.ClipContext(
                                    copy.position(),
                                    end,
                                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                                    net.minecraft.world.level.ClipContext.Fluid.NONE,
                                    copy));
            copy.setPos(result.getLocation());
            copy.setYRot(copy.getYRot() + 30);
            velocity =
                    result.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                            ? Vec3.ZERO
                            : velocity.scale(.98).add(0, -.08, 0);
        }
    }

    private static void clear(LivingEntity body) {
        for (var p : List.copyOf(pieces.values())) if (p.key.body == body) p.end();
    }

    public static void register() {
        ServerTickEvents.START_WORLD_TICK.register(world -> {
            for (var p : List.copyOf(pieces.values())) if (p.level == world) p.tick();
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((body, source) -> clear(body));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> clear(handler.player));
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(
                server -> List.copyOf(pieces.values()).forEach(Torn::end));
    }
}
