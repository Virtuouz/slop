package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import io.github.virtuouz.slop.core.client.fx.Frame;
import io.github.virtuouz.slop.core.client.fx.FxDraw;
import io.github.virtuouz.slop.testbed.TrailSweep.Edge;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/** Film stand adapter. The stage can supply its own edge sampler directly to TrialRibbon. */
final class RibbonShots {
    private record Style(
            List<TrialRibbon.Band> bands, int color, double width, double life, double reach) {}

    private record Stamp(long tick, TrialRibbon.Slash slash) {}

    @Nullable private static Style style;
    private static final List<Stamp> marks = new ArrayList<>();

    private RibbonShots() {}

    static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(RibbonShots::draw);
    }

    static boolean run(Minecraft game, String line) {
        if (line.equals("ribbon off")) {
            style = null;
            marks.clear();
        } else if (line.startsWith("ribbon ")) {
            String[] p = line.split(" ");
            int color = Integer.parseInt(p[2], 16);
            var file =
                    ResourceLocation.fromNamespaceAndPath(
                            "slop_testbed", "ribbons/" + p[1] + ".json");
            try (var reader = game.getResourceManager().openAsReader(file)) {
                var bands = List.of(new Gson().fromJson(reader, TrialRibbon.Band[].class));
                style =
                        new Style(
                                bands,
                                color,
                                Double.parseDouble(p[3]),
                                Double.parseDouble(p[4]),
                                Double.parseDouble(p[5]));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        } else if (line.startsWith("slash ")) {
            String[] p = line.split(" ");
            Vec3 center =
                    new Vec3(
                            Double.parseDouble(p[1]),
                            Double.parseDouble(p[2]),
                            Double.parseDouble(p[3]));
            float rad = (float) Math.PI / 180;
            Quaternionf turn =
                    new Quaternionf()
                            .rotationYXZ(
                                    -Float.parseFloat(p[4]) * rad,
                                    Float.parseFloat(p[5]) * rad,
                                    Float.parseFloat(p[6]) * rad);
            marks.add(
                    new Stamp(
                            game.level.getGameTime(),
                            new TrialRibbon.Slash(
                                    0,
                                    Double.parseDouble(p[10]),
                                    new Frame(center, turn),
                                    Double.parseDouble(p[7]),
                                    Double.parseDouble(p[8]),
                                    Double.parseDouble(p[9]),
                                    Integer.parseInt(p[11], 16))));
        } else {
            return false;
        }
        return true;
    }

    private static void draw(WorldRenderContext context) {
        if ((style == null && marks.isEmpty()) || context.consumers() == null) return;
        FxDraw d = new FxDraw();
        d.world = context.world();
        d.buffers = context.consumers();
        d.eye = context.camera().getPosition();
        d.partialTick = context.tickCounter().getGameTimeDeltaPartialTick(false);
        var player = Minecraft.getInstance().player;
        if (style != null && player != null) {
            Seen seen = ClientRuns.of(player.getId());
            if (seen != null) blade(d, seen, style);
        }
        marks.removeIf(mark -> d.world.getGameTime() - mark.tick >= mark.slash.life());
        for (Stamp mark : marks) {
            d.time = (d.world.getGameTime() - mark.tick) + d.partialTick;
            mark.slash.draw(d);
        }
    }

    private static void blade(FxDraw d, Seen seen, Style cue) {
        var run = seen.run();
        double start = run.start();
        d.time = (float) (seen.now(d.partialTick) - start);
        for (var blow : run.part().blows()) {
            double from = Math.max(0, run.time(blow.at().first()) - start - 1.25);
            double until = run.time(blow.at().end()) - start + .65;
            if (d.time <= from
                    || d.time >= until + cue.life
                    || seen.stand(start + Math.max(from, d.time - cue.life)) == null) continue;
            new TrialRibbon(
                            from,
                            until,
                            cue.life,
                            cue.width,
                            cue.color,
                            cue.bands,
                            t -> {
                                var points = run.edge(blow, seen.stand(start + t), start + t);
                                Vec3 base = points.getFirst();
                                return new Edge(base, base.lerp(points.getLast(), cue.reach));
                            })
                    .draw(d);
        }
    }
}
