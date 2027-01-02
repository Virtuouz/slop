package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import java.util.HashMap;
import java.util.Map;
import java.util.ServiceLoader;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Item and off-hand sockets after all pose blending. Loose items draw after the player. */
public abstract class DrawnChain {
    private static final Map<String, DrawnChain> types = new HashMap<>();
    private static final Map<Player, DrawnChain> frames = new HashMap<>();

    public static void register() {
        ServiceLoader.load(DrawnChain.class, DrawnChain.class.getClassLoader())
                .forEach(type -> types.put(type.item(), type));
        WorldRenderEvents.START.register(context -> frames.clear());
    }

    public static DrawnChain of(Player player) {
        if (player.getMainHandItem().isEmpty()) return null;
        var type =
                types.get(
                        BuiltInRegistries.ITEM
                                .getKey(player.getMainHandItem().getItem())
                                .toString());
        return type == null ? null : frames.computeIfAbsent(player, p -> type.frame());
    }

    protected abstract String item();

    protected abstract DrawnChain frame();

    abstract Clip opening();

    protected abstract void draw(
            Player player, MultiBufferSource buffers, Vec3 palm, Vec3 grip, Vec3 tip, boolean own);

    private Vec3 palm, grip, tip;
    protected Vec3 guide;
    protected int form;
    private boolean view;
    private boolean drawn;

    public void arm(
            Player player, PlayerModel<?> model, PoseStack stack, MultiBufferSource buffers) {
        boolean left = player.getMainArm() == HumanoidArm.RIGHT;
        var arm = left ? model.leftArm : model.rightArm;
        stack.pushPose();
        arm.translateAndRotate(stack);
        var at = Bending.of(arm).move(new Vector3f(left ? 1 : -1, 9, 0)).div(16);
        palm = new Vec3(stack.last().pose().transformPosition(at));
        stack.popPose();
        arm = left ? model.rightArm : model.leftArm;
        stack.pushPose();
        arm.translateAndRotate(stack);
        at = Bending.of(arm).move(new Vector3f(left ? -1 : 1, 9, 0)).div(16);
        guide = new Vec3(stack.last().pose().transformPosition(at));
        stack.popPose();
        connect(player, buffers);
    }

    void ownArm(Player player, Vector3f fist, MultiBufferSource buffers) {
        palm = new Vec3(fist);
        view = true;
        connect(player, buffers);
    }

    public void sword(
            Player player,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack pose,
            MultiBufferSource buffers) {
        if (!stack.is(player.getMainHandItem().getItem()) || stack.isEmpty()) return;
        var item = ItemGrip.of(player, stack, context, left);
        form = item.edge().map(edge -> edge.form()).orElse(1);
        var matrix = pose.last().pose();
        grip = new Vec3(matrix.transformPosition(new Vector3f(item.grip())));
        tip =
                new Vec3(
                        matrix.transformPosition(
                                new Vector3f(item.blade()).mul(item.length()).add(item.grip())));
        view = context.firstPerson();
        connect(player, buffers);
    }

    private void connect(Player player, MultiBufferSource buffers) {
        if (drawn || grip == null || palm == null) return;
        if (view && MovePoses.isLoose(player, true)) {
            // The loose weapon is rendered in the world before the first-person sleeves.
            var rotation =
                    net.minecraft.client.Minecraft.getInstance()
                            .gameRenderer
                            .getMainCamera()
                            .rotation();
            grip = new Vec3(rotation.transformInverse(grip.toVector3f()));
            tip = new Vec3(rotation.transformInverse(tip.toVector3f()));
        }
        drawn = true;
        draw(player, buffers, palm, grip, tip, view);
    }
}
