package io.github.virtuouz.slop.core.client.fx;

import com.google.gson.JsonParser;
import io.github.virtuouz.slop.core.api.fx.FxFile;
import io.github.virtuouz.slop.core.api.fx.FxMistake;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Holders have a pose and a path, but never an entity in the level. */
final class StressScenes {
    record Holder(Frame origin, float travel, float phase) {
        Frame pose(float ticks) {
            if (travel == 0) return origin;
            float angle = ticks * 0.09F + phase;
            return new Frame(
                    origin.point(travel * (float) Math.sin(angle), 0, 0),
                    new Quaternionf(origin.turn()).rotateY(0.6F * (float) Math.cos(angle)));
        }
    }

    record Scene(String name, List<Group> groups) {
        Scene(String name, Group... groups) {
            this(name, List.of(groups));
        }

        void play(ClientLevel world, Camera camera) throws FxMistake {
            Frame view = new Frame(camera.getPosition(), new Quaternionf(camera.rotation()));
            for (Group group : groups) group.play(world, view);
        }
    }

    record Group(int holders, int columns, float distance, float travel, String layer) {
        void play(ClientLevel world, Frame view) throws FxMistake {
            FxFile file =
                    FxFile.read("stress", JsonParser.parseString("{\"layers\":[" + layer + "]}"));
            int rows = holders / columns;
            for (int i = 0; i < holders; i++) {
                float x = (i % columns - (columns - 1) / 2F) * distance * 1.35F / columns;
                float y = (i / columns - (rows - 1) / 2F) * distance * 0.75F / rows - 1;
                Vec3 at = view.point(x, y, -distance);
                FxClient.addSample(world, file, new Holder(new Frame(at, view.turn()), travel, i));
            }
        }
    }

    private static Group fire(int holders, int columns, float distance, float travel, int plumes) {
        return new Group(
                holders,
                columns,
                distance,
                travel,
                """
                {"kind":"slop_core:flame_sheet","shape":"plumes","plumes":%d,
                 "from":-75,"to":75,"inner":0.2,"outer":2.6,"lag":4,"curl":0.5}
                """
                        .formatted(plumes));
    }

    private static Group freeFire(int holders, int columns, float distance, float travel) {
        return new Group(
                holders,
                columns,
                distance,
                travel,
                """
                {"kind":"slop_core:fire"}
                """);
    }

    private static final List<Scene> LOADS =
            List.of(
                    new Scene("One", fire(1, 1, 7, 0, 1)),
                    new Scene("8 plumes", fire(1, 1, 7, 0, 8)),
                    new Scene("24 plumes", fire(3, 3, 9, 0, 8)),
                    new Scene("60 plumes", fire(6, 3, 11, 0, 10)),
                    new Scene("120 plumes", fire(12, 4, 14, 0, 10)),
                    new Scene("Boss", fire(1, 1, 8, 2, 10)),
                    new Scene("Distant", fire(32, 8, 42, 1, 5)),
                    new Scene("Free fire", freeFire(1, 1, 7, 2)),
                    new Scene("Fire boss", freeFire(8, 4, 9, 2)),
                    new Scene("Fire cap", freeFire(FxClient.MOST, 8, 16, 1)));

    static final List<Scene> ALL = scenes();

    private static List<Scene> scenes() {
        List<Scene> scenes = new ArrayList<>(LOADS);
        scenes.addFirst(new Scene("Empty"));
        scenes.add(
                new Scene(
                        "Together",
                        LOADS.stream().flatMap(scene -> scene.groups.stream()).toList()));
        return List.copyOf(scenes);
    }

    private StressScenes() {}
}
