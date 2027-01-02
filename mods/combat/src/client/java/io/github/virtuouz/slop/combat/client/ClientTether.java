package io.github.virtuouz.slop.combat.client;

import io.github.virtuouz.slop.combat.impl.weapon.Tether;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;

public final class ClientTether {
    private static LocalPlayer rider;
    private static long start;
    private static double length;
    private static boolean dropped;
    private static int age;

    private ClientTether() {}

    static boolean usesWinch(net.minecraft.resources.ResourceLocation item) {
        // Reap runs on the authored step clock. Leave travel to OwnMove while
        // the server checks the same line limits as for a free swing.
        return !item.toString().equals("slop_weapons:chain_sickle");
    }

    private static Tether current(LocalPlayer p) {
        var t = Tether.of(p);
        if (t == null
                || !usesWinch(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(
                                p.getMainHandItem().getItem()))) {
            rider = null;
            return null;
        }
        if (rider != p || start != t.start()) {
            rider = p;
            start = t.start();
            length = t.line().initial();
            dropped = false;
            age = 0;
        }
        return dropped ? null : t;
    }

    private static LocalPlayer airborne;
    private static int ready;

    public static boolean press(LocalPlayer p) {
        if (release(p)) return true;
        if (airborne != p || p.onGround() || p.tickCount < ready) return false;
        if (!net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(p.getMainHandItem().getItem())
                .toString()
                .equals("slop_weapons:harpoon")) return false;
        airborne = null;
        ClientPlayNetworking.send(
                new io.github.virtuouz.slop.combat.impl.weapon.harpoon.AirHooks.Cast(start));
        return true;
    }

    public static boolean release(LocalPlayer p) {
        if (current(p) == null) return false;
        dropped = true;
        airborne = p;
        ready = p.tickCount + 3;
        ClientPlayNetworking.send(new Tether.Drop(start));
        return true;
    }

    public static boolean travel(Object entity) {
        if (!(entity instanceof LocalPlayer p)) return false;
        if (p.onGround()) airborne = null;
        var t = current(p);
        if (t == null) return false;
        var keys = Minecraft.getInstance().options;
        var v = p.getDeltaMovement();
        double side = (keys.keyLeft.isDown() ? 1 : 0) - (keys.keyRight.isDown() ? 1 : 0);
        double ahead = (keys.keyUp.isDown() ? 1 : 0) - (keys.keyDown.isDown() ? 1 : 0);
        var offset = p.getEyePosition().subtract(t.pin());
        boolean climb = t.mantle() && side == 0 && ahead >= 0;
        if (keys.keyJump.isDown() || t.blocked(p) || offset.length() < .68) {
            release(p);
            return false;
        }
        if (climb) {
            // A pull-up adds lift while the boots are below the rim. Coast over it.
            double rise = t.lip().y - p.getY();
            if (rise < -.08 && offset.horizontalDistance() < 1.25) {
                release(p);
                return false;
            }
            if (rise > 0 && v.horizontalDistance() > .47) {
                double brake = .47 / v.horizontalDistance();
                v = v.multiply(brake, 1, brake);
            }
            double target = Math.clamp(rise * .30 + .35, 0, .67);
            v = v.add(0, Math.clamp(target - v.y, -.09, .26), 0);
        }
        var s =
                t.line()
                        .step(
                                offset,
                                v,
                                length,
                                age++,
                                Math.toRadians(p.getYRot()),
                                side,
                                ahead,
                                false,
                                (a, b) -> true);
        if (!s.attached()) {
            release(p);
            return false;
        }
        length = s.length();
        p.setDeltaMovement(s.velocity());
        p.move(MoverType.SELF, s.velocity());
        if (p.horizontalCollision || p.verticalCollision && !p.onGround()) release(p);
        return true;
    }
}
