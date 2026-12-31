package io.github.virtuouz.slop.combat.impl.clip;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Support;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/** Measure the packed joints even when the drawing cannot pass the support bake. */
public final class GripProbe {
    private GripProbe() {}

    public static void main(String[] args) throws IOException {
        for (String file : args) {
            var drawing = JsonParser.parseString(Files.readString(Path.of(file))).getAsJsonObject();
            var art =
                    Support.ART
                            .parse(
                                    JsonOps.INSTANCE,
                                    drawing.remove("extras").getAsJsonObject().get("slop_support"))
                            .getOrThrow();
            var compiled =
                    ClipCompiler.compile(drawing.toString().getBytes(StandardCharsets.UTF_8));
            var clip = Clip.read(compiled.clip().orElseThrow().write());
            var joints = clip.body();
            for (var entry : art.sockets().entrySet()) {
                var hand = entry.getKey();
                int side = hand == Graph.Side.MAIN ? -1 : 1;
                String suffix = side < 0 ? "_r" : "_l";
                var socket = entry.getValue();
                var track = compiled.path().tracks().get(socket.track());
                double peak = 0;
                double tick = 0;
                for (double t = 0; t <= clip.ticks(); t += .125) {
                    var weapon = track.at(t);
                    var target =
                            weapon.turn()
                                    .transform(socket.offset().at(t).place())
                                    .add(weapon.place());
                    var hips = joints.get("hips").at(t);
                    var fist =
                            Rig.fist(
                                    hips.place(),
                                    hips.turn(),
                                    joints.get("chest").at(t).turn(),
                                    joints.get("arm" + suffix).at(t).turn(),
                                    joints.get("elbow" + suffix).at(t).turn(),
                                    side);
                    double error = fist.distance(target) / Support.PIXEL;
                    if (error > peak) {
                        peak = error;
                        tick = t;
                    }
                }
                System.out.printf(Locale.ROOT, "%s %s %.6f px at %.3f%n", file, hand, peak, tick);
            }
        }
    }
}
