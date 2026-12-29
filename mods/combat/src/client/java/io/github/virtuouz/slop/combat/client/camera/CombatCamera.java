package io.github.virtuouz.slop.combat.client.camera;

import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.impl.Targets;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.Util;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class CombatCamera {
    private static final KeyMapping LOCK = key("lock", GLFW.GLFW_KEY_Z);
    private static final KeyMapping NEXT = key("next", GLFW.GLFW_KEY_M);
    @Nullable private static CombatCamera lock;

    private final LocalPlayer player;
    private final Entity target;
    private int blind;
    private double lastFrame;
    private final Flick flick = new Flick();
    private boolean nudged;
    private double mouseTurn;
    @Nullable private Vec3 mark;

    private CombatCamera(LocalPlayer player, Entity target) {
        this.player = player;
        this.target = target;
        lastFrame = player.tickCount;
    }

    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.slop_combat." + name, code, "key.categories.slop_combat");
    }

    public static void register() {
        KeyBindingHelper.registerKeyBinding(LOCK);
        KeyBindingHelper.registerKeyBinding(NEXT);
        ClientTickEvents.END_CLIENT_TICK.register(CombatCamera::tick);
        Sight.register();
    }

    private static boolean active(Minecraft game) {
        LocalPlayer player = game.player;
        return ClientSettings.get().combatCamera()
                && player != null
                && game.screen == null
                && game.getCameraEntity() == player
                && !game.options.getCameraType().isMirrored()
                && player.isAlive()
                && !player.isSpectator()
                && !player.isSleeping()
                && !player.isPassenger()
                && !Downed.is(player);
    }

    public static boolean shoulder(Minecraft game) {
        return active(game) && game.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    private static void tick(Minecraft game) {
        boolean enabled = active(game);
        if (!enabled || lock != null && !lock.keep(game.player)) {
            lock = null;
        }
        while (LOCK.consumeClick()) {
            if (enabled) {
                lock = lock == null ? pick(game.player, null) : null;
            }
        }
        while (NEXT.consumeClick()) {
            if (lock != null) {
                lock = pick(game.player, lock);
            }
        }
        if (lock != null) {
            lock.blind = lock.visible(1) == null ? lock.blind + 1 : 0;
            if (!lock.keep(game.player)) {
                lock = null;
            }
        }
    }

    private static boolean enemy(LocalPlayer player, Entity entity) {
        return Targets.enemy(entity)
                && Targets.sweptUp(player, entity)
                && !entity.isInvisibleTo(player);
    }

    @Nullable
    private static CombatCamera pick(LocalPlayer player, @Nullable CombatCamera current) {
        Vec3 eye = player.getEyePosition();
        List<LockRules> choices = new ArrayList<>();
        for (Entity entity :
                player.level()
                        .getEntities(
                                player,
                                player.getBoundingBox().inflate(LockRules.RANGE),
                                e -> enemy(player, e))) {
            Vec3 point = chest(entity, eye, 1);
            LockRules choice =
                    new LockRules(
                            entity.getId(),
                            player.getLookAngle().dot(point.subtract(eye).normalize()),
                            entity.getBoundingBox().distanceToSqr(eye));
            if (choice.inView() && clear(player, eye, point)) {
                choices.add(choice);
            }
        }
        LockRules chosen =
                LockRules.choose(choices, current == null ? null : current.target.getId());
        if (chosen == null) {
            return current;
        }
        Entity entity = player.level().getEntity(chosen.id());
        return entity == null ? current : new CombatCamera(player, entity);
    }

    private boolean keep(LocalPlayer viewer) {
        return LockRules.keep(
                viewer == player && player.level() == target.level() && enemy(player, target),
                target.getBoundingBox().distanceToSqr(player.getEyePosition()),
                blind,
                mouseTurn);
    }

    private static Vec3 chest(Entity target, Vec3 eye, float partial) {
        AABB box =
                target.getBoundingBox()
                        .move(target.getPosition(partial).subtract(target.position()));
        Vec3 middle = box.getCenter();
        double height = box.getYsize();
        double y =
                box.minY
                        + LockRules.aimHeight(
                                height, eye.y - box.minY, Math.sqrt(box.distanceToSqr(eye)));
        return new Vec3(middle.x, y, middle.z);
    }

    static boolean clear(LocalPlayer player, Vec3 from, Vec3 to) {
        return player.level()
                        .clip(
                                new ClipContext(
                                        from,
                                        to,
                                        ClipContext.Block.COLLIDER,
                                        ClipContext.Fluid.NONE,
                                        player))
                        .getType()
                == HitResult.Type.MISS;
    }

    @Nullable
    private Vec3 visible(float partial) {
        Vec3 eye = player.getEyePosition(partial);
        Vec3 point = chest(target, eye, partial);
        return clear(player, eye, point) ? point : null;
    }

    @Nullable
    static Vec3 mark() {
        return lock == null ? null : lock.mark;
    }

    /**
     * Before vanilla picks along the look. A mouse turn takes precedence even at high frame rates.
     */
    public static void frame(Minecraft game, float partial) {
        if (lock == null) {
            return;
        }
        if (!active(game) || !lock.keep(game.player)) {
            lock = null;
            return;
        }
        lock.follow(partial);
    }

    public static void mouse(float yaw, float pitch) {
        if (lock == null || yaw == 0 && pitch == 0) {
            return;
        }
        lock.nudged = true;
        lock.mouseTurn = lock.flick.turn(Util.getMillis(), yaw, pitch);
    }

    /** Hook for moves with face (#524). */
    private boolean moveTurnsLook() {
        return false;
    }

    static double height() {
        return lock == null || lock.mark == null
                ? 0
                : Math.max(
                        lock.mark.y - lock.player.getY(),
                        Math.max(lock.target.getBbHeight(), lock.target.getEyeHeight()));
    }

    private void follow(float partial) {
        double now = (double) player.tickCount + partial;
        double ticks = Math.clamp(now - lastFrame, 0, 1);
        lastFrame = now;
        float x = player.getXRot();
        float y = player.getYRot();
        boolean manual = nudged;
        nudged = false;
        mark = blind == 0 ? visible(partial) : null;
        if (mark == null || manual || moveTurnsLook()) {
            return;
        }
        float yaw = y;
        float pitch = x;
        Vec3 delta = mark.subtract(player.getEyePosition(partial));
        double horizontal = delta.horizontalDistance();
        if (horizontal > .01) {
            yaw += (float) LockRules.turn(Math.toDegrees(Math.atan2(-delta.x, delta.z)) - y, ticks);
        }
        pitch +=
                (float) LockRules.turn(-Math.toDegrees(Math.atan2(delta.y, horizontal)) - x, ticks);
        player.setYRot(yaw);
        player.setXRot(pitch);
    }
}
