package io.github.virtuouz.slop.combat.client.camera;

import com.mojang.serialization.Codec;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.move.ClientRuns;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Seen;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.util.StringRepresentable;

/** One render frame. Leave the player's actual perspective and aim alone. */
public record MoveCamera(boolean detached, double wide, double rise, double back, double blend) {
    static final MoveCamera NONE = new MoveCamera(false, 0, 0, 0, 0);

    public enum View implements StringRepresentable {
        REAR,
        SHOULDER,
        WIDE;

        public static final Codec<View> CODEC = StringRepresentable.fromEnum(View::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    static MoveCamera frame(Minecraft game, float partial) {
        var views = ClientSettings.get().moveCameras();
        if (views.isEmpty()) return NONE;
        Seen seen = ClientRuns.of(game.player.getId());
        if (seen == null) return NONE;
        Run run = seen.run();
        View view = views.get(run.plan().id() + "#" + run.node());
        if (view == null) return NONE;
        double time = ClientRuns.now() - 1 + partial;
        return sample(
                view,
                game.options.getCameraType().isFirstPerson(),
                time - run.start(),
                run.end() - time,
                run.step());
    }

    static MoveCamera sample(
            View view, boolean own, double age, double left, List<Graph.Place> step) {
        if (age < 0 || left <= 0) return NONE;
        double t = Math.min(1, Math.min(age / 5, left / 6));
        double ease = t * t * (3 - 2 * t);
        if (own && view != View.SHOULDER) {
            return view == View.WIDE ? new MoveCamera(false, ease, 0, 0, 0) : NONE;
        }

        // Cut straight to the composed shot when leaving first person.
        if (own) ease = 1;

        // Frame the full step early. Chasing the current height pumps the lens at landing.
        double height = 0;
        double travel = 0;
        for (Graph.Place key : step) {
            height = Math.max(height, Math.abs(key.at().y));
            travel = Math.max(travel, key.at().horizontalDistance());
        }
        return new MoveCamera(
                own, 0, ease * (.65 + .25 * height), ease * (1 + .8 * height + .15 * travel), ease);
    }

    public double fov(double original) {
        return original + wide * Math.max(0, 105 - original);
    }
}
