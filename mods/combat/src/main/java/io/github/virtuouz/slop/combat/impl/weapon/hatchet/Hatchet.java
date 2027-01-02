package io.github.virtuouz.slop.combat.impl.weapon.hatchet;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.move.*;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.weapon.*;
import io.github.virtuouz.slop.core.api.combat.Immovable;
import java.util.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

/** A hook belongs to one contact. Torn owns the equipment clock and the only display. */
public final class Hatchet implements WeaponRule {
    private record Hook(
            LivingEntity victim,
            EquipmentSlot slot,
            ItemStack stack,
            ItemStack tool,
            long expires) {}

    private final Map<ServerPlayer, Hook> hooks = new WeakHashMap<>();
    private final Map<ServerPlayer, Long> linkUntil = new WeakHashMap<>();
    private final Map<ServerPlayer, Double> rushed = new WeakHashMap<>();
    private final List<Cast> casts = new ArrayList<>();

    public Hatchet() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            hooks.entrySet()
                    .removeIf(e ->
                            e.getKey().isRemoved()
                                    || e.getKey().level() == level
                                            && e.getValue().expires < level.getGameTime());
            casts.removeIf(c -> {
                if (c.image.isRemoved()) {
                    if (c.shell != null) c.shell.discard();
                    return true;
                }
                if (c.image.level() == level) {
                    c.step(level);
                    if (c.shell != null && !c.resting) {
                        c.shell.pose(c.age, c.settled);
                        c.resting = c.settled;
                    }
                }
                return false;
            });
        });
    }

    @Override
    public String kind() {
        return "slop_combat:hatchet";
    }

    public static EquipmentSlot piece(LivingEntity victim) {
        for (var slot :
                List.of(
                        EquipmentSlot.OFFHAND,
                        EquipmentSlot.MAINHAND,
                        EquipmentSlot.HEAD,
                        EquipmentSlot.CHEST,
                        EquipmentSlot.LEGS,
                        EquipmentSlot.FEET)) {
            ItemStack stack = victim.getItemBySlot(slot);
            if (!Torn.hidden(victim, slot)
                    && (slot.isArmor()
                            ? stack.getItem() instanceof ArmorItem
                            : stack.getItem() instanceof ShieldItem)) return slot;
        }
        return null;
    }

    private Branch branch(String name, int delay) {
        return new Branch(ResourceLocation.parse(kind() + "/" + name), delay, false);
    }

    @Override
    public Choice choose(ServerPlayer p, Run run, Steering keys) {
        if (run != null || p.serverLevel().getGameTime() <= linkUntil.getOrDefault(p, -1L))
            return null;
        hooks.remove(p);
        var hold = branch(p.getOffhandItem().is(Items.SHIELD) ? "covered" : "special", 36);
        if (!p.getOffhandItem().isEmpty())
            return new Choice(
                    branch(p.getOffhandItem().is(Items.SHIELD) ? "shield" : "plain", 0), hold);
        var target =
                p
                        .serverLevel()
                        .getEntitiesOfClass(
                                LivingEntity.class,
                                p.getBoundingBox().inflate(4),
                                e ->
                                        e != p
                                                && e.isAlive()
                                                && p.hasLineOfSight(e)
                                                && e.position()
                                                                .subtract(p.position())
                                                                .normalize()
                                                                .dot(p.getLookAngle())
                                                        > .7)
                        .stream()
                        .min(Comparator.comparingDouble(e -> p.distanceToSqr(e)))
                        .orElse(null);
        var slot = target == null ? null : piece(target);
        if (slot == null) return new Choice(branch("plain", 0), hold);
        if (Immovable.is(target)) return new Choice(branch("leg", 0), branch("charge", 36));
        return new Choice(
                switch (slot) {
                    case HEAD -> branch("high", 0);
                    case LEGS, FEET -> branch("low", 0);
                    default -> null;
                },
                hold);
    }

    @Override
    public void pressed(ServerPlayer p, Run run, PressResult result) {
        if (run != null && result == PressResult.DISCARDED) rushed.put(p, run.start());
    }

    @Override
    public double force(ServerPlayer p, Run run, Entity victim) {
        // Inside the arc the haft gets there first. Leave room for the bit.
        double miss = Math.abs(p.distanceTo(victim) - 1.28);
        double bite = .24 + .86 * Math.clamp((.18 - miss) / .13, 0, 1);
        // A rushed swing can still hit squarely ahead but cannot wrench or cleave well.
        double facing = p.getLookAngle().dot(victim.position().subtract(p.position()).normalize());
        if (Objects.equals(rushed.get(p), run.start())) {
            return .14 + .54 * Math.clamp((facing - .87) / .12, 0, 1);
        }
        if (run.node().endsWith("left") || run.node().endsWith("right")) return 2.25;
        // A straight chop only grazes bodies beside the edge. Step across to cleave.
        return bite * (.4 + .6 * Math.clamp((facing - .85) / .13, 0, 1));
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer p, Run run, Graph.Blow blow, Contact contact, Entity target) {
        if (Objects.equals(rushed.get(p), run.start())) return Resolution.NORMAL;
        if (target instanceof LivingEntity victim) {
            double height = (contact.place().y - victim.getY()) / victim.getBbHeight();
            var slot =
                    victim.isBlocking()
                            ? LivingEntity.getSlotForHand(victim.getUsedItemHand())
                            : height > .68
                                    ? EquipmentSlot.HEAD
                                    : height > .45
                                            ? EquipmentSlot.CHEST
                                            : height > .18
                                                    ? EquipmentSlot.LEGS
                                                    : EquipmentSlot.FEET;
            if (Torn.hidden(victim, slot) && !Torn.inactive(victim, slot)) {
                outline(p.serverLevel(), victim, slot);
                victim.playSound(SoundEvents.SHIELD_BLOCK, .5f, 1.6f);
            }
        }
        return Resolution.NORMAL;
    }

    @Override
    public void hit(ServerPlayer p, Run run, Graph.Blow blow, Entity target) {
        if (!(target instanceof LivingEntity v) || !p.getOffhandItem().isEmpty()) return;
        if (run.plan().id().getPath().endsWith("/plain")
                || !Set.of("main_0", "special_0").contains(blow.id())) return;
        if (Objects.equals(rushed.get(p), run.start())) return;
        var slot = piece(v);
        if (slot == null || !v.isAlive() || hooks.containsKey(p)) return;
        long now = p.serverLevel().getGameTime();
        hooks.put(p, new Hook(v, slot, v.getItemBySlot(slot), p.getMainHandItem(), now + 16));
        if (v instanceof Mob mob && Wrench.bite(mob))
            io.github.virtuouz.slop.combat.impl.StaggerBars.interrupt(mob, p);
    }

    @Override
    public void tick(ServerPlayer p, Run run) {
        Hook h = hooks.get(p);
        if (h == null) return;
        if (h.victim instanceof Mob mob && PiecePath.checked(mob)) PiecePath.interrupt(mob);
        boolean special = run.node().equals("release");
        if (!special && !run.node().equals("follow_1")) return;
        if (run.part().from() + run.tick(p.getServer().getTickCount()) < (special ? 49 : 19) - 1)
            return;
        hooks.remove(p);
        // A normal counter can lift the boots during extraction without interrupting
        // the attack. Require support below the feet, not the grounded network flag.
        if ((!p.onGround() && p.level().noCollision(p, p.getBoundingBox().move(0, -.9, 0)))
                || Objects.equals(rushed.get(p), run.start())
                || p.getMainHandItem() != h.tool
                || !p.getOffhandItem().isEmpty()
                || !h.victim.isAlive()
                || h.victim.level() != p.level()
                || h.victim.getItemBySlot(h.slot) != h.stack
                || p.distanceToSqr(h.victim) > 6.25
                || !p.hasLineOfSight(h.victim)
                || h.victim.isBlocking()) return;
        var level = p.serverLevel();
        var box = h.victim.getBoundingBox().inflate(.2);
        var before = level.getEntitiesOfClass(Display.ItemDisplay.class, box);
        if (!Torn.tear(h.victim, h.slot, Vec3.ZERO)) return;
        // Synchronous spawn, exact stack and position. Never adopt an existing display.
        for (var image : level.getEntitiesOfClass(Display.ItemDisplay.class, box)) {
            if (!before.contains(image)
                    && image.position().equals(h.victim.getEyePosition())
                    && image.getSlot(0).get().is(h.stack.getItem())) {
                casts.add(new Cast(p, image, special, h.victim, h.slot, run.action()));
                break;
            }
        }
    }

    @Override
    public void over(ServerPlayer p, Run run) {
        // A local key-up can arrive after the hit node has ended. Let the
        // shared link clock consume it instead of starting a new opener.
        if ((run.hurt() || run.node().equals("follow_1"))
                && !run.part().links().isEmpty()
                && p.getServer().getTickCount() >= run.end()) {
            linkUntil.put(p, p.serverLevel().getGameTime() + 3);
        } else {
            hooks.remove(p);
            linkUntil.remove(p);
        }
        rushed.remove(p);
    }

    private static void outline(ServerLevel level, LivingEntity body, EquipmentSlot slot) {
        double y =
                switch (slot) {
                    case HEAD -> body.getEyeY();
                    case FEET -> body.getY(.1);
                    case LEGS -> body.getY(.32);
                    default -> body.getY(.62);
                };
        for (int i = 0; i < 16; i++) {
            double angle = i * Math.PI / 8;
            level.sendParticles(
                    ParticleTypes.ELECTRIC_SPARK,
                    body.getX() + .34 * Math.cos(angle),
                    y,
                    body.getZ() + .34 * Math.sin(angle),
                    1,
                    0,
                    0,
                    0,
                    0);
        }
    }

    private static final class Cast {
        final ServerPlayer owner;
        final Display.ItemDisplay image;
        final ItemStack tool;
        final boolean special;
        PiecePath path;
        final LivingEntity wearer;
        final EquipmentSlot slot;
        final long start;
        final int action;
        final Worn shell;
        boolean resting;
        boolean settled;
        final LivePass pass = new LivePass();
        final WeaponActions.Flight flight = new WeaponActions.Flight();
        Vec3 velocity = Vec3.ZERO;
        int age;
        boolean harmless;
        boolean bounced;

        double pivot() {
            if (shell == null) return 0;
            return switch (slot) {
                case HEAD -> 1.66;
                case CHEST -> 1.08;
                case LEGS -> .51;
                default -> .14;
            };
        }

        void publish(Vec3 from, Vec3 to, double speed) {
            path = new PiecePath(from, to, image.level().getGameTime(), speed, pivot());
            Entity visible = shell == null ? image : shell;
            visible.setAttached(PiecePath.PATH, path);
        }

        Vec3 grip(double forward, double height) {
            return owner.position()
                    .add(
                            new Vec3(slot == EquipmentSlot.CHEST ? .99 : .87, height, forward)
                                    .yRot((float) -Math.toRadians(owner.getYRot())));
        }

        Cast(
                ServerPlayer p,
                Display.ItemDisplay image,
                boolean special,
                LivingEntity wearer,
                EquipmentSlot slot,
                int action) {
            this.action = action;
            this.wearer = wearer;
            this.slot = slot;
            start = wearer.level().getGameTime();
            owner = p;
            this.image = image;
            shell = Worn.attach(image, slot);
            tool = p.getMainHandItem();
            this.special = special;
            path =
                    new PiecePath(
                            image.position(),
                            grip(-.26, 1.24),
                            start,
                            -1,
                            pivot(),
                            grip(1.12, 1.68)
                                    .add(
                                            new Vec3(.47, 0, 0)
                                                    .yRot(
                                                            (float)
                                                                    -Math.toRadians(
                                                                            owner.getYRot()))));
            Entity visible = shell == null ? image : shell;
            visible.setAttached(PiecePath.PATH, path);
        }

        void launch(ServerLevel level) {
            Vec3 look = owner.getLookAngle();
            double range = special ? 9 : 7;
            Vec3 startPoint = image.position();
            Vec3 aim = startPoint.add(look.scale(range));
            double best = Math.cos(Math.toRadians(12));
            for (var target :
                    level.getEntitiesOfClass(
                            LivingEntity.class,
                            image.getBoundingBox().inflate(range),
                            e ->
                                    io.github.virtuouz.slop.combat.impl.Targets.sweptUp(owner, e)
                                            && owner.hasLineOfSight(e))) {
                Vec3 center =
                        target.getBoundingBox().getCenter().lerp(target.getEyePosition(), .52);
                double alignment =
                        look.dot(
                                target.getEyePosition()
                                        .subtract(owner.getEyePosition())
                                        .normalize());
                if (alignment > best && center.distanceTo(startPoint) <= range) {
                    aim = center;
                    best = alignment;
                }
            }
            publish(startPoint, aim, 1.25);
        }

        void step(ServerLevel level) {
            long elapsed = level.getGameTime() - start;
            if (elapsed == 50) outline(level, wearer, slot);
            if (elapsed == 99) {
                level.sendParticles(
                        ParticleTypes.POOF,
                        image.getX(),
                        image.getY() + .1,
                        image.getZ(),
                        6,
                        .12,
                        .08,
                        .12,
                        .01);
                wearer.playSound(SoundEvents.ARMOR_EQUIP_IRON.value(), .45f, 1.6f);
            }
            if (settled) return;
            bounced = false;
            age = (int) elapsed;
            if (age <= 8 && !harmless) {
                var run = Engine.of(owner).orElse(null);
                boolean linking = run == null && age < 7 && !special;
                if (!owner.isAlive()
                        || owner.level() != level
                        || owner.getMainHandItem() != tool
                        || !owner.getOffhandItem().isEmpty()
                        || !linking
                                && (run == null
                                        || run.action()
                                                != action + ("follow_2".equals(run.node()) ? 1 : 0)
                                        || !(special
                                                ? run.node().equals("release")
                                                : run.node().equals("follow_2")
                                                        || age < 8
                                                                && run.node()
                                                                        .equals("follow_1")))) {
                    harmless = true;
                } else {
                    Vec3 goal = path.at(level.getGameTime());
                    if (age >= 5 && age < 8) {
                        goal = grip(-.26, 1.24);
                        if (age == 7)
                            publish(goal, grip(.35, 1.32), goal.distanceTo(grip(.35, 1.32)));
                        else if (goal.distanceToSqr(path.to()) > 1e-8) publish(goal, goal, 0);
                    }
                    var ray =
                            level.clip(
                                    new ClipContext(
                                            image.position(),
                                            goal,
                                            ClipContext.Block.COLLIDER,
                                            ClipContext.Fluid.NONE,
                                            image));
                    image.setPos(ray.getLocation());
                    if (ray.getType() == HitResult.Type.BLOCK) {
                        harmless = true;
                        publish(image.position(), image.position(), 0);
                        return;
                    }
                    if (age == 8) launch(level);
                    return;
                }
            }
            Vec3 a = image.position();
            Vec3 b = harmless ? a.add(velocity) : path.at(level.getGameTime());
            if (!harmless) velocity = b.subtract(a);
            var wall =
                    level.clip(
                            new ClipContext(
                                    a,
                                    b,
                                    ClipContext.Block.COLLIDER,
                                    ClipContext.Fluid.NONE,
                                    image));
            b = wall.getLocation();
            if (!harmless && !owner.isRemoved() && owner.isAlive() && owner.level() == level) {
                var part = new LivePass.Part("gear", 1, .14, special ? 1.75 : 1.4, 1);
                for (var hit : pass.sweep(owner, List.of(new LivePass.Segment(part, a, a, b, b)))) {
                    if (!flight.hit(hit.body().getUUID())) continue;
                    if (!hit.apply(
                            owner,
                            owner.getAttributeValue(
                                    net.minecraft.world.entity.ai.attributes.Attributes
                                            .ATTACK_DAMAGE),
                            20)) continue;
                    level.sendParticles(
                            ParticleTypes.ELECTRIC_SPARK,
                            hit.point().x,
                            hit.point().y,
                            hit.point().z,
                            12,
                            .1,
                            .12,
                            .1,
                            .09);
                    b = hit.point();
                    hit.body().playSound(SoundEvents.SHIELD_BLOCK, 1, 1.2f);
                    velocity = velocity.scale(.35).add(0, .18, 0);
                    harmless = true;
                    bounced = true;
                    break;
                }
            }
            if (!harmless && b.distanceToSqr(path.to()) < 1e-6) harmless = true;
            image.setPos(b);

            velocity = velocity.scale(image.isInWater() ? .8 : .98).add(0, -.08, 0);
            if (!bounced && wall.getType() == HitResult.Type.BLOCK) {
                harmless = true;
                if (wall.getDirection() == net.minecraft.core.Direction.UP) {
                    image.setPos(b.add(0, slot == EquipmentSlot.HEAD ? .32 : .19, 0));
                    image.setXRot(90);
                    settled = true;
                } else {
                    image.setPos(
                            b.add(
                                    Vec3.atLowerCornerOf(wall.getDirection().getNormal())
                                            .scale(.01)));
                    velocity = new Vec3(0, -.08, 0);
                }
            }
            if (harmless) {
                if (settled && shell != null) {
                    shell.pose(age, true);
                    shell.setAttached(
                            PiecePath.PATH,
                            new PiecePath(
                                    shell.position(), shell.position(), level.getGameTime(), 0, 0));
                } else
                    publish(
                            image.position(),
                            bounced || settled ? image.position() : image.position().add(velocity),
                            velocity.length());
            }
        }
    }
}
