package io.github.virtuouz.slop.combat.impl.weapon.rapier;

import com.mojang.math.Transformation;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One full-bright, owner-local facet. Never added to the server's collision world. */
final class DuelLight {
    private Display.BlockDisplay facet;
    private float lastSize;

    void hide(ServerPlayer owner) {
        if (facet != null && owner.connection != null)
            owner.connection.send(new ClientboundRemoveEntitiesPacket(facet.getId()));
        facet = null;
    }

    void show(ServerPlayer owner, Vec3 point, boolean open, boolean pulse) {
        if (owner.connection == null) return;
        boolean spawn = facet == null;
        if (spawn) {
            facet = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, owner.level());
            facet.setBrightnessOverride(Brightness.FULL_BRIGHT);
            facet.setGlowingTag(true);
            facet.setPosRotInterpolationDuration(1);
            facet.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        }
        facet.setPos(point.x, point.y, point.z);
        float size = open ? (pulse ? .31f : .23f) : .15f;
        if (spawn || size != lastSize) {
            facet.setGlowColorOverride(open ? 0xe34328 : 0x76fcff);
            facet.setBlockState(
                    (open ? Blocks.REDSTONE_BLOCK : Blocks.DIAMOND_BLOCK).defaultBlockState());
            float h = open ? size * .57f : size;
            var rotation = new Quaternionf().rotateZ(open ? 0 : .7853982f);
            var center = new Vector3f(-size / 2, -h / 2, -.02f).rotate(rotation);
            facet.setTransformation(
                    new Transformation(center, rotation, new Vector3f(size, h, .04f), null));
            lastSize = size;
        }
        var out = owner.connection;
        if (spawn)
            out.send(
                    new ClientboundAddEntityPacket(
                            facet.getId(),
                            facet.getUUID(),
                            point.x,
                            point.y,
                            point.z,
                            0,
                            0,
                            EntityType.BLOCK_DISPLAY,
                            0,
                            Vec3.ZERO,
                            0));
        else out.send(new ClientboundTeleportEntityPacket(facet));
        var changed = facet.getEntityData().packDirty();
        if (changed != null) out.send(new ClientboundSetEntityDataPacket(facet.getId(), changed));
    }
}
