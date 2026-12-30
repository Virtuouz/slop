package io.github.virtuouz.slop.combat.client.pose;

import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.GuardClock;
import io.github.virtuouz.slop.combat.impl.move.BladePath;
import io.github.virtuouz.slop.combat.impl.move.MoveData;
import io.github.virtuouz.slop.combat.impl.pose.AnimationSet;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** A guard never owns travel. Only the walk's feet sample distance instead of elapsed time. */
final class GuardMotion {
    private Map<String, ResourceLocation> slots = Map.of();
    private boolean shield;
    private GuardClock clock = new GuardClock();
    private final Map<String, Take> takes = new HashMap<>();

    record Take(Clip clip, BladePath path) {
        double length() {
            return path.ticks();
        }

        Stance body(double tick, boolean mirror) {
            return Drawing.body(clip, path, tick, mirror);
        }
    }

    record Frame(
            Take take,
            double tick,
            float weight,
            boolean shield,
            @Nullable Take walk,
            double phase,
            float walking) {
        Stance body(boolean mirror) {
            var pose = take.body(tick, mirror);
            if (walk == null || walking <= 0) return pose;
            var legs = walk.body(phase % walk.length(), mirror);
            return pose.feet(
                    pose.mainFoot().mix(legs.mainFoot(), walking),
                    pose.otherFoot().mix(legs.otherFoot(), walking));
        }
    }

    void hit(String slot, long now) {
        if (!slots.isEmpty()) clock.hit(slot, now);
    }

    void tick(Player player, @Nullable AnimationSet set, boolean guard, long now) {
        if (set == null || set.guard().isEmpty()) {
            slots = Map.of();
            takes.clear();
            return;
        }
        shield = Blocks.isShield(player.getOffhandItem());
        var next =
                !shield && !player.getOffhandItem().isEmpty()
                        ? null
                        : set.guard().get(shield ? "shield" : "empty");
        if (next == null) {
            slots = Map.of();
            takes.clear();
            return;
        }
        if (next != slots || revision != Clips.revision()) {
            revision = Clips.revision();
            clock = new GuardClock();
            slots = next;
            takes.clear();
            slots.forEach((slot, id) -> {
                var path = MoveData.path(player.registryAccess(), id);
                var clip = Clips.get(id);
                if (path != null
                        && clip != null
                        && !clip.own().isEmpty()
                        && path.tracks().containsKey("main")
                        && (!shield || path.tracks().containsKey("off"))
                        && path.ticks() > 0
                        && Math.abs(path.ticks() - clip.body().get("hips").ticks()) <= .001)
                    takes.put(slot, new Take(clip, path));
            });
        }
        boolean up =
                shield
                        ? player.isUsingItem()
                                && player.getUsedItemHand() == InteractionHand.OFF_HAND
                        : guard;
        double travel =
                player.onGround()
                        ? Math.hypot(player.getX() - player.xo, player.getZ() - player.zo)
                                / player.getScale()
                        : 0;
        clock.tick(up, now, travel, shield);
    }

    private int revision;

    private double length(String slot) {
        var take = takes.get(slot);
        return take == null ? 0 : take.length();
    }

    @Nullable
    Frame at(Player player, long now, float partial) {
        if (takes.isEmpty()
                || !player.isAlive()
                || player.isSleeping()
                || player.isPassenger()
                || player.isUsingItem()
                        && (!shield || player.getUsedItemHand() != InteractionHand.OFF_HAND))
            return null;
        var frame = clock.at(now, partial, this::length);
        return frame == null
                ? null
                : new Frame(
                        takes.get(frame.slot()),
                        frame.tick(),
                        frame.weight(),
                        shield,
                        takes.get("walk"),
                        frame.phase(),
                        frame.walking());
    }
}
