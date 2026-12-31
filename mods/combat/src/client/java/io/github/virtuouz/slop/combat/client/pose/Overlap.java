package io.github.virtuouz.slop.combat.client.pose;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.virtuouz.slop.combat.SlopCombat;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.pose.Limb;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.Stance;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleFunction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Small springs on the drawing's clock. No frame history to lose when a player comes into view. */
record Overlap(float head, float arm, float torso, float weapon, @Nullable WeaponPin pin) {
    Overlap(float head, float arm, float torso, float weapon) {
        this(head, arm, torso, weapon, null);
    }

    private static final String FOLDER = "slop_combat/overlap";

    static Map<ResourceLocation, Overlap> read(ResourceManager resources) {
        Map<ResourceLocation, Overlap> result = new HashMap<>();
        resources
                .listResources(FOLDER, key -> key.getPath().endsWith(".json"))
                .forEach((key, file) -> {
                    try (var reader = file.openAsReader()) {
                        var id =
                                key.withPath(path ->
                                        path.substring(FOLDER.length() + 1, path.length() - 5));
                        Overlap settings = parse(JsonParser.parseReader(reader).getAsJsonObject());
                        if (settings.pin != null
                                || settings.head + settings.torso + settings.arm + settings.weapon
                                        > 0) result.put(id, settings);
                    } catch (IOException | RuntimeException error) {
                        SlopCombat.LOGGER.warn(
                                "Ignoring overlap {} from {}: {}",
                                key,
                                file.sourcePackId(),
                                error.getMessage());
                    }
                });
        return Map.copyOf(result);
    }

    static Overlap parse(JsonObject json) {
        if (!Set.of("head", "arm", "torso", "weapon", "pin").containsAll(json.keySet()))
            throw new IllegalArgumentException("expected head, arm, torso, weapon or pin");
        return new Overlap(
                value(json, "head"),
                value(json, "arm"),
                value(json, "torso"),
                value(json, "weapon"),
                json.has("pin") ? WeaponPin.parse(json.getAsJsonObject("pin")) : null);
    }

    private static float value(JsonObject json, String name) {
        if (!json.has(name)) return 0;
        var number = json.getAsJsonPrimitive(name);
        float value = number.getAsFloat();
        if (!number.isNumber() || !Float.isFinite(value) || value < 0 || value > 1)
            throw new IllegalArgumentException(name + " must be a strength from 0 to 1");
        return value;
    }

    @Nullable
    static Overlap of(Run run) {
        if (run.plan().profile().version() != 2
                || run.dodge() != null
                || run.part().thrown().isPresent()) return null;
        return Clips.art().overlap().get(run.part().clip());
    }

    enum Grip {
        FREE,
        SHARED,
        PAIR;

        static Grip of(Run run, Clip body) {
            if (run.plan().profile().rules().isPresent()) {
                var support = ThirdPerson.support(run, body);
                if (support != null) {
                    var socket = support.art().sockets().get(Graph.Side.OFF);
                    if (socket != null) return socket.track().equals("main") ? SHARED : PAIR;
                }
            }
            return run.track("off") == null ? FREE : PAIR;
        }
    }

    // Remaining error after a unit step of an underdamped spring. Sum the responses to
    // successive half-tick displacements. After eight ticks even the slowest has faded.
    private static float[] response(double decay, double rate) {
        float[] weights = new float[16];
        for (int i = 0; i < weights.length; i++) {
            double age = (i + .5) * .5;
            weights[i] =
                    (float)
                            (Math.exp(-decay * age)
                                    * (Math.cos(rate * age) + decay / rate * Math.sin(rate * age)));
        }
        return weights;
    }

    private static final float[] HEAD = response(.95, 1.55);
    private static final float[] ARM = response(.75, 1.1);
    private static final float[] TORSO = response(.8, 1.7);
    private static final float[] WEAPON = response(.72, 1.35);

    record Sample(
            Vector3f fist, Vector3f blade, Vector3f other, Quaternionf chest, Quaternionf head) {
        static Sample body(Stance pose) {
            return new Sample(
                    pose.main().fist(),
                    pose.main().blade(),
                    pose.other().fist(),
                    pose.chest(),
                    pose.head());
        }

        static Sample own(OwnHold[] hands) {
            return new Sample(
                    hands[0].fist(),
                    hands[0].blade(),
                    hands[1].fist(),
                    new Quaternionf(),
                    new Quaternionf());
        }
    }

    record Offset(Quaternionf head, Vector3f arm, Quaternionf torso, Quaternionf weapon) {
        private Vector3f other(Vector3f pivot, Vector3f fist, Grip grip) {
            return switch (grip) {
                case FREE -> new Vector3f(fist).add(arm);
                case SHARED -> weapon.transform(new Vector3f(fist).sub(pivot)).add(pivot);
                case PAIR -> fist;
            };
        }

        Stance apply(Stance pose, Grip grip) {
            var main = pose.main();
            var off = pose.other();
            return new Stance(
                    pose.hips(),
                    pose.pelvis(),
                    new Quaternionf(torso).mul(pose.chest()),
                    new Quaternionf(head).mul(pose.head()),
                    main.holding(main.fist(), new Quaternionf(weapon).mul(main.weapon())),
                    off.holding(
                            other(main.fist(), off.fist(), grip),
                            grip == Grip.SHARED
                                    ? new Quaternionf(weapon).mul(off.weapon())
                                    : off.weapon()),
                    pose.mainFoot(),
                    pose.otherFoot(),
                    pose.waistTurn(),
                    pose.spineWeight());
        }

        OwnHold apply(OwnHold[] hands, boolean main, Grip grip) {
            OwnHold hand = hands[main ? 0 : 1];
            if (!main && grip == Grip.PAIR) return hand;
            Vector3f fist = main ? hand.fist() : other(hands[0].fist(), hand.fist(), grip);
            if (!main && grip == Grip.FREE) return new OwnHold(fist, hand.forearm(), hand.weapon());
            return OwnHold.of(
                    fist,
                    new Vector3f(fist).sub(hand.forearm()),
                    new Quaternionf(weapon).mul(hand.weapon()));
        }
    }

    // Use the short rotation vector even when the file changes quaternion sign.
    private static Vector3f turn(Quaternionf before, Quaternionf after) {
        Quaternionf q = new Quaternionf(before).mul(new Quaternionf(after).conjugate());
        return new Vector3f(q.x, q.y, q.z).mul(q.w < 0 ? -2 : 2);
    }

    private static Quaternionf rotation(Vector3f vector, float strength, float degrees) {
        float length = vector.length();
        if (length < 1e-6f) return new Quaternionf();
        float angle = (float) (Math.toRadians(degrees) * strength * Math.tanh(length));
        return new Quaternionf().rotationAxis(angle, vector.div(length));
    }

    Offset at(double tick, float weight, float pixels, DoubleFunction<Sample> drawing) {
        Sample now = drawing.apply(tick);
        Sample after = now;
        Vector3f gaze = new Vector3f(),
                free = new Vector3f(),
                chest = new Vector3f(),
                tip = new Vector3f();
        for (int i = 0; i < HEAD.length && tick > i * .5; i++) {
            Sample before = drawing.apply(Math.max(0, tick - (i + 1) * .5));
            Vector3f twist = turn(before.chest, after.chest);
            chest.fma(TORSO[i], twist);
            gaze.fma(HEAD[i], turn(before.head, after.head)).fma(.6f * HEAD[i], twist);
            free.fma(ARM[i], new Vector3f(before.other).sub(after.other));
            tip.fma(WEAPON[i], new Vector3f(before.blade).sub(after.blade))
                    .fma(WEAPON[i] / pixels, new Vector3f(before.fist).sub(after.fist));
            after = before;
        }
        // Pivot at the main fist. Only transverse motion can turn the shaft, never roll it.
        Vector3f swing = new Vector3f(now.blade).cross(tip);
        free.mul(.45f * weight * arm / (1 + free.length() / (.4f * pixels)));
        return new Offset(
                rotation(gaze, weight * head, 19),
                free,
                rotation(chest, weight * torso, 14),
                rotation(swing, weight * weapon, 16));
    }

    // Balance clips draw the empty arm directly. Keep the authored elbow and wrist.
    Limb balance(double tick, Limb free, DoubleFunction<Limb> drawing) {
        if (arm == 0) return free;
        Vector3f lag = new Vector3f();
        Quaternionf after = free.turn();
        for (int i = 0; i < ARM.length && tick > i * .5; i++) {
            Quaternionf before = drawing.apply(Math.max(0, tick - (i + 1) * .5)).turn();
            lag.fma(ARM[i], turn(before, after));
            after = before;
        }
        return new Limb(free.at(), rotation(lag, arm, 17).mul(free.turn()), free.bend());
    }

    Stance body(Run run, Clip clip, double tick, float weight, Stance pose, boolean empty) {
        Grip grip = Grip.of(run, clip);
        if (!empty && grip == Grip.FREE) grip = Grip.PAIR;
        var path = run.plan().paths().get(run.node());
        boolean mirrored = run.ask().mirrored();
        Offset offset =
                at(tick, weight, 16, t -> Sample.body(Drawing.body(clip, path, t, mirrored)));
        // Aiming and blending can change the axis after the authored pose.
        Vector3f shaft = pose.main().blade();
        Quaternionf turn = offset.weapon();
        Vector3f axis = new Vector3f(turn.x, turn.y, turn.z);
        axis.fma(-axis.dot(shaft), shaft);
        turn.set(axis.x, axis.y, axis.z, turn.w).normalize();
        return offset.apply(pose, grip);
    }

    OwnHold own(Run run, Clip body, Clip clip, double tick, OwnHold[] hands, boolean main) {
        Grip grip = Grip.of(run, body);
        if (!main && grip == Grip.PAIR) return hands[1];
        if ((main || grip == Grip.SHARED ? weapon : arm) == 0) return hands[main ? 0 : 1];
        return at(tick, 1, 1, t -> Sample.own(Drawing.own(clip, t, run.ask().mirrored())))
                .apply(hands, main, grip);
    }
}
