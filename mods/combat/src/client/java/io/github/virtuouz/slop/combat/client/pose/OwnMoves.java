package io.github.virtuouz.slop.combat.client.pose;

import com.mojang.blaze3d.vertex.PoseStack;
import io.github.virtuouz.slop.combat.client.ClientSettings;
import io.github.virtuouz.slop.combat.client.camera.CombatCamera;
import io.github.virtuouz.slop.combat.client.effect.MoveTrails;
import io.github.virtuouz.slop.combat.impl.clip.BodyEyes;
import io.github.virtuouz.slop.combat.impl.clip.Clip;
import io.github.virtuouz.slop.combat.impl.clip.Drawing;
import io.github.virtuouz.slop.combat.impl.clip.Playing;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.Track;
import io.github.virtuouz.slop.combat.impl.move.travel.HammerStep;
import io.github.virtuouz.slop.combat.impl.pose.Holding;
import io.github.virtuouz.slop.combat.impl.pose.Inertia;
import io.github.virtuouz.slop.combat.impl.pose.OwnArm;
import io.github.virtuouz.slop.combat.impl.pose.OwnHold;
import io.github.virtuouz.slop.combat.impl.pose.OwnView;
import io.github.virtuouz.slop.core.api.combat.BladeModel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

/** The own hands in a move, as its clip draws them or else as its path has them. */
final class OwnMoves {
    private static final double EYES = 1.62;
    // A blow goes where the body faces. Looking elsewhere leaves it behind by up to this much.
    private static final float ASIDE = (float) Math.toRadians(30);
    // An arm that only now comes into sight comes up from so far below, in blocks.
    private static final float RISES = 0.7F;

    private OwnMoves() {}

    static final class State {
        final Inertia<OwnHold> main = new Inertia<>(OwnHold::shifted);
        final Inertia<OwnHold> other = new Inertia<>(OwnHold::shifted);
    }

    // Only the local player uses this lookup. A reload replaces the body clip too.
    private record Eyes(
            Clip body, Graph.Node part, String node, @Nullable Clip plain, @Nullable Clip shield) {
        @Nullable
        private static Clip read(ResourceLocation id, Graph.Node part) {
            // Clips.get warns for missing required clips. These two are optional.
            ResourceLocation file = id.withPath("slop_combat/clip/" + id.getPath() + ".clip");
            if (Minecraft.getInstance().getResourceManager().getResource(file).isEmpty()) {
                return null;
            }
            Clip clip = Clips.get(id);
            return OwnHold.covers(clip, part.from() + part.ticks()) ? clip : null;
        }
    }

    @Nullable private static Eyes eyes;

    private static boolean greatHammer(ItemStack stack) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM
                .getKey(stack.getItem())
                .toString()
                .equals("slop_weapons:great_hammer");
    }

    private static Clip hammer(AbstractClientPlayer player) {
        if (!greatHammer(player.getMainHandItem()) || !player.getOffhandItem().isEmpty())
            return null;
        var held = Animations.of(player);
        if (held == null || held.holding() != Holding.BOTH) return null;
        return carryClip();
    }

    @Nullable
    private static Clip carryClip() {
        var clip = Clips.art().clips().get(ResourceLocation.parse("sketch:main"));
        return clip != null && !clip.own().isEmpty() ? clip : null;
    }

    /** A shield's handle runs up the plate and its front faces away from the edge. */
    static ItemGrip shieldGrip(ItemGrip item) {
        Matrix4f display = item.display();
        return new ItemGrip(
                display.transformPosition(new Vector3f(-.5F, -.5F, -.625F)),
                display.transformDirection(new Vector3f(0, 1, 0)).normalize(),
                display.transformDirection(new Vector3f(1, 0, 0)).normalize(),
                display.transformDirection(new Vector3f(0, 1, 0)).length(),
                item.outline(),
                item.edge(),
                display);
    }

    /**
     * Draws one hand, if the player does a move.
     *
     * @return false if everything else may draw it
     */
    static boolean render(
            AbstractClientPlayer player,
            float partial,
            InteractionHand hand,
            ItemStack stack,
            boolean shield,
            float lowered,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light) {
        MovePoses.State state = MovePoses.state(player);
        double time = MovePoses.time(state, partial);
        Playing.Now now = state == null ? null : state.playing.at(time);
        var guard = PlayerPoses.guardFrame(player, partial);
        if (player.isScoping() || player.isUsingItem() && guard == null) return false;
        boolean main = hand == InteractionHand.MAIN_HAND;
        HumanoidArm arm = main ? player.getMainArm() : player.getMainArm().getOpposite();
        int side = arm == HumanoidArm.RIGHT ? 1 : -1;
        OwnHold ready =
                guard == null
                        ? null
                        : Drawing.own(guard.take().clip(), guard.tick(), Bodies.side(player) < 0)[
                                main ? 0 : 1];
        if (now == null || now.weight() <= 0) {
            if (guard == null
                    && io.github.virtuouz.slop.combat.client.effect.Chains.ends(player) != null) {
                if (main && stack.isEmpty() || !main && !stack.isEmpty()) return false;
                var fist = new Vector3f(side * .34f, main ? -.32f : -.25f, main ? -.54f : -.64f);
                var rest =
                        resting(fist, side, new Quaternionf().rotationXYZ(-1.13f, side * .27f, 0));
                return draw(
                        player, partial, lowered, stack, poseStack, buffers, light, main, arm, side,
                        main, false, rest, false, 1, null, null, time, 0);
            }
            if (guard == null) {
                // Equip advances the displayed stack after the inventory changes.
                // Draw both sleeves with that stack, on its one equip clock.
                var chain = DrawnChain.of(player);
                if (!main) return chain != null || hammer(player) != null;
                if (chain == null && !greatHammer(stack)) return false;
                var idle =
                        chain != null
                                ? chain.opening()
                                : player.getMainHandItem().is(stack.getItem())
                                        ? hammer(player)
                                        : carryClip();
                if (idle == null) return false;
                var poses = Drawing.own(idle, 0, side < 0);
                if (poses == null && chain != null) {
                    // Imported opening clips often supply only a body and a weapon path.
                    var id = net.minecraft.resources.ResourceLocation.parse(chain.item());
                    var path =
                            io.github.virtuouz.slop.combat.impl.move.MoveData.path(
                                    player.registryAccess(),
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                            "slop_combat", id.getPath() + "/main"));
                    if (path == null) return false;
                    var window = Minecraft.getInstance().getWindow();
                    var eyes =
                            BodyEyes.sample(
                                    idle,
                                    path,
                                    null,
                                    0,
                                    side < 0,
                                    FirstPerson.outside(player, stack, side < 0),
                                    (float)
                                            Math.tan(
                                                    Math.toRadians(
                                                            CombatCamera.move().fov(70) / 2)),
                                    (float) window.getWidth() / Math.max(1, window.getHeight()));
                    poses = new OwnHold[] {eyes.main(), eyes.other()};
                }
                if (poses == null) return false;
                poseStack.pushPose();
                poseStack.translate(0, -1.35F * lowered, 0);
                draw(
                        player, partial, lowered, stack, poseStack, buffers, light, true, arm, side,
                        true, false, poses[0], false, 1, null, idle, time, 0);
                draw(
                        player,
                        partial,
                        lowered,
                        ItemStack.EMPTY,
                        poseStack,
                        buffers,
                        light,
                        false,
                        arm.getOpposite(),
                        -side,
                        false,
                        false,
                        poses[1],
                        false,
                        1,
                        null,
                        idle,
                        time,
                        0);
                poseStack.popPose();
                return true;
            }
            return draw(
                    player,
                    partial,
                    lowered,
                    stack,
                    poseStack,
                    buffers,
                    light,
                    main,
                    arm,
                    side,
                    main || guard.shield(),
                    guard.shield() && !main && shield,
                    ready,
                    false,
                    guard.weight(),
                    null,
                    null,
                    time,
                    0);
        }
        Run run = now.run();
        if (HammerStep.active(run) && (hammer(player) == null || main && !greatHammer(stack)))
            return false;
        boolean armed = main || run.plan().track(run.node(), Graph.Side.OFF.track()) != null;
        Clip body = Clips.get(run.part().clip());
        if (body != null
                && (eyes == null
                        || eyes.body() != body
                        || eyes.part() != run.part()
                        || !eyes.node().equals(run.node()))) {
            ResourceLocation id = run.part().clip();
            String path = "eye_v2/" + id.getPath() + "/" + run.node();
            eyes =
                    new Eyes(
                            body,
                            run.part(),
                            run.node(),
                            Eyes.read(id.withPath(path), run.part()),
                            Eyes.read(id.withPath(path + "/shield"), run.part()));
        }
        boolean brace = body != null && shield && eyes.shield() != null;
        Clip eye = body == null ? null : brace ? eyes.shield() : eyes.plain();
        boolean plate = (brace || guard != null && shield) && !main;
        if (!armed && !plate && !stack.isEmpty()) {
            // A torch or a shield stays as it is.
            return false;
        }
        Clip clip = eye == null ? body : eye;
        OwnHold[] drawn = clip == null ? null : Drawing.own(clip, now.tick(), run.ask().mirrored());
        boolean derived = clip != null && drawn == null;
        if (derived) {
            drawn = derive(player, run, clip, now.tick());
        }
        if (drawn == null && !armed) {
            return false;
        }
        OwnHold shown = drawn != null ? drawn[main ? 0 : 1] : usual(run, now.tick(), main, side);
        if (!derived && drawn != null && now.kind() != Playing.Kind.HELD) {
            Overlap overlap = Overlap.of(run);
            if (overlap != null && (main || !plate)) {
                shown = overlap.own(run, body, clip, now.tick(), drawn, main);
            }
        }
        if (!derived && eye == null && now.kind() == Playing.Kind.RUNS) {
            float off =
                    (float)
                            Math.toRadians(
                                    Mth.wrapDegrees(
                                            MovePoses.stand(state, partial).yaw()
                                                    - player.getViewYRot(partial)));
            shown = shown.around(-ASIDE * (float) Math.tanh(off / ASIDE));
        }
        boolean simple = derived && run != null && swings(run, clip);
        boolean symmetric = main && halfTurn(run, body);
        Inertia<OwnHold> mending = main ? state.own.main : state.own.other;
        OwnHold corrected =
                mending.at(
                        now.change(),
                        time,
                        // During pickup the carry blend already brings the hands in.
                        // Don't add the previous held press's backswing to it.
                        simple && now.weight() < 1 ? time : state.playing.blendEnd(),
                        shown,
                        symmetric
                                ? (at, from, to, left) -> at.shifted(from.nearHaft(to), to, left)
                                : OwnHold::shifted);
        if (corrected != shown) {
            shown = derived ? corrected : corrected.gripped();
            mending.shown(time, shown);
        }
        if (drawn != null && !plate && !simple && now.kind() == Playing.Kind.RUNS) {
            Overlap overlap = Overlap.of(run);
            if (overlap != null
                    && overlap.pin() != null
                    && (main || Overlap.Grip.of(run, body) == Overlap.Grip.SHARED)) {
                WeaponPin pin = overlap.pin();
                var hit = MovePoses.contact(player, state, run, pin, time);
                if (hit != null && pin.amount(hit, time) > 0) {
                    double tick = hit.run().part().from() + hit.run().tick(hit.time());
                    OwnHold[] hands =
                            derived
                                    ? derive(player, hit.run(), clip, tick)
                                    : Drawing.own(clip, tick, run.ask().mirrored());
                    OwnHold held = hands[main ? 0 : 1];
                    float shift =
                            Drawing.slide(run.track("main_grip"), now.tick())
                                    - Drawing.slide(run.track("main_grip"), tick);
                    held =
                            new OwnHold(
                                    new Vector3f(held.fist()).fma(shift, held.blade()),
                                    held.forearm(),
                                    held.weapon());
                    float weight = pin.amount(hit, time);
                    shown = derived ? shown.shifted(held, shown, weight) : shown.mix(held, weight);
                    mending.shown(time, shown);
                }
            }
        }
        float how = (float) now.weight();
        if (ready != null) {
            shown = ready.mix(symmetric ? shown.nearHaft(ready) : shown, how);
            how = Math.max(how, guard.weight());
        }
        return draw(
                player,
                partial,
                lowered,
                stack,
                poseStack,
                buffers,
                light,
                main,
                arm,
                side,
                armed,
                plate,
                shown,
                symmetric,
                how,
                run,
                clip,
                time,
                now.tick());
    }

    private static OwnHold[] derive(AbstractClientPlayer player, Run run, Clip body, double tick) {
        boolean mirror = run.ask().mirrored();
        float length = FirstPerson.outside(player, player.getMainHandItem(), mirror);
        if (swings(run, body)) {
            if (body.take() != null && body.take().paired()) {
                var blows = run.part().blows();
                double at = tick - run.part().from();
                var right =
                        Animations.swings.sample(
                                blows.stream().filter(b -> !b.track().equals("off")).toList(),
                                at,
                                run.part().ticks(),
                                mirror,
                                false,
                                FirstPerson.fit(player, player.getMainHandItem(), mirror).reach());
                var left =
                        Animations.swings.sample(
                                blows.stream().filter(b -> b.track().equals("off")).toList(),
                                at,
                                run.part().ticks(),
                                !mirror,
                                false,
                                FirstPerson.fit(player, player.getOffhandItem(), !mirror).reach());
                if (right == null) return new OwnHold[] {left[1], left[0]};
                return new OwnHold[] {right[0], left == null ? right[1] : left[0]};
            }
            if (run.plan().id().toString().equals("sketch:scythe"))
                return Animations.swings.compact.sample(
                        run.part().blows(),
                        tick - run.part().from(),
                        run.part().ticks(),
                        mirror,
                        Overlap.Grip.of(run, body) == Overlap.Grip.SHARED,
                        Math.min(length, io.github.virtuouz.slop.combat.impl.move.EyeSwing.LENGTH));
            return Animations.swings.sample(
                    run.part().blows(),
                    tick - run.part().from(),
                    run.part().ticks(),
                    mirror,
                    Overlap.Grip.of(run, body) == Overlap.Grip.SHARED,
                    FirstPerson.fit(player, player.getMainHandItem(), mirror).reach());
        }
        var window = Minecraft.getInstance().getWindow();
        float aspect = (float) window.getWidth() / Math.max(1, window.getHeight());
        float slope = (float) Math.tan(Math.toRadians(CombatCamera.move().fov(70) / 2));
        var support = run.plan().profile().version() == 2 ? ThirdPerson.support(run, body) : null;
        var eyes =
                BodyEyes.sample(
                        body,
                        run.plan().paths().get(run.node()),
                        support,
                        tick,
                        mirror,
                        length,
                        slope,
                        aspect);
        return new OwnHold[] {eyes.main(), eyes.other()};
    }

    private static boolean swings(Run run, Clip body) {
        var blows = run.part().blows();
        return Animations.swings != null
                && !blows.isEmpty()
                && blows.getFirst().swing().isPresent()
                && (body.take() != null && body.take().paired()
                        || Overlap.Grip.of(run, body) != Overlap.Grip.PAIR);
    }

    private static boolean halfTurn(@Nullable Run run, @Nullable Clip clip) {
        return run != null
                && clip != null
                && run.plan().profile().version() == 2
                && Drawing.halfTurn(ThirdPerson.support(run, clip));
    }

    private static boolean draw(
            AbstractClientPlayer player,
            float partial,
            float lowered,
            ItemStack stack,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int light,
            boolean main,
            HumanoidArm arm,
            int side,
            boolean armed,
            boolean plate,
            OwnHold shown,
            boolean symmetric,
            float how,
            @Nullable Run run,
            @Nullable Clip clip,
            double time,
            double tick) {
        boolean derived = clip != null && clip.own().isEmpty();
        boolean simple = derived && run != null && swings(run, clip);
        boolean slim = Bodies.slim(player);
        boolean left = arm == HumanoidArm.LEFT;
        ItemDisplayContext context =
                left
                        ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                        : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND;
        ItemGrip model = stack.isEmpty() ? null : ItemGrip.of(player, stack, context, left);
        ItemGrip item = plate ? shieldGrip(model) : model;
        var ready = PlayerPoses.of(player, partial);
        var carry = ready == null ? null : ready.body();
        OwnView.Held before = before(player, carry, stack, main, left);
        float down = 0;
        if (before != null && carry.contextual()) {
            down = !main && carry.holding() == Holding.PAIR ? lowered : (float) carry.lowered();
        }
        float hidden = 0;
        OwnHold base;
        if (before != null) {
            base =
                    new OwnHold(
                            new Vector3f(before.arm().fist()).add(0, -.7F * down, 0),
                            before.arm().forearm(),
                            MovePoses.weapon(before.blade(), before.flat()));
        } else if (item != null) {
            // The game shows no arm there. It comes to its weapon from below.
            Vector3f grip = new Vector3f(side * 0.56F, -0.52F, -0.72F).add(item.grip());
            base = resting(grip, side, MovePoses.weapon(item.blade(), item.face()));
            hidden = RISES * (1 - how);
        } else {
            base =
                    resting(
                            new Vector3f(side * 0.4F, -1.2F, -0.6F),
                            side,
                            new Quaternionf().rotationX((float) Math.toRadians(-90)));
        }
        var idle = run == null && clip != null && clip == carryClip() ? clip : hammer(player);
        boolean authored =
                idle != null
                        && (run == null && clip == idle || run != null && HammerStep.active(run));
        boolean mirror = Bodies.side(player) < 0;
        if (idle != null) {
            base = Drawing.own(idle, 0, mirror)[main ? 0 : 1];
            hidden = 0;
        }
        if (symmetric && how < 1) shown = shown.nearHaft(base);
        OwnHold held = base.mix(shown, how);
        if (!player.isInvisible()) {
            poseStack.pushPose();
            Vector3f back = new Vector3f(held.forearm()).mul(-hidden);
            poseStack.translate(back.x, back.y, back.z);
            OwnArm sleeve;
            if (idle != null) {
                String key = main ? "elbow_r" : "elbow_l";
                var rest = idle.own().get(key).at(0);
                var elbow = Drawing.seen(rest.place(), mirror);
                var rotation = Drawing.seen(rest, mirror);
                if (authored) {
                    var joint = clip.own().get(key).at(tick);
                    elbow.lerp(Drawing.seen(joint.place(), mirror), how);
                    rotation.slerp(Drawing.seen(joint, mirror), how);
                } else {
                    // A vault sends the fist beyond the ordinary sleeve length.
                    var root =
                            simple
                                    ? new Vector3f(held.fist()).fma(-1.09F, held.forearm())
                                    : new Vector3f(side * .84F, -1.28F, -.4F);
                    elbow.lerp(root, how);
                    rotation.slerp(held.weapon(), how);
                }
                sleeve = OwnArm.grip(held, elbow, rotation, side, slim);
            } else
                sleeve =
                        derived && !simple
                                ? OwnArm.bent(held, side, main ? side : -side, slim)
                                : held.arm(side, slim);
            FirstPerson.arm(player, sleeve, arm, poseStack, buffers, light);
            var ends = io.github.virtuouz.slop.combat.client.effect.Chains.ends(player);
            if (ends != null) ends.own(player, main, held.fist(), poseStack, buffers);
            poseStack.popPose();
        }
        if (plate) {
            FirstPerson.item(
                    player,
                    stack,
                    context,
                    item,
                    held.fist(),
                    held.blade(),
                    held.flat(),
                    Mth.lerp(how, 1F, FirstPerson.ONE_HANDED / item.length()),
                    left,
                    poseStack,
                    buffers,
                    light,
                    at -> {});
        } else if (item != null && armed && !MovePoses.isLoose(player, main)) {
            // From the size that the game shows it in to the one that fits the arm.
            float usual = before != null ? FirstPerson.length(player, stack, left) : item.length();
            float target =
                    derived
                            ? FirstPerson.outside(player, stack, left)
                            : FirstPerson.length(player, stack, left);
            float length = authored ? .70F : simple ? usual : Mth.lerp(how, usual, target);
            float scale = length / item.length();
            Vector3f grip =
                    before != null && carry.contextual()
                            ? before.gripDuring(held, how)
                            : held.fist();
            if (authored)
                grip =
                        new Vector3f(held.fist())
                                .fma(.425F - .70F * 1.39375F / 1.7125F, held.blade());
            else if (simple) grip = FirstPerson.fit(player, stack, left).grip(held);
            else if (main && run != null) grip = origin(run, tick, grip, held, how);
            MultiBufferSource shaft = buffers;
            if (idle != null) {
                var matrix = poseStack.last().pose();
                var end =
                        matrix.transformPosition(
                                new Vector3f(held.fist()).fma(-.255F, held.blade()));
                var axis = matrix.transformDirection(new Vector3f(held.blade())).normalize();
                shaft = layer -> new GloveEnd(buffers.getBuffer(layer), end, axis);
            }
            FirstPerson.item(
                    player,
                    stack,
                    context,
                    item,
                    grip,
                    held.blade(),
                    held.flat(),
                    scale,
                    left,
                    poseStack,
                    shaft,
                    light,
                    // Also as it runs out: what the last blow left still fades.
                    at -> {
                        if (run != null)
                            trail(player, item, at, run, clip, main, side, scale, time, buffers);
                    });
        }
        return true;
    }

    private static Vector3f origin(Run run, double tick, Vector3f fist, OwnHold held, float how) {

        float slide = Drawing.slide(run.track("main_grip"), tick);
        return slide == 0 ? fist : new Vector3f(fist).fma(-slide * how, held.blade());
    }

    private static void trail(
            AbstractClientPlayer player,
            ItemGrip item,
            PoseStack drawn,
            Run run,
            @Nullable Clip clip,
            boolean main,
            int side,
            float scale,
            double time,
            MultiBufferSource buffers) {
        BladeModel.Edge edge = item.edge().orElse(null);
        if (edge == null || ClientSettings.get().trail() <= 0) {
            return;
        }
        DrawnEdge path =
                new DrawnEdge(
                        Vec3.ZERO,
                        time,
                        new Matrix4f(drawn.last().pose()),
                        then -> held(player, run, clip, then, main, side, item, scale),
                        item,
                        edge);
        MoveTrails.own(player, main ? Graph.Side.MAIN : Graph.Side.OFF, time, path, buffers);
    }

    /** Where the drawing alone has a weapon at a moment of the run. */
    private static Matrix4f held(
            AbstractClientPlayer player,
            Run run,
            @Nullable Clip clip,
            double time,
            boolean main,
            int side,
            ItemGrip item,
            float scale) {
        double tick = run.part().from() + run.tick(time);
        OwnHold[] drawn = clip == null ? null : Drawing.own(clip, tick, run.ask().mirrored());
        boolean derived = clip != null && drawn == null;
        if (derived) drawn = derive(player, run, clip, tick);
        OwnHold at = drawn != null ? drawn[main ? 0 : 1] : usual(run, tick, main, side);
        Overlap overlap = Overlap.of(run);
        Clip body = overlap == null ? null : Clips.get(run.part().clip());
        if (!derived && drawn != null && overlap != null && body != null) {
            at = overlap.own(run, body, clip, tick, drawn, main);
        }
        return new Matrix4f()
                .translation(
                        derived && swings(run, clip)
                                ? FirstPerson.fit(player, player.getMainHandItem(), side < 0)
                                        .grip(at)
                                : main ? origin(run, tick, at.fist(), at, 1) : at.fist())
                .rotate(item.turn(at.blade(), at.flat()))
                .scale(scale)
                .translate(-item.grip().x, -item.grip().y, -item.grip().z);
    }

    private static OwnHold resting(Vector3f fist, int side, Quaternionf weapon) {
        return OwnHold.of(fist, new Vector3f(side * 0.6F, -1.1F, -0.1F), weapon);
    }

    /** What the drawn animations of today have this hand do, or null. */
    @Nullable
    private static OwnView.Held before(
            AbstractClientPlayer player,
            @Nullable PlayerPoses.Body body,
            ItemStack stack,
            boolean main,
            boolean left) {
        if (body == null || player.getMainHandItem().isEmpty()) {
            return null;
        }
        int side = Bodies.side(player);
        ItemStack weapon = player.getMainHandItem();
        float length =
                !main && body.holding() == Holding.PAIR && !stack.isEmpty()
                        ? FirstPerson.length(player, stack, left)
                        : FirstPerson.length(player, weapon, side < 0);
        OwnView view = OwnView.of(body.pose(), side, length, body.holding(), Bodies.slim(player));
        return main ? view.main() : body.holding() == Holding.ONE ? null : view.other();
    }

    private static OwnHold usual(Run run, double tick, boolean main, int side) {
        Graph.Side hand = main ? Graph.Side.MAIN : Graph.Side.OFF;
        Track track = run.plan().track(run.node(), hand.track());
        boolean mirrored = run.ask().mirrored();
        if (track == null) {
            return resting(new Vector3f(side * 0.4F, -0.7F, -0.6F), side, new Quaternionf());
        }
        Track.Pose at = track.at(tick);
        Vector3f fist = Drawing.seen(new Vector3d(at.place()).sub(0, EYES, 0), mirrored);
        return OwnHold.usual(fist, Drawing.seen(at, mirrored), side);
    }
}
