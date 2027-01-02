package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.pose.Stance;
import io.github.virtuouz.slop.combat.impl.pose.Waiting;
import java.io.DataInputStream;
import java.io.IOException;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

public final class WaitingPose {
    private static final WeakHashMap<Player, WaitingPose> states = new WeakHashMap<>();
    private String item;
    private int revision, side, scanned = -1, struck = -200;
    private boolean near;
    private double last = -1;
    private float ready;
    private float stride;

    static float walking(Player p) {
        var state = states.get(p);
        return state == null ? 0 : state.stride;
    }

    static float advanceStride(float stride, float gait, float step) {
        return stride + Math.clamp(gait - stride, -step * 1.5f, step * 1.5f);
    }

    private Stance stance;
    private PoleCarry carry;
    private net.minecraft.world.phys.Vec3 previous;

    private static boolean pole(String name) {
        return name.equals("great_hammer") || name.equals("scythe");
    }

    public static void contact(net.minecraft.world.entity.Entity entity) {
        if (entity instanceof Player p)
            states.computeIfAbsent(p, k -> new WaitingPose()).struck = p.tickCount;
    }

    static boolean carriedGun(Player p) {
        return BuiltInRegistries.ITEM
                .getKey(p.getMainHandItem().getItem())
                .toString()
                .equals("slop_weapons:harpoon");
    }

    static boolean carriesTether(Player p) {
        return carriesTether(BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()));
    }

    static boolean carriesTether(ResourceLocation id) {
        return id.getNamespace().equals("slop_weapons")
                && (id.getPath().equals("harpoon") || id.getPath().equals("rope_dart"));
    }

    static boolean blendsStride(Player p) {
        return carriesTether(p)
                || io.github.virtuouz.slop.combat.client.effect.Chains.ends(p) != null;
    }

    static boolean chainGuard(boolean riding, boolean crouching, boolean usingItem) {
        return !riding && !crouching && !usingItem;
    }

    static boolean keepsGrip(Player p) {
        return Waiting.keepsGrip(
                BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString());
    }

    static Stance sample(Player p, float partial) {
        // Support the shaft through the walking and airborne parts of a shove.
        var held = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
        if (held.toString().equals("slop_weapons:glaive")) {
            if (!p.isAlive()
                    || p.isPassenger()
                    || p.isSwimming()
                    || p.isFallFlying()
                    || p.isUsingItem()
                    || p.isCrouching()) return null;
            return states.computeIfAbsent(p, k -> new WaitingPose())
                    .pose(p, partial, held.getPath());
        }
        if (p.isAlive()
                && !p.isPassenger()
                && !p.isSwimming()
                && !p.isFallFlying()
                && io.github.virtuouz.slop.combat.client.effect.DartLine.equipped(p))
            return states.computeIfAbsent(p, k -> new WaitingPose()).pose(p, partial, "rope_dart");
        // A split grip follows the guide hand during the whole stride, including
        // the first sample above the ordinary idle speed threshold.
        if (io.github.virtuouz.slop.combat.client.effect.Chains.ends(p) != null) {
            if (!chainGuard(p.isPassenger(), p.isCrouching(), p.isUsingItem())
                    || !p.isAlive()
                    || p.isSwimming()
                    || p.isFallFlying()) return null;
            var item = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
            return states.computeIfAbsent(p, k -> new WaitingPose())
                    .pose(p, partial, item.getPath());
        }

        if (!p.isAlive()
                || p.isPassenger()
                || p.isSwimming()
                || p.isFallFlying()
                || p.isUsingItem()) return null;
        var id = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
        if (!id.getNamespace().equals("slop_weapons") && !id.toString().equals("slop_magic:staff"))
            return null;
        boolean pole = pole(id.getPath());
        if (!id.toString().equals("slop_weapons:ultra_greatsword")) {
            if (p.isCrouching()) return null;
            // A hit can lift and push the fighter. The guard holds through that.
            boolean hit = p.hurtTime > 0;
            if (!p.onGround() && !carriedGun(p) && !hit) return null;
            if (!pole && p.walkAnimation.speed(partial) > .05f && !carriedGun(p) && !hit)
                return null;
        }
        if (!pole && Waiting.row(id.getPath()) >= 0 && !Boolean.getBoolean("slop.trialStances"))
            return null;
        return states.computeIfAbsent(p, k -> new WaitingPose()).pose(p, partial, id.getPath());
    }

    private Stance pose(Player p, float partial, String name) {
        if (!name.equals(item) || side != Bodies.side(p) || revision != Clips.revision()) {
            var previousCarry =
                    side == Bodies.side(p)
                                    && !name.equals(item)
                                    && p.tickCount + partial - last <= 1
                            ? carry
                            : null;
            item = name;
            side = Bodies.side(p);
            revision = Clips.revision();
            carry = pole(item) ? new PoleCarry(name, side, previousCarry) : null;
            previous = null;
            int row = Waiting.row(item);
            if (row < 0) {
                var clips = Clips.art().clips();
                var guard = ResourceLocation.parse("slop_combat:" + item + "/stance");
                stance =
                        Waiting.opening(
                                clips.getOrDefault(
                                        guard,
                                        clips.get(
                                                ResourceLocation.parse(
                                                        "slop_combat:" + item + "/main"))),
                                side);
            } else
                try (var in =
                        new DataInputStream(WaitingPose.class.getResourceAsStream("/guards.bin"))) {
                    stance = Waiting.read(in, row, side);
                } catch (IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
        }
        if (stance == null || name.equals("ultra_greatsword")) return stance;
        if (scanned != p.tickCount) {
            scanned = p.tickCount;
            if (p.hurtTime == p.hurtDuration && p.hurtTime > 0) struck = scanned;
            near =
                    !p.level()
                            .getEntities(
                                    p,
                                    p.getBoundingBox().inflate(8),
                                    e ->
                                            e instanceof Enemy
                                                    && e.isAlive()
                                                    && p.distanceToSqr(e)
                                                            <= (carry == null ? 64 : 30.25)
                                                    && !p.isAlliedTo(e))
                            .isEmpty();
        }
        double time = p.tickCount + partial;
        float target = near || p.tickCount - struck < 100 || p.hurtTime > 0 ? 1 : 0;
        float step = last < 0 ? 1 : (float) Math.max(0, time - last) / 8;
        // A shove moves the boots before the player starts stepping.
        float gait = p.onGround() ? Math.clamp(p.walkAnimation.speed(partial) * 1.8f, 0, 1) : 0;
        stride = advanceStride(stride, gait, step);
        ready += Math.clamp(target - ready, -step, step);
        float elapsed = (float) Math.clamp(time - last, 0, 1);
        last = time;
        if (carry != null) {
            var pos = p.getPosition(partial);
            double distance = previous == null ? 0 : pos.subtract(previous).horizontalDistance();
            previous = pos;
            return carry.sample(
                    io.github.virtuouz.slop.combat.ScytheGrip.wide(p.getMainHandItem()),
                    stance,
                    Math.min(.32 * elapsed, distance),
                    elapsed,
                    ready);
        }
        return Waiting.sample(stance, side, ready, time);
    }

    static boolean paired(Player player) {
        if (!player.getOffhandItem().is(player.getMainHandItem().getItem())) return false;
        var id = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem());
        return id.getNamespace().equals("slop_weapons")
                && Clips.art()
                        .clips()
                        .containsKey(
                                ResourceLocation.parse(
                                        "slop_combat:" + id.getPath() + "/pair_run"));
    }

    static Stance pairedStance(Player p, float partial) {
        var id = BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem());
        if (!id.getNamespace().equals("slop_weapons")) return null;
        var run =
                Clips.art()
                        .clips()
                        .get(ResourceLocation.parse("slop_combat:" + id.getPath() + "/pair_run"));
        if (run == null || run.take() == null || !run.take().paired()) return null;
        if (!p.isAlive()
                || p.isPassenger()
                || p.isSwimming()
                || p.isFallFlying()
                || p.isUsingItem()
                || p.isCrouching()
                || !p.onGround()) return null;
        var state = states.computeIfAbsent(p, k -> new WaitingPose());
        // Root movement also advances walkAnimation. Keep a single guard for pickup.
        if (MovePoses.shows(p) || p.walkAnimation.speed(partial) <= .05f)
            return state.pose(p, partial, id.getPath());
        if (!p.getOffhandItem().is(p.getMainHandItem().getItem())) return null;
        boolean mirror = Bodies.side(p) < 0;
        double tick = (p.tickCount + partial) % run.ticks();
        var stride = run.take().item(run.take().pose(tick, mirror), tick, mirror);
        var guard = state.pose(p, partial, id.getPath());
        return guard == null
                ? stride
                : guard.mix(stride, Math.min(1, p.walkAnimation.speed(partial)));
    }
}
