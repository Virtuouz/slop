package io.github.virtuouz.slop.weapons.client;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.weapons.impl.SpellRelease;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Record the final pose, including a combat mod's changes, in either view. */
public final class HandTrace {
    private record Sample(double time, Vec3 direction) {}

    private static final Map<Entity, HandTrace> HANDS = new WeakHashMap<>();
    private final Deque<Sample> right = new ArrayDeque<>();
    private final Deque<Sample> left = new ArrayDeque<>();

    private HandTrace() {}

    public static void sample(
            LivingEntity holder,
            ItemStack stack,
            ItemDisplayContext context,
            boolean left,
            PoseStack poses) {
        WeaponComponent component = stack.get(WeaponComponent.TYPE);
        if (component == null || component.data().flatMap(data -> data.spell()).isEmpty()) return;
        Minecraft game = Minecraft.getInstance();
        if (holder.level() != game.level) return;
        HandTrace trace = HANDS.computeIfAbsent(holder, ignored -> new HandTrace());
        Deque<Sample> history = left ? trace.left : trace.right;
        double now = holder.tickCount + (double) game.getTimer().getGameTimeDeltaPartialTick(false);
        if (!history.isEmpty() && now < history.getLast().time + 0.2) return;
        while (!history.isEmpty() && now - history.getFirst().time > 8) history.removeFirst();
        var model = game.getItemRenderer().getModel(stack, holder.level(), holder, holder.getId());
        poses.pushPose();
        model.getTransforms().getTransform(context).apply(left, poses);
        Vector3f direction =
                poses.last().pose().transformDirection(new Vector3f(1, 1, 0)).normalize();
        poses.popPose();
        if (context.firstPerson()) direction.rotate(game.gameRenderer.getMainCamera().rotation());
        history.addLast(new Sample(now, new Vec3(direction)));
    }

    /** Replay the wind-up and cut at the enemy, even if the wielder has since turned. */
    static List<Vec3> swing(Entity owner, SpellRelease cue) {
        HandTrace trace = HANDS.get(owner);
        if (trace == null) return List.of();
        return (cue.left() ? trace.left : trace.right)
                .stream().filter(s -> owner.tickCount - s.time < 6).map(Sample::direction).toList();
    }
}
