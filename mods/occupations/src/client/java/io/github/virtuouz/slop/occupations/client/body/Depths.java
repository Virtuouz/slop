package io.github.virtuouz.slop.occupations.client.body;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.client.mixin.ArmorLayerAccess;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * How deep a piece of armor is, whichever mod draws it: it is drawn once on a figure that nobody
 * sees, and its faces are measured. Once for each kind of piece, until the resources are loaded
 * anew.
 */
final class Depths {
    private static final EquipmentSlot[] SLOTS = {
        EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };
    private static final int[] BITS = {Fit.HELMET, Fit.CHESTPLATE, Fit.LEGGINGS, Fit.BOOTS};

    /** The game's own chestplates are a pixel thick. */
    private static final float VANILLA = 3;

    // Where the rays go, in pixels from the neck: to the left, and down.
    private static final float[][] LIPS = {{0, -2}, {1.2F, -2}, {0, -1}};
    private static final float[][] SPINE = {
        {0, 2}, {0, 6}, {-2.5F, 4}, {2.5F, 4}, {-2.5F, 9}, {0, 10}
    };
    private static final float[][] CHEST = {{0, 3}, {-2, 5}, {0, 7}, {2, 9}, {0, 10}};
    private static final float[][] THIGHS = {{-3, 15}, {3, 15}};

    /** Cloth of our own would hang here, behind leggings. */
    private static final float BEHIND = 3.2F;

    /** Far enough away that only the near side is drawn, by whoever leaves out the other. */
    private static final float AWAY = 32;

    private static final int KEEP = 512;

    /** A stack as a key: wear changes nothing about its shape. */
    private record Kind(ItemStack stack) {
        static Kind of(ItemStack stack) {
            ItemStack plain = stack.copyWithCount(1);
            plain.remove(DataComponents.DAMAGE);
            return new Kind(plain);
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Kind kind
                    && ItemStack.isSameItemSameComponents(stack, kind.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    private final Map<ItemStack, Fit> byStack = new WeakHashMap<>();
    private final Map<Kind, Fit> byKind = new HashMap<>();
    private final Figure figure = new Figure();
    private final ArmorLayerAccess layer;
    private final Plain plain = new Plain();
    private int measured;

    Depths(ModelManager models) {
        layer = (ArmorLayerAccess) new HumanoidArmorLayer<>(figure, plain, plain, models);
    }

    /** What a mob wears, all of it together. */
    Fit of(LivingEntity wearer) {
        Fit fit = Fit.BARE;
        for (int i = 0; i < SLOTS.length; i++) {
            ItemStack stack = wearer.getItemBySlot(SLOTS[i]);
            if (stack.getItem() instanceof ArmorItem armor
                    && armor.getEquipmentSlot() == SLOTS[i]) {
                Fit piece = byStack.get(stack);
                if (piece == null) {
                    if (byKind.size() >= KEEP) {
                        byKind.clear();
                    }
                    int slot = i;
                    piece =
                            byKind.computeIfAbsent(
                                    Kind.of(stack), kind -> measure(wearer.level(), kind, slot));
                    byStack.put(stack, piece);
                }
                fit = fit.with(piece);
            }
        }
        return fit;
    }

    /** How many pieces were measured so far. */
    int measured() {
        return measured;
    }

    private Fit measure(Level level, Kind kind, int slot) {
        measured++;
        Fit nothing = new Fit(BITS[slot], 0, Fit.SKIN, -Fit.SKIN);
        try {
            // Only this figure is asked, never the mob: it stands before the camera, so everybody
            // draws the piece in full.
            ArmorStand stand = new ArmorStand(level, 0, 0, 0);
            stand.setPos(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
            stand.setItemSlot(SLOTS[slot], kind.stack());
            plain.drawn = false;
            Rays front = draw(stand, SLOTS[slot], AWAY);
            if (plain.drawn || front.isEmpty()) {
                return SLOTS[slot] == EquipmentSlot.CHEST
                        ? new Fit(BITS[slot], 0, VANILLA, -VANILLA)
                        : nothing;
            }
            return measure(slot, front, draw(stand, SLOTS[slot], -AWAY)).rounded();
        } catch (RuntimeException e) {
            SlopOccupations.LOGGER.error("Can't tell how deep {} is", kind.stack(), e);
            return nothing;
        }
    }

    private static Fit measure(int slot, Rays front, Rays behind) {
        int bits = BITS[slot];
        float snout = 0;
        float back = Fit.SKIN;
        float chest = -Fit.SKIN;
        switch (SLOTS[slot]) {
            case HEAD -> {
                float[] lips = depths(front, LIPS, false);
                boolean closed = true;
                for (float lip : lips) {
                    closed &= lip < Fit.MOUTH;
                    snout = Math.min(snout, Float.isNaN(lip) ? 0 : lip);
                }
                if (closed) {
                    bits |= Fit.CLOSED;
                } else {
                    snout = 0;
                }
            }
            case CHEST -> {
                for (float depth : depths(behind, SPINE, true)) {
                    back = Float.isNaN(depth) ? back : Math.max(back, depth);
                }
                for (float depth : depths(front, CHEST, false)) {
                    chest = Float.isNaN(depth) ? chest : Math.min(chest, depth);
                }
            }
            case LEGS -> {
                for (float depth : depths(behind, THIGHS, true)) {
                    if (depth > BEHIND) {
                        bits |= Fit.CLOTH;
                    }
                }
            }
            default -> {}
        }
        return new Fit(bits, snout, back, chest);
    }

    /** In pixels from the neck. */
    private static float[] depths(Rays rays, float[][] points, boolean back) {
        float[] depths = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            float z = rays.meet(points[i][0] / 16, points[i][1] / 16, back);
            depths[i] = (z - (back ? -AWAY : AWAY)) * 16;
        }
        return depths;
    }

    private Rays draw(ArmorStand stand, EquipmentSlot slot, float away) {
        Rays rays = new Rays();
        PoseStack pose = new PoseStack();
        pose.translate(0, 0, away);
        layer.slop_occupations$piece(
                pose,
                // What glows or glints lies on the same faces.
                type -> rays,
                stand,
                slot,
                LightTexture.FULL_BRIGHT,
                plain);
        return rays;
    }

    /** Tells that the game draws the piece itself, whose depth is known. */
    private static final class Plain extends HumanoidModel<LivingEntity> {
        private boolean drawn;

        private Plain() {
            super(WorkerModel.bones());
        }

        @Override
        public void renderToBuffer(
                PoseStack pose, VertexConsumer out, int light, int overlay, int color) {
            drawn = true;
        }
    }

    /** It stands straight and never moves. */
    private static final class Figure
            implements RenderLayerParent<LivingEntity, HumanoidModel<LivingEntity>> {
        private final HumanoidModel<LivingEntity> model = new HumanoidModel<>(WorkerModel.bones());

        @Override
        public HumanoidModel<LivingEntity> getModel() {
            return model;
        }

        @Override
        public ResourceLocation getTextureLocation(LivingEntity wearer) {
            return SlopOccupations.id("none");
        }
    }
}
