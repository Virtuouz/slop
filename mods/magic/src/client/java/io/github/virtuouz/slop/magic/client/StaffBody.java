package io.github.virtuouz.slop.magic.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** Draw the solved limbs in player space. The server owns root motion. */
public final class StaffBody {

    private static ModelPart.Cube box(int u, int v, int width, int height, int depth) {
        return cube(u, v, width, height, depth, 0, 64, false);
    }

    private static ModelPart.Cube cube(
            int u,
            int v,
            int width,
            int height,
            int depth,
            float pad,
            int textureHeight,
            boolean mirror) {
        return new ModelPart.Cube(
                u,
                v,
                -width / 2f,
                0,
                -depth / 2f,
                width,
                height,
                depth,
                pad,
                pad,
                pad,
                mirror,
                64,
                textureHeight,
                EnumSet.allOf(Direction.class));
    }

    // Segment UVs continue down the original sleeve and trouser strips.
    private record Pair(
            ModelPart.Cube upper,
            ModelPart.Cube lower,
            int u,
            int v,
            float pad,
            int size,
            boolean mirror) {
        Pair(int u, int v, int width, float pad, int size, boolean mirror) {
            this(
                    cube(u, v, width, 6, 4, pad, size, mirror),
                    cube(u, v + 6, width, 6, 4, pad, size, mirror),
                    u,
                    v,
                    pad,
                    size,
                    mirror);
        }

        void draw(Skin skin, Vec3[] a, int i) {
            skin.limb(upper, a[i], a[i + 1]);
            skin.limb(lower, a[i + 1], a[i + 2]);
        }

        void leg(Skin skin, Vec3[] a, int i, Quaternionf boot) {
            LegSkin.draw(
                    skin.stack,
                    skin.out,
                    skin.light,
                    skin.color,
                    a,
                    i,
                    boot,
                    u,
                    v,
                    pad,
                    size,
                    mirror);
        }
    }

    private static final ModelPart.Cube HEAD = box(0, 0, 8, 8, 8),
            TORSO = box(16, 16, 8, 12, 4),
            HAT = cube(32, 0, 8, 8, 8, .5f, 64, false),
            JACKET = cube(16, 32, 8, 12, 4, .25f, 64, false),
            HELMET = cube(0, 0, 8, 8, 8, 1, 32, false),
            CHEST = cube(16, 16, 8, 12, 4, 1, 32, false),
            WAIST = cube(16, 16, 8, 12, 4, .5f, 32, false),
            CAPE = cube(0, 0, 10, 16, 1, 0, 32, false);
    private static final Pair[] ARM = new Pair[4],
            SLEEVE = new Pair[4],
            LEG = new Pair[2],
            PANTS = new Pair[2],
            PLATE = new Pair[2],
            GREAVE = new Pair[2],
            SHOE = new Pair[2];

    static {
        for (int k = 0; k < 2; k++) {
            boolean left = k == 1;
            LEG[k] = new Pair(left ? 16 : 0, left ? 48 : 16, 4, 0, 64, false);
            PANTS[k] = new Pair(0, left ? 48 : 32, 4, .25f, 64, false);
            PLATE[k] = new Pair(40, 16, 4, 1, 32, left);
            GREAVE[k] = new Pair(0, 16, 4, .5f, 32, left);
            SHOE[k] = new Pair(0, 16, 4, 1, 32, left);
            for (int slim = 0; slim <= 1; slim++) {
                ARM[k + 2 * slim] =
                        new Pair(left ? 32 : 40, left ? 48 : 16, 4 - slim, 0, 64, false);
                SLEEVE[k + 2 * slim] =
                        new Pair(left ? 48 : 40, left ? 48 : 32, 4 - slim, .25f, 64, false);
            }
        }
    }

    private record Skin(PoseStack stack, VertexConsumer out, int light, int color) {
        void part(ModelPart.Cube cube, Vec3 a, Quaternionf q, float length) {
            stack.pushPose();
            stack.translate(a.x, a.y, a.z);
            stack.mulPose(q);
            stack.scale(1, -length, -1);
            cube.compile(stack.last(), out, light, OverlayTexture.NO_OVERLAY, color);
            stack.popPose();
        }

        void limb(ModelPart.Cube cube, Vec3 a, Vec3 b) {
            segment(cube, a, b, .056);
        }

        void segment(ModelPart.Cube cube, Vec3 a, Vec3 b, double overlap) {
            var axis = b.subtract(a);
            part(
                    cube,
                    a,
                    new Quaternionf()
                            .rotationTo(0, -1, 0, (float) axis.x, (float) axis.y, (float) axis.z),
                    (float) (axis.length() + overlap) * 16 / 6);
        }
    }

    private static void armorPart(
            EquipmentSlot slot, Skin metal, Vec3 crown, Vec3[] a, Quaternionf[] q, float height) {
        if (slot == EquipmentSlot.HEAD) metal.part(HELMET, crown, q[0], 1);
        if (slot == EquipmentSlot.CHEST) metal.part(CHEST, a[1], q[1], height);
        if (slot == EquipmentSlot.LEGS) metal.part(WAIST, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            if (slot == EquipmentSlot.CHEST) PLATE[k].draw(metal, a, arm);
            if (slot == EquipmentSlot.LEGS) GREAVE[k].leg(metal, a, arm + 3, q[k + 3]);
            if (slot == EquipmentSlot.FEET) SHOE[k].leg(metal, a, arm + 3, q[k + 3]);
        }
    }

    private record Pose(Vec3[] points, Quaternionf[] rotations) {
        Pose mix(Pose next, double t) {
            Vec3[] p = points.clone();
            Quaternionf[] q = rotations.clone();
            for (int i = 0; i < p.length; i++) p[i] = p[i].lerp(next.points[i], t);
            for (int i = 0; i < q.length; i++)
                q[i] = new Quaternionf(q[i]).slerp(next.rotations[i], (float) t);
            return new Pose(p, q);
        }
    }

    private static final Map<String, Pose[]> clips = new java.util.HashMap<>();

    static {
        try (var in =
                new java.io.DataInputStream(
                        new java.io.BufferedInputStream(
                                StaffBody.class.getResourceAsStream("/staff.bin")))) {
            while (in.available() > 0) {
                String name = in.readUTF();
                Pose[] poses = new Pose[in.readUnsignedShort()];
                for (int i = 0; i < poses.length; i++) {
                    Vec3[] a = new Vec3[22];
                    Quaternionf[] q = new Quaternionf[6];
                    for (int j = 0; j < a.length; j++)
                        a[j] = new Vec3(in.readFloat(), in.readFloat(), in.readFloat());
                    for (int j = 0; j < q.length; j++)
                        q[j] =
                                new Quaternionf(
                                                in.readFloat(),
                                                in.readFloat(),
                                                in.readFloat(),
                                                in.readFloat())
                                        .normalize();
                    poses[i] = new Pose(a, q);
                }
                clips.put(name, poses);
            }
        } catch (java.io.IOException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static final Map<LivingEntity, StaffBody> bodies = new WeakHashMap<>();
    private final Footwork feet = new Footwork();
    private String direction = "MainA";
    private String action = "Idle", last = "";
    private double start, transition, slideUntil, air, land;
    private boolean airborne, running;
    private Pose previous, source;
    private Vec3 palm, gem;
    private Stagger.Recovery phase;
    private double phaseAt;
    private int loggedFrame = -1;

    private void play(String name, double at) {
        action = name;
        start = at;
    }

    static void receive(io.github.virtuouz.slop.magic.api.SpellShape.View view) {
        var world = Minecraft.getInstance().level;
        if (world == null || !(world.getEntity(view.owner()) instanceof AbstractClientPlayer p))
            return;
        var b = bodies.computeIfAbsent(p, k -> new StaffBody());
        var s = view.shape();
        double at = p.tickCount - s.age();
        switch (s.painter().getPath()) {
            case "palm" -> {
                if (s.left() == 0) b.play("Idle", at);
                else if (s.hits() == 0 || !b.action.equals("MainA"))
                    b.play("MainA", at - s.hits() * 20);
            }
            case "recoil" -> b.slideUntil = at + s.left() + (p.isLocalPlayer() ? 0 : 5);
            case "staff_beam" -> {
                if (s.age() == 0) b.play("Beam", at);
            }
            case "departure" -> b.play("Teleport", at - 8);
            case "prison" -> {
                if (s.age() == 0) b.play("Prison", at - 10);
            }
            case "doom_throw" -> b.play("SmallDoom", at);
            case "bubble_break" -> b.play("ShieldBreakReel", p.tickCount - 51);
            case "bubble" -> {
                if (s.left() > 0) {
                    if (s.age() == 0 && s.hits() < 3) {
                        // A new contact can arrive anywhere in the held pose.
                        // Use the ordinary pickup from the current draw even on the same clip.
                        b.last = "";
                        b.play("Bubble", at - (s.hits() == 2 ? 9 : 30));
                    } else if (!b.action.equals("Bubble")) b.play("Bubble", p.tickCount);
                }
            }
        }
    }

    public static Vec3 socket(LivingEntity p, boolean tip, Vec3 fallback) {
        var b = bodies.get(p);
        if (b == null || b.palm == null) return fallback;
        return tip ? b.gem : b.palm;
    }

    static void tick(Minecraft game) {
        if (game.level == null || game.isPaused()) return;
        for (var p : game.level.players()) {
            if (!io.github.virtuouz.slop.magic.impl.cast.ForceStaff.isForceStaff(
                    p.getMainHandItem())) {
                bodies.remove(p);
                continue;
            }
            var b = bodies.computeIfAbsent(p, k -> new StaffBody());
            if (!p.onGround() && !b.airborne && p.hurtTime == 0 && p.getY() - p.yo > .05) {
                b.airborne = true;
                b.air = p.tickCount;
                b.running =
                        p.isSprinting()
                                || p.position().subtract(p.getPosition(0)).horizontalDistance()
                                        > .24;
            }
            if (p.onGround() && b.airborne) b.land = p.tickCount;
            if (p.onGround()) b.airborne = false;
            if (b.action.startsWith("ShieldBreak")) b.feet.release();
            b.feet.tick(
                    p.position(),
                    -Math.toRadians(p.getViewYRot(1)),
                    p.tickCount <= b.slideUntil,
                    at -> {
                        if (!p.onGround() && p.getId() > 0) return p.getY();
                        var top = new Vec3(at.x, p.getY() + .615, at.z);
                        var hit =
                                p.level()
                                        .clip(
                                                new net.minecraft.world.level.ClipContext(
                                                        top,
                                                        top.add(0, -1.8, 0),
                                                        net.minecraft.world.level.ClipContext.Block
                                                                .COLLIDER,
                                                        net.minecraft.world.level.ClipContext.Fluid
                                                                .NONE,
                                                        p));
                        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS
                                ? p.getY()
                                : hit.getLocation().y;
                    });
        }
    }

    private Pose sample(AbstractClientPlayer p, float partial, float yaw) {
        double clock = p.tickCount + (double) partial, age = clock - start;
        var fall = Stagger.recovery(p);
        boolean rolled = fall == null && phase != null && !phase.phase().equals("RISE");
        if (!java.util.Objects.equals(fall, phase)) {
            // Preserve the fractional pickup time across packets. Rounding each
            // receipt to the tick froze the prone pose and skipped the first
            // two frames of the push off the floor.
            if (phase != null
                    && fall != null
                    && Math.abs(clock - phaseAt - (fall.start() - phase.start())) <= 1.5)
                phaseAt += fall.start() - phase.start();
            else phaseAt = clock;
            phase = fall;
        }
        if (fall != null) {
            double progress = Math.clamp((clock - phaseAt) / fall.ticks(), 0, 1);
            age =
                    switch (fall.phase()) {
                        case "LIE" -> 59 + 12 * progress;
                        case "RISE" -> 71 + 10 * progress;
                        default -> 51 + 8 * progress;
                    };
            play("ShieldBreak", clock - age);
        } else if (rolled) {
            age = 61;
            play("ShieldBreakRoll", clock - age);
        }
        if (action.equals("Bubble") ? !p.isUsingItem() : age * 3 >= clips.get(action).length - 1)
            play("Idle", clock);
        String name = action;
        if (name.equals("Bubble") && p.isUsingItem()) age = Math.min(age, 50);
        if (name.equals("Idle")) {
            name =
                    p.isCrouching()
                            ? "Crouch"
                            : feet.travelling
                                    ? feet.running
                                            ? p.isSprinting() ? "TravelSprint" : "Run"
                                            : "Walk"
                                    : "Idle";
            age = clock % ((clips.get(name).length - 1) / 3.);
        }
        if (name.equals("MainA")) {
            if (p.isCrouching() && age < 20) {
                name = "Crouch";
                age += 8;
            } else {
                // A tracker interpolates the retreat for several ticks beyond release.
                // Only choose a new heading on a travelling beat.
                if (age < 1) direction = "MainA";
                if (feet.travelling && age % 20 < 11 && clock > slideUntil)
                    direction = feet.direction;
                name = direction;
            }
        }
        boolean jumping =
                (airborne || land > 0 && clock - land < 10)
                        && (action.equals("MainA") || action.equals("Idle"));
        if (jumping) {
            name = running ? "SprintJump" : "Jump";
            age = airborne ? Math.min(18, 7 + clock - air) : 18.333 + clock - land;
        }
        if (!last.equals(name)) {
            source = previous;
            transition = clock;
            last = name;
        }
        Pose[] clip = clips.get(name);
        double frame = Math.clamp(age * 3, 0, clip.length - 1);
        int i = Math.min((int) frame, clip.length - 2);
        var pose = clip[i].mix(clip[i + 1], frame - i);
        // Jump tracks contain ballistic height in hip and both leg trees.
        // Cancel it before blending. Vanilla travel supplies the world height.
        if (jumping && age >= 7 && age <= 18.333) {
            double rise = pose.points[0].y - clip[21].points[0].y;
            for (int j : new int[] {0, 7, 8, 9, 10, 14, 15, 16, 17})
                pose.points[j] = pose.points[j].add(0, -rise, 0);
        }
        if (source != null && clock - transition < 4)
            pose = source.mix(pose, Footwork.ease((clock - transition) / 4));
        previous = pose;
        Pose result = new Pose(pose.points.clone(), pose.rotations.clone());
        var a = result.points;
        var q = result.rotations;
        if (!jumping && !name.equals("Beam") && !name.startsWith("ShieldBreak"))
            feet.draw(a, q, p.getPosition(partial), yaw, partial);
        else
            for (int j : new int[] {7, 14}) {
                fix(a, j, Footwork.THIGH);
                fix(a, j + 1, Footwork.SHIN);
                fix(a, j + 2, Footwork.ANKLE);
            }
        for (int j : new int[] {1, 2, 3, 4, 5, 6, 11, 12, 13, 18, 19, 20, 21})
            a[j] = a[j].add(a[0]);
        for (int j : new int[] {4, 11}) {
            Vec3 wrist = a[j + 2];
            fix(a, j, .241588);
            fix(a, j + 1, 5 * Footwork.PIXEL);
            for (int h = j == 4 ? 18 : 19; h < (j == 4 ? 19 : 22); h++)
                a[h] = a[h].add(a[j + 2].subtract(wrist));
        }
        if (!name.startsWith("ShieldBreak"))
            q[0] = new Quaternionf().rotationX((float) Math.toRadians(p.getViewXRot(partial)));
        return result;
    }

    private static void fix(Vec3[] a, int j, double length) {
        a[j + 1] = a[j].add(a[j + 1].subtract(a[j]).normalize().scale(length));
    }

    public static boolean render(
            LivingEntity entity,
            float partial,
            PoseStack stack,
            MultiBufferSource buffers,
            int light) {
        if (!(entity instanceof AbstractClientPlayer p)
                || !p.isAlive()
                || p.isInvisible()
                || !io.github.virtuouz.slop.magic.impl.cast.ForceStaff.isForceStaff(
                        p.getMainHandItem())) return false;
        long began = System.nanoTime();
        var player = bodies.computeIfAbsent(p, k -> new StaffBody());
        float yaw = (float) -Math.toRadians(p.getViewYRot(partial));
        var pose = player.sample(p, partial, yaw);
        var q = pose.rotations;
        Vec3 shift = Vec3.ZERO;
        var a = pose.points();
        stack.pushPose();
        stack.translate(shift.x, shift.y, shift.z);
        stack.mulPose(new Quaternionf().rotationY(yaw));
        var skin =
                new Skin(
                        stack,
                        buffers.getBuffer(RenderType.entityCutoutNoCull(p.getSkin().texture())),
                        light,
                        -1);
        var crown = a[3].add(new Vec3(q[0].transform(0, .49f, 0, new org.joml.Vector3f())));
        float height = (float) a[1].distanceTo(a[0]) / .75f;
        skin.part(HEAD, crown, q[0], 1);
        skin.part(TORSO, a[1], q[1], height);
        if (p.isModelPartShown(PlayerModelPart.HAT)) skin.part(HAT, crown, q[0], 1);
        if (p.isModelPartShown(PlayerModelPart.JACKET)) skin.part(JACKET, a[1], q[1], height);
        for (int k = 0; k < 2; k++) {
            int arm = 4 + 7 * k;
            int model = k + (p.getSkin().model() == PlayerSkin.Model.SLIM ? 2 : 0);
            ARM[model].draw(skin, a, arm);
            LEG[k].leg(skin, a, arm + 3, q[k + 3]);
            if (p.isModelPartShown(
                    k == 0 ? PlayerModelPart.RIGHT_SLEEVE : PlayerModelPart.LEFT_SLEEVE))
                SLEEVE[model].draw(skin, a, arm);
            if (p.isModelPartShown(
                    k == 0 ? PlayerModelPart.RIGHT_PANTS_LEG : PlayerModelPart.LEFT_PANTS_LEG))
                PANTS[k].leg(skin, a, arm + 3, q[k + 3]);
        }
        for (var slot :
                new EquipmentSlot[] {
                    EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
                }) {
            var item = p.getItemBySlot(slot);
            if (!(item.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot)
                continue;
            for (var layer : armor.getMaterial().value().layers()) {
                var type = RenderType.armorCutoutNoCull(layer.texture(slot == EquipmentSlot.LEGS));
                int tint =
                        layer.dyeable()
                                ? 0xff000000 | DyedItemColor.getOrDefault(item, 0xa06540)
                                : -1;
                var metal =
                        new Skin(
                                stack,
                                ItemRenderer.getArmorFoilBuffer(buffers, type, item.hasFoil()),
                                light,
                                tint);
                armorPart(slot, metal, crown, a, q, height);
            }
            var trim = item.get(DataComponents.TRIM);
            if (trim != null) {
                var atlas =
                        Minecraft.getInstance()
                                .getModelManager()
                                .getAtlas(Sheets.ARMOR_TRIMS_SHEET);
                var sprite =
                        atlas.getSprite(
                                slot == EquipmentSlot.LEGS
                                        ? trim.innerTexture(armor.getMaterial())
                                        : trim.outerTexture(armor.getMaterial()));
                var sheet = Sheets.armorTrimsSheet(trim.pattern().value().decal());
                armorPart(
                        slot,
                        new Skin(stack, sprite.wrap(buffers.getBuffer(sheet)), light, -1),
                        crown,
                        a,
                        q,
                        height);
            }
        }
        player.palm = p.getPosition(partial).add(a[18].yRot(yaw));
        player.gem = p.getPosition(partial).add(a[19].yRot(yaw));
        var middle = a[20].lerp(a[21], .5);
        stack.translate(middle.x, middle.y, middle.z);
        stack.mulPose(q[5]);
        stack.mulPose(new Quaternionf().rotationZ((float) Math.PI / 4));
        stack.scale(1.42f, 1.42f, 1.42f);
        Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                        p.getMainHandItem(),
                        net.minecraft.world.item.ItemDisplayContext.NONE,
                        light,
                        OverlayTexture.NO_OVERLAY,
                        stack,
                        buffers,
                        p.level(),
                        0);
        stack.popPose();
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment()
                && (System.getProperty("slop.shots", "").contains("revision staff")
                        || "staff10".equals(System.getProperty("slop.filmCommit"))
                        || System.getProperty("slop.duel.side") != null))
            player.audit(p, partial, a, q, System.nanoTime() - began);
        return true;
    }

    private void audit(
            AbstractClientPlayer p, float partial, Vec3[] a, Quaternionf[] q, long nanos) {
        int sample = p.tickCount * 3 + Math.round(partial * 3);
        if (sample == loggedFrame) return;
        loggedFrame = sample;
        if ("staff10".equals(System.getProperty("slop.filmCommit"))) {
            var data = new float[24];
            for (int i = 0; i < 6; i++) {
                data[4 * i] = q[i].w;
                data[4 * i + 1] = q[i].x;
                data[4 * i + 2] = -q[i].z;
                data[4 * i + 3] = q[i].y;
            }
            io.github.virtuouz.slop.magic.SlopMagic.LOGGER.info(
                    "StaffRot {} {}", p.getViewYRot(partial), java.util.Arrays.toString(data));
        }
        io.github.virtuouz.slop.magic.SlopMagic.LOGGER.info(
                "StaffPose {} {} {} {} {} {} {} {}",
                last,
                p.tickCount + partial - start,
                p.getId(),
                p.tickCount + partial,
                nanos,
                p.getPosition(partial),
                q[1].getEulerAnglesYXZ(new org.joml.Vector3f()).y,
                java.util.Arrays.toString(a));
    }
}
