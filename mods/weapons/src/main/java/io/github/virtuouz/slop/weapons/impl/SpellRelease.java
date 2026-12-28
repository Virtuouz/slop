package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DualWield;
import io.github.virtuouz.slop.core.api.gear.Volley;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One cue per release. The client never has to guess which weapon landed the hit. */
public record SpellRelease(
        Kind kind,
        int owner,
        int target,
        Vec3 center,
        Vec3 forward,
        boolean left,
        ItemStack weapon,
        int ticks,
        float radius,
        float fed,
        List<Vec3> points)
        implements CustomPacketPayload {
    public enum Kind {
        ECHO,
        LIGHT,
        FIRE,
        BITE
    }

    public static final Type<SpellRelease> TYPE = new Type<>(SpellActions.id("release"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SpellRelease> CODEC =
            StreamCodec.of(
                    (buf, cue) -> {
                        buf.writeEnum(cue.kind);
                        buf.writeVarInt(cue.owner);
                        buf.writeVarInt(cue.target);
                        buf.writeVec3(cue.center);
                        buf.writeVec3(cue.forward);
                        buf.writeBoolean(cue.left);
                        ItemStack.OPTIONAL_STREAM_CODEC.encode(buf, cue.weapon);
                        buf.writeVarInt(cue.ticks);
                        buf.writeFloat(cue.radius);
                        buf.writeFloat(cue.fed);
                        buf.writeCollection(cue.points, FriendlyByteBuf::writeVec3);
                    },
                    buf ->
                            new SpellRelease(
                                    buf.readEnum(Kind.class),
                                    buf.readVarInt(),
                                    buf.readVarInt(),
                                    buf.readVec3(),
                                    buf.readVec3(),
                                    buf.readBoolean(),
                                    ItemStack.OPTIONAL_STREAM_CODEC.decode(buf),
                                    buf.readVarInt(),
                                    buf.readFloat(),
                                    buf.readFloat(),
                                    buf.readList(FriendlyByteBuf::readVec3)));

    @Override
    public Type<SpellRelease> type() {
        return TYPE;
    }

    static void send(
            Kind kind,
            ServerPlayer owner,
            LivingEntity target,
            int ticks,
            double radius,
            double fed,
            List<Vec3> points) {
        ItemStack held =
                Volley.weapon(owner)
                        .or(() -> DualWield.striking(owner))
                        .orElseGet(owner::getMainHandItem);
        boolean off = held == owner.getInventory().offhand.getFirst();
        boolean left = (owner.getMainArm() == HumanoidArm.LEFT) != off;
        ItemStack weapon = ItemStack.EMPTY;
        if (kind == Kind.ECHO) {
            // Only the model's inputs, never arbitrary components from a player's inventory.
            weapon = new ItemStack(held.getItem());
            weapon.set(WeaponComponent.TYPE, held.get(WeaponComponent.TYPE));
            weapon.set(WeaponComponent.SIZE, held.get(WeaponComponent.SIZE));
        }
        Vec3 at = target.getBoundingBox().getCenter();
        var cue =
                new SpellRelease(
                        kind,
                        owner.getId(),
                        target.getId(),
                        at,
                        SpellShapes.forward(owner, target),
                        left,
                        weapon,
                        ticks,
                        (float) radius,
                        (float) fed,
                        kind == Kind.LIGHT ? SpellShapes.crystals(owner, off).points() : points);
        for (ServerPlayer viewer : PlayerLookup.around(owner.serverLevel(), at, 32)) {
            if (ServerPlayNetworking.canSend(viewer, TYPE)) {
                ServerPlayNetworking.send(viewer, cue);
            }
        }
    }
}
