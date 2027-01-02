package io.github.virtuouz.slop.combat.impl.weapon.mace;

import io.github.virtuouz.slop.combat.api.Steering;
import io.github.virtuouz.slop.combat.impl.Knockdown;
import io.github.virtuouz.slop.combat.impl.ability.States;
import io.github.virtuouz.slop.combat.impl.move.Contact;
import io.github.virtuouz.slop.combat.impl.move.Graph;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.weapon.BodyPose;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponRule;
import io.github.virtuouz.slop.combat.impl.weapon.WeaponSession;
import io.github.virtuouz.slop.core.impl.gear.Harm;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.phys.Vec3;

/** Damage stays in the ordinary strike pipeline. Only a confirmed contact spends an opening. */
public final class Mace implements WeaponRule {
    private static final ResourceLocation PIN = ResourceLocation.parse("slop_combat:mace_pin");
    private static final Set<String> SWEEPS =
            Set.of(
                    "main_4",
                    "primed_1",
                    "signature_4",
                    "main_0",
                    "right_0",
                    "left_0",
                    "sprint_0",
                    "special_2",
                    "link_right_1",
                    "link_left_1",
                    "link_sprint_1");

    private record Pin(WeaponSession session, Vec3 anchor, ServerPlayer owner) {}

    private final Map<Mob, Pin> pins = new IdentityHashMap<>();
    private static final ResourceLocation RUSHED =
            ResourceLocation.parse("slop_combat:mace_rushed");
    private final Set<ServerPlayer> rushed = new java.util.HashSet<>();

    private record Mistake(double start, long at, int count) {}

    private final Map<ServerPlayer, Mistake> early = new WeakHashMap<>();

    private record Flight(ServerPlayer owner, long until) {}

    private record Impact(long at, int duration, int dust) {}

    private final Map<Mob, Flight> flights = new IdentityHashMap<>();
    private final Map<Mob, Impact> impacts = new IdentityHashMap<>();
    private final Map<ServerPlayer, Long> hurt = new WeakHashMap<>();

    private void launch(Mob body, ServerPlayer owner) {
        var away = body.position().subtract(owner.position()).multiply(1, 0, 1).normalize();
        BodyPose.eject(body, away.scale(.30).add(0, .27, 0));
        flights.put(body, new Flight(owner, body.level().getGameTime() + 10));
    }

    private void advanceEffects() {
        impacts.entrySet()
                .removeIf(entry -> {
                    var body = entry.getKey();
                    var cue = entry.getValue();
                    if (!body.isAlive() || body.isRemoved()) return true;
                    if (body.level().getGameTime() < cue.at) return false;
                    crack(body, cue.duration);
                    earth(body, cue.dust);
                    body.playSound(net.minecraft.sounds.SoundEvents.ANVIL_LAND, .6f, .68f);
                    return true;
                });
        flights.entrySet()
                .removeIf(entry -> {
                    var body = entry.getKey();
                    var shot = entry.getValue();
                    var owner = shot.owner;
                    if (body.isRemoved()
                            || !owner.isAlive()
                            || owner.level() != body.level()
                            || body.level().getGameTime() > shot.until) return true;
                    for (var other :
                            body.level()
                                    .getEntitiesOfClass(
                                            Mob.class,
                                            body.getBoundingBox().inflate(.05),
                                            m ->
                                                    m != body
                                                            && m.isAlive()
                                                            && !owner.isAlliedTo(m)
                                                            && owner.canAttack(m))) {
                        io.github.virtuouz.slop.core.api.combat.Stagger.add(
                                other, owner, Harm.isBoss(other) ? 20 : 10);
                        if (!WeaponSession.fixed(other) && !WeaponSession.nailed(other)) {
                            other.knockback(
                                    .45, owner.getX() - other.getX(), owner.getZ() - other.getZ());
                        }
                        other.playSound(
                                net.minecraft.sounds.SoundEvents.PLAYER_ATTACK_STRONG, .7f, .6f);
                        return true;
                    }
                    return false;
                });
    }

    private record Crack(ServerLevel level, BlockPos pos, long until) {}

    private final Map<Integer, Crack> cracks = new HashMap<>();

    private void crack(Mob mob, int ticks) {
        var level = (ServerLevel) mob.level();
        var pos = BlockPos.containing(mob.getX(), mob.getY() - .04, mob.getZ());
        if (level.getBlockState(pos).isAir()) return;
        int key = -mob.getId();
        cracks.put(key, new Crack(level, pos, level.getGameTime() + ticks));
        level.destroyBlockProgress(key, pos, 9);
    }

    public Mace() {
        // A moving melee goal can still swing after the shared fall ends.
        ServerLivingEntityEvents.ALLOW_DAMAGE.register((body, source, amount) ->
                !(source.getDirectEntity() instanceof Mob mob
                        && pins.containsKey(mob)
                        && WeaponSession.nailed(mob)));
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            clearPenalty();
            cracks.clear();
            pins.clear();
            flights.clear();
            impacts.clear();
            hurt.clear();
            early.clear();
        });
        ServerLivingEntityEvents.AFTER_DAMAGE.register((body, source, base, taken, blocked) -> {
            if (body instanceof ServerPlayer player && taken > 0 && !blocked)
                hurt.put(player, player.level().getGameTime());
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            clearPenalty();
            advanceEffects();
            cracks.entrySet()
                    .removeIf(entry -> {
                        var c = entry.getValue();
                        if (c.level.getGameTime() < c.until) return false;
                        c.level.destroyBlockProgress(entry.getKey(), c.pos, -1);
                        return true;
                    });
            for (var mob : List.copyOf(pins.keySet())) {
                var pin = pins.get(mob);
                // Shorten the shared death arc so the body settles before despawn.
                if (!mob.isAlive() && !mob.isRemoved() && mob.deathTime <= 1) {
                    launch(mob, pin.owner);
                }
                if (!WeaponSession.nailed(mob)
                        || !mob.isAlive()
                        || mob.isRemoved()
                        || mob.distanceToSqr(pin.anchor) > 1
                        || !supported(mob)) {
                    release(mob);
                    continue;
                }
            }
        });
    }

    public String kind() {
        return "slop_combat:mace";
    }

    public static boolean supported(Mob mob) {
        var feet = mob.getBoundingBox();
        return !mob.isInWaterOrBubble()
                && !mob.isInLava()
                && !mob.isPassenger()
                && !mob.level().noCollision(mob, feet.deflate(.06, 0, .06).move(0, -.06, 0));
    }

    public static boolean opening(Mob mob) {
        return !WeaponSession.fixed(mob)
                && Knockdown.kneeling(mob)
                && WeaponSession.staggered(mob)
                && !WeaponSession.nailed(mob)
                && supported(mob);
    }

    // The common LIE collision is 0.6 high even while the body is upright on its knees.
    // Match the shared pose's crown until endKneel restores standing dimensions.
    public static void fitKneel(Mob mob) {
        if (!Knockdown.kneeling(mob)) return;
        double crown = mob.getType().getDimensions().height() * mob.getScale() - .375;
        var box = mob.getBoundingBox();
        if (crown > box.getYsize()) mob.setBoundingBox(box.setMaxY(box.minY + crown));
    }

    @Override
    public void tick(ServerPlayer player, Run run) {
        for (var mob :
                player.level()
                        .getEntitiesOfClass(
                                Mob.class, player.getBoundingBox().inflate(3), Knockdown::kneeling))
            fitKneel(mob);
    }

    private static Branch move(String name, int cooldown, boolean main) {
        return new Branch(ResourceLocation.parse("slop_combat:mace/" + name), cooldown, main);
    }

    @Override
    public Choice choose(ServerPlayer player, Run current, Steering keys) {
        boolean shield = player.getOffhandItem().getItem() instanceof ShieldItem;
        String prefix = shield ? "shield_" : "";
        if (current != null) {
            if (current.node().equals("follow_1") || current.node().equals("follow_shield_main_1"))
                return new Choice(null, move(prefix + "signature", 60, true));
            return null;
        }
        boolean ready =
                keys.code() == 0
                        && !player.isShiftKeyDown()
                        && player.onGround()
                        && !player.level()
                                .getEntitiesOfClass(
                                        Mob.class,
                                        player.getBoundingBox().inflate(2.3),
                                        m ->
                                                opening(m)
                                                        && m.distanceToSqr(player) <= 5.29
                                                        && player.hasLineOfSight(m)
                                                        && player.getLookAngle()
                                                                        .dot(
                                                                                m.position()
                                                                                        .subtract(
                                                                                                player
                                                                                                        .position())
                                                                                        .normalize())
                                                                > .7)
                                .isEmpty();
        Branch tap =
                ready ? move(prefix + "primed", 30, true) : shield ? move("shield", 0, true) : null;
        return new Choice(tap, move(prefix + "special", 100, false));
    }

    @Override
    public void pressed(ServerPlayer player, Run current, PressResult result) {
        if (current == null) {
            early.remove(player);
            return;
        }
        long now = player.level().getGameTime();
        var prior = early.get(player);
        boolean same = prior != null && prior.start == current.start() && now - prior.at < 8;
        if (result == PressResult.DISCARDED) {
            early.put(player, new Mistake(current.start(), now, same ? prior.count + 1 : 1));
        }
    }

    private void clearPenalty() {
        for (var player : rushed)
            player.getAttribute(Attributes.ATTACK_DAMAGE).removeModifier(RUSHED);
        rushed.clear();
    }

    @Override
    public String redirect(ServerPlayer player, Run run) {
        if (run.plan().id().getPath().equals("mace/ability")
                && player.getOffhandItem().getItem() instanceof ShieldItem
                && !run.node().startsWith("shield_")) return "shield_" + run.node();
        return null;
    }

    // Reward a broadside approach. A second body directly behind the first
    // belongs to the extraction lane and does not give this leverage.
    private static boolean abreast(ServerPlayer player, Entity victim) {
        if (!(victim instanceof Mob primary) || WeaponSession.fixed(primary)) return false;
        Vec3 forward = player.getLookAngle().multiply(1, 0, 1).normalize();
        return !player.level()
                .getEntitiesOfClass(
                        Mob.class,
                        primary.getBoundingBox().inflate(1.1, .25, 1.1),
                        other -> {
                            if (other == primary
                                    || !other.isAlive()
                                    || !player.canAttack(other)
                                    || player.isAlliedTo(other)
                                    || !player.hasLineOfSight(other)) return false;
                            var gap = other.position().subtract(primary.position());
                            return gap.lengthSqr() <= 1.69
                                    && Math.abs(gap.dot(forward)) < .6
                                    && Math.abs(gap.x * forward.z - gap.z * forward.x) >= .5;
                        })
                .isEmpty();
    }

    @Override
    public Resolution beforeHit(
            ServerPlayer player, Run run, Graph.Blow blow, Contact contact, Entity victim) {
        // Two rejected inputs during the same wind-up spoil leverage on this contact.
        var mistake = early.get(player);
        boolean mash =
                mistake != null
                        && mistake.start == run.start()
                        && mistake.count >= 2
                        && player.level().getGameTime() - mistake.at < 8;
        // Staying clear of the return swing preserves leverage. No reward for repeated inputs.
        boolean clean = player.level().getGameTime() - hurt.getOrDefault(player, -100L) >= 37;
        if (rushed.add(player)) {
            double leverage =
                    (clean ? .20 : -.21)
                            + (mash || !abreast(player, victim) ? 0 : clean ? .115 : .17);
            player.getAttribute(Attributes.ATTACK_DAMAGE)
                    .addTransientModifier(
                            new AttributeModifier(
                                    RUSHED,
                                    mash ? -.60 : leverage,
                                    AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        if (!(victim instanceof Mob mob) || WeaponSession.fixed(mob)) return Resolution.NORMAL;
        String id = blow.id().replaceFirst("^shield_", "");
        if (Set.of("main_4", "primed_1", "signature_4").contains(id) && !WeaponSession.nailed(mob))
            return Resolution.MISS;
        // A damaging strike of six or more ends the shared kneel during resolution.
        if (id.equals("main_3")
                || id.equals("primed_0")
                || id.equals("signature_3")
                || id.contains("jump")
                || id.contains("back")
                || id.contains("crouch")) drive(player, mob);
        return Resolution.NORMAL;
    }

    @Override
    public void hit(ServerPlayer player, Run run, Graph.Blow blow, Entity victim) {
        String id = blow.id().replaceFirst("^shield_", "");
        if (!(victim instanceof Mob mob)) return;
        fitKneel(mob);
        if (id.equals("abilities_0")) {
            States.give(mob, ResourceLocation.parse("slop_combat:mace_crack"), player, null, false);
        }
        if (Harm.isBoss(mob)) {
            impacts.put(mob, new Impact(mob.level().getGameTime() + 2, 12, 12));
            return;
        }
        if (WeaponSession.nailed(mob) && SWEEPS.contains(id)) {
            release(mob);
            launch(mob, player);
        }
    }

    public boolean drive(ServerPlayer player, Mob mob) {
        if (!mob.isAlive() || !opening(mob)) return false;
        var session = WeaponSession.of(player);
        if (!session.nail(mob, 60, 0)) return false;
        pins.put(mob, new Pin(session, mob.position(), player));
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(PIN);
            speed.addTransientModifier(
                    new AttributeModifier(
                            PIN, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        impacts.put(mob, new Impact(mob.level().getGameTime() + 2, 58, 65));
        return true;
    }

    private void release(Mob mob) {
        var old = pins.remove(mob);
        if (old == null) return;
        impacts.remove(mob);
        old.session.release(mob);
        var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(PIN);
        var c = cracks.remove(-mob.getId());
        if (c != null) c.level.destroyBlockProgress(-mob.getId(), c.pos, -1);
    }

    private static void earth(Mob mob, int count) {
        var level = (ServerLevel) mob.level();
        var state =
                level.getBlockState(BlockPos.containing(mob.getX(), mob.getY() - .04, mob.getZ()));
        if (!state.isAir())
            level.sendParticles(
                    new BlockParticleOption(ParticleTypes.BLOCK, state),
                    mob.getX(),
                    mob.getY() + .12,
                    mob.getZ(),
                    count,
                    .35,
                    .11,
                    .35,
                    .18);
    }
}
