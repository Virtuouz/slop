package io.github.virtuouz.slop.testbed;

import com.google.gson.Gson;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.move.Run;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/** One row per directed actor and presentation frame, including unsaved preroll. */
final class StageAudit {
    private static final Gson JSON = new Gson();
    private final File file;
    private final Map<LivingEntity, Map<String, Object>> rows = new HashMap<>();

    StageAudit(File folder) {
        file = new File(folder, "audit.jsonl");
        try {
            Files.writeString(file.toPath(), "");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    void excluded(LivingEntity actor) {
        row(actor).put("excluded", true);
    }

    private Map<String, Object> row(LivingEntity actor) {
        return rows.computeIfAbsent(actor, ignored -> new HashMap<>());
    }

    // Normalized screen coordinates, top left origin. Keep points outside the crop.
    private static List<Float> project(Matrix4f matrix, float x, float y, float z) {
        var p = matrix.transformProject(new Vector3f(x, y, z));
        return List.of((1 + p.x) / 2, (1 - p.y) / 2);
    }

    static void socket(LivingEntity actor, PoseStack pose, String key, float x, float y, float z) {
        StageAudit audit = Stage.audit();
        if (audit == null) return;
        var matrix =
                new Matrix4f(RenderSystem.getProjectionMatrix())
                        .mul(RenderSystem.getModelViewStack())
                        .mul(pose.last().pose());
        audit.row(actor).put(key, project(matrix, x / 16, y / 16, z / 16));
    }

    static void tip(LivingEntity actor, PoseStack pose, String prop, boolean left) {
        String hand = left ? "left" : "right";
        switch (prop) {
            case "arc" -> socket(actor, pose, hand, 4, 24.5f, 0);
            case "gold", "sea" -> socket(actor, pose, hand, 0, 19.5f, 0);
            case "great" -> socket(actor, pose, hand, 0, 33.5f, 0);
            case "reed" -> socket(actor, pose, hand, 0, 29, 0);
            case "scythe" -> {
                socket(actor, pose, hand, 15, 10, 0);
                socket(actor, pose, "butt", 0, -25, 0);
            }
        }
    }

    private static String gear(ItemStack stack) {
        var data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? stack.toString() : data.copyTag().toString();
    }

    private static String route(@Nullable Run run) {
        return run == null ? "-" : run.action() + "/" + run.plan().id() + "/" + run.node();
    }

    private static List<Float> screen(Matrix4f matrix, Vec3 point) {
        Vec3 relative =
                point.subtract(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition());
        return project(matrix, (float) relative.x, (float) relative.y, (float) relative.z);
    }

    void record(
            LivingEntity actor,
            Scene.Actor script,
            int frame,
            double time,
            int saved,
            Vec3 mark,
            @Nullable Run request,
            List<Integer> starts) {
        var data = row(actor);
        data.put("actor", script.name());
        data.put("uuid", actor.getUUID().toString());
        data.put("id", actor.getId());
        data.put("frame", frame);
        data.put("saved", saved);
        data.put("time", time);
        data.put("main", gear(actor.getMainHandItem()));
        data.put("off", gear(actor.getOffhandItem()));
        if (actor instanceof RemotePlayer player) {
            data.put("skin", player.getSkin().texture().toString());
            var costume = Props.costume(player);
            if (costume != null) data.put("costume", costume.texture().toString());
        }
        var seen = ClientRuns.of(actor.getId());
        Run shown = seen == null ? null : seen.run();
        data.put("requested", route(request));
        data.put("shown", route(shown));
        data.put("owned", request == shown);
        data.put("starts", starts);
        data.put(
                "ages",
                script.actions().stream()
                        .filter(a -> a.t() <= time)
                        .map(a -> List.of(a.op(), time - a.t()))
                        .toList());
        var renderer = Minecraft.getInstance().gameRenderer;
        var matrix =
                renderer.getProjectionMatrix(Stage.fov())
                        .rotate(
                                renderer.getMainCamera()
                                        .rotation()
                                        .conjugate(new org.joml.Quaternionf()));
        Vec3 feet = actor.getPosition(Stage.partial());
        data.put("mark", screen(matrix, mark));
        data.put("feet", screen(matrix, feet));
        data.put("head", screen(matrix, feet.add(0, actor.getBbHeight(), 0)));
        data.put("hurt", actor.hurtTime);
        try {
            Files.writeString(file.toPath(), JSON.toJson(data) + "\n", StandardOpenOption.APPEND);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        starts.clear();
        data.remove("starts");
        // The mirror loop need not run on a fractional frame. Remember its last decision.
        data.keySet().removeIf(key -> !key.equals("excluded"));
    }
}
