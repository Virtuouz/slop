package io.github.virtuouz.slop.combat.impl.clip;

import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.combat.impl.move.Support;
import java.util.Map;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One fixed point on a shared implement. Both sockets get the same world translation. */
public final class HaftPlant {
    private Vec3 anchor;
    private String key;
    private int action;
    private double start;
    private String node;

    public void clear() {
        anchor = null;
    }

    @Nullable
    static String active(Map<String, Double> marks, double tick) {
        for (var entry : marks.entrySet()) {
            String name = entry.getKey();
            if (!name.startsWith("pin_") || tick < entry.getValue()) continue;
            if (tick < marks.getOrDefault("free_" + name.substring(4), 0.0)) return name;
        }
        return null;
    }

    Vec3 shift(String name, int press, double since, String part, Vec3 point) {
        if (anchor == null
                || action != press
                || start != since
                || !part.equals(node)
                || !name.equals(key)) {
            action = press;
            start = since;
            node = part;
            key = name;
            anchor = point;
        }
        return anchor.subtract(point);
    }

    /** Pick up at the first visible sample, including a late entry or a new observer. */
    @Nullable
    public Vec3 correction(Support.Art art, Seen seen, Playing.Now now, double time) {
        String name = active(art.cosmetic(), now.tick());
        var main = art.sockets().get(Graph.Side.MAIN);
        var off = art.sockets().get(Graph.Side.OFF);
        if (name != null && main != null && off != null && main.track().equals(off.track())) {
            var run = now.run();
            Vec3 point = null;
            if (name.startsWith("pin_head_")) {
                var head = art.strike().get("head");
                if (head != null && head.track().equals(main.track())) {
                    double z = (head.start().get(2) + head.end().get(2)) * .5;
                    point =
                            seen.at(
                                    run,
                                    main.track(),
                                    new Vec3(0, 0, z * run.ask().length(Graph.Side.MAIN)),
                                    time);
                }
            } else if (name.startsWith("pin_main_") || name.startsWith("pin_off_")) {
                var socket = name.startsWith("pin_main_") ? main : off;
                var p = socket.offset().at(now.tick()).place();
                point = seen.at(run, main.track(), new Vec3(p.x, p.y, p.z), time);
            }
            if (point != null) return shift(name, run.action(), run.start(), run.node(), point);
        }
        clear();
        return null;
    }
}
