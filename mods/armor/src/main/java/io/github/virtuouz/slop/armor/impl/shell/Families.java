package io.github.virtuouz.slop.armor.impl.shell;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.Downed;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Jumps;
import io.github.virtuouz.slop.core.api.gear.effect.Action;
import io.github.virtuouz.slop.core.api.gear.effect.Actions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.perf.Perf;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What several pieces of one set do. Nothing of it is saved. */
public final class Families {
    /** Shots that a rift lets through. */
    private static final TagKey<EntityType<?>> NOT_RETURNED =
            TagKey.create(Registries.ENTITY_TYPE, SlopArmor.id("not_returned"));

    // How far a rib flies, in blocks.
    private static final double RIB_FLIES = 3;
    private static final double RIB_REACH = 1;
    private static final Perf.Part TICK = Perf.part(SlopArmor.MOD_ID, "armor sets");
    private static final BlockParticleOption SPLINTERS =
            new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState());

    // By the entity, so a new one after death starts over.
    private static final Map<ServerPlayer, State> STATES = new WeakHashMap<>();
    private static final List<Rift> RIFTS = new ArrayList<>();

    private Families() {}

    private static final class State {
        private Vec3 at;
        // Which way the player moved last, without up and down.
        private Vec3 way = Vec3.ZERO;
        private Prop rib;
        private int ribGone;
        private boolean blowReady;
        private int ribs;
        private boolean armsReady;
        private int stepRests;
        private boolean jumped;
        private float lost;
    }

    private record Rift(ServerPlayer owner, ServerLevel level, Vec3 at, double radius, int until) {}

    static void register() {
        // After what a player has to prepare, such as the leap of a trim.
        Jumps.use(SlopArmor.id("thin_place"), 100, Families::jump);
        ServerTickEvents.END_SERVER_TICK.register(TICK.server(Families::tick));
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
            if (entity instanceof ServerPlayer player) {
                hurt(player, source);
            }
            if (source.getEntity() instanceof ServerPlayer player && entity != player) {
                struck(player, entity, source);
            }
        });
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> takeRib(entity));
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> takeRib(entity));
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            STATES.clear();
            RIFTS.clear();
        });
    }

    /** Its owner died, left or went to another world. */
    private static void takeRib(Entity owner) {
        State state = owner instanceof ServerPlayer player ? STATES.get(player) : null;
        if (state != null && state.rib != null) {
            state.rib.discard();
            state.rib = null;
        }
    }

    /** The bonus of this kind that the player's pieces give now. */
    private static <T extends Bonus> Optional<T> bonus(ServerPlayer player, Class<T> kind) {
        if (Downed.is(player)) {
            return Optional.empty();
        }
        for (var worn : Shells.worn(player).entrySet()) {
            Optional<Shell> shell = Shells.shell(player.registryAccess(), worn.getKey());
            if (shell.isPresent()) {
                for (Bonus bonus : shell.get().bonuses(worn.getValue())) {
                    if (kind.isInstance(bonus)) {
                        return Optional.of(kind.cast(bonus));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private static void tick(MinecraftServer server) {
        // A copy: what happens here may make a player leave.
        for (ServerPlayer player : List.copyOf(server.getPlayerList().getPlayers())) {
            tick(player);
        }
        RIFTS.removeIf(rift -> server.getTickCount() > rift.until || rift.owner.hasDisconnected());
        for (Rift rift : RIFTS) {
            catchShots(rift);
        }
    }

    /** Also for tests, whose players nobody ticks. */
    public static void tick(ServerPlayer player) {
        Linings.tick(player);
        State state = STATES.get(player);
        boolean worn =
                player.isAlive()
                        && !Downed.is(player)
                        && !player.isSpectator()
                        && !Shells.worn(player).isEmpty();
        if (state == null) {
            if (!worn) {
                return;
            }
            state = new State();
            state.at = player.position();
            STATES.put(player, state);
        }
        Vec3 moved = player.position().subtract(state.at).multiply(1, 0, 1);
        state.at = player.position();
        // A longer way in one tick is a teleport.
        state.way = moved.lengthSqr() > 1e-6 && moved.lengthSqr() < 4 ? moved : Vec3.ZERO;
        if (state.stepRests > 0) {
            state.stepRests--;
        }
        if (state.jumped) {
            state.jumped = false;
            step(player, state);
        }
        rib(player, state, worn);
        if (!worn) {
            STATES.remove(player);
        }
    }

    // ---- Bone

    /** What a hit takes from a player's health, after armor. */
    public static void lost(LivingEntity entity, float amount) {
        State state = entity instanceof ServerPlayer player ? STATES.get(player) : null;
        if (state != null) {
            state.lost = amount;
        }
    }

    private static void hurt(ServerPlayer player, DamageSource source) {
        State state = STATES.get(player);
        if (state == null) {
            return;
        }
        float lost = state.lost;
        state.lost = 0;
        if (Held.is(player) || !(source.getEntity() instanceof LivingEntity foe) || foe == player) {
            return;
        }
        Optional<Bonus.LooseRib> rib = bonus(player, Bonus.LooseRib.class);
        if (rib.isPresent()
                && state.rib == null
                && lost > 0
                && lost >= player.getMaxHealth() * rib.get().hit()) {
            drop(player, state, rib.get(), foe);
        }
        Optional<Bonus.Embrace> arms = bonus(player, Bonus.Embrace.class);
        if (arms.isPresent()
                && state.armsReady
                && source.isDirect()
                && Effects.mayHarm(player, foe)) {
            state.armsReady = false;
            pin(player, foe, arms.get().type(), arms.get().holds());
            sound(player, SoundEvents.SKELETON_STEP, 1.4F, 0.5F);
            sound(player, SoundEvents.BONE_BLOCK_BREAK, 1.2F, 0.6F);
            Vec3 middle = foe.getBoundingBox().getCenter();
            double wide = foe.getBbWidth() * 0.6;
            double high = foe.getBbHeight() * 0.35;
            player.serverLevel()
                    .sendParticles(
                            SPLINTERS, middle.x, middle.y, middle.z, 40, wide, high, wide, 0.05);
        }
    }

    /** The rib flies to the side the player isn't being hit from, and never through a wall. */
    private static void drop(
            ServerPlayer player, State state, Bonus.LooseRib bonus, LivingEntity foe) {
        ServerLevel level = player.serverLevel();
        Vec3 away = player.position().subtract(foe.position()).multiply(1, 0, 1);
        away = away.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : away.normalize();
        float side = player.getRandom().nextBoolean() ? 1 : -1;
        Vec3 way = away.yRot(side * Mth.HALF_PI * 0.7F);
        Vec3 from = player.position().add(0, 1, 0);
        Vec3 to = clip(level, player, from, from.add(way.scale(RIB_FLIES)));
        // A little before the wall, else it would lie in it.
        to = to.subtract(way.scale(0.3));
        Vec3 ground = clip(level, player, to, to.subtract(0, 6, 0));
        state.ribGone = (int) Math.round(bonus.lies() * 20);
        Prop rib =
                new Prop(
                        level,
                        ground.add(0, 0.12, 0),
                        new ItemStack(Items.BONE),
                        ItemDisplayContext.GROUND,
                        state.ribGone);
        rib.setGlowingTag(true);
        level.addFreshEntity(rib);
        state.rib = rib;
        sound(player, SoundEvents.SKELETON_HURT, 1, 0.7F);
        level.sendParticles(SPLINTERS, from.x, from.y, from.z, 14, 0.25, 0.25, 0.25, 0.1);
    }

    private static Vec3 clip(ServerLevel level, Entity entity, Vec3 from, Vec3 to) {
        return level.clip(
                        new ClipContext(
                                from,
                                to,
                                ClipContext.Block.COLLIDER,
                                ClipContext.Fluid.NONE,
                                entity))
                .getLocation();
    }

    private static void rib(ServerPlayer player, State state, boolean worn) {
        Optional<Bonus.LooseRib> bonus =
                worn ? bonus(player, Bonus.LooseRib.class) : Optional.empty();
        if (bonus.isEmpty()) {
            state.blowReady = false;
        }
        Optional<Bonus.Embrace> arms = worn ? bonus(player, Bonus.Embrace.class) : Optional.empty();
        if (arms.isEmpty()) {
            state.ribs = 0;
            state.armsReady = false;
        } else if (state.armsReady && player.tickCount % 10 == 0) {
            // Everyone can see that the arms are awake.
            Vec3 back = Vec3.directionFromRotation(0, player.yBodyRot).scale(-0.4);
            player.serverLevel()
                    .sendParticles(
                            ParticleTypes.CRIMSON_SPORE,
                            player.getX() + back.x,
                            player.getY() + 1.2,
                            player.getZ() + back.z,
                            4,
                            0.25,
                            0.2,
                            0.25,
                            0);
        }
        if (state.rib != null && state.rib.isRemoved()) {
            state.rib = null;
        }
        if (state.rib == null) {
            return;
        }
        Vec3 to = state.rib.position().subtract(player.position());
        if (bonus.isEmpty() || --state.ribGone <= 0 || state.rib.level() != player.level()) {
            state.rib.discard();
            state.rib = null;
            return;
        }
        if (to.x * to.x + to.z * to.z > RIB_REACH * RIB_REACH || Math.abs(to.y) > 1.5) {
            return;
        }
        state.rib.discard();
        state.rib = null;
        state.blowReady = true;
        sound(player, SoundEvents.BONE_BLOCK_PLACE, 1, 0.8F);
        player.displayClientMessage(
                Component.translatable("bonus.slop_armor.loose_rib.ready"), true);
        if (arms.isPresent() && !state.armsReady && ++state.ribs >= arms.get().ribs()) {
            state.ribs = 0;
            state.armsReady = true;
            sound(player, SoundEvents.SKELETON_HORSE_AMBIENT, 1, 0.5F);
            player.displayClientMessage(
                    Component.translatable("bonus.slop_armor.embrace.ready"), true);
        }
    }

    private static void struck(ServerPlayer player, LivingEntity target, DamageSource source) {
        State state = STATES.get(player);
        if (state == null
                || !state.blowReady
                || !source.isDirect()
                || !Effects.mayHarm(player, target)) {
            return;
        }
        Optional<Bonus.LooseRib> bonus = bonus(player, Bonus.LooseRib.class);
        if (bonus.isPresent()) {
            state.blowReady = false;
            pin(player, target, bonus.get().type(), bonus.get().pins());
            sound(player, SoundEvents.BONE_BLOCK_BREAK, 1.2F, 0.7F);
        }
    }

    /** The core's own action, which only slows bosses. */
    private static void pin(
            ServerPlayer player, LivingEntity target, ResourceLocation why, double seconds) {
        JsonObject json = new JsonObject();
        json.addProperty("type", "slop_weapons:pin");
        json.addProperty("seconds", seconds);
        Action pin = Actions.codec().parse(JsonOps.INSTANCE, json).getOrThrow();
        pin.run(new EffectContext(player, Optional.of(target), why, why, 1, 0));
    }

    // ---- Rift

    /**
     * Takes the player's jump for a step, if they sneak and one is ready. The game is still
     * checking their movement then and would put them back, so the step waits for the end of the
     * tick.
     */
    private static Runnable jump(ServerPlayer player) {
        State state = STATES.get(player);
        if (state == null
                || !player.isShiftKeyDown()
                || state.stepRests > 0
                || player.isPassenger()
                || Held.is(player)
                || bonus(player, Bonus.ThinPlace.class).isEmpty()) {
            return null;
        }
        state.jumped = true;
        // The tick below does the rest, once it knows which way the player moved.
        return () -> {};
    }

    private static void step(ServerPlayer player, State state) {
        Optional<Bonus.ThinPlace> bonus = bonus(player, Bonus.ThinPlace.class);
        if (bonus.isEmpty()) {
            return;
        }
        Vec3 way = state.way;
        if (way == Vec3.ZERO) {
            way = Vec3.directionFromRotation(0, player.getYRot());
        }
        // To the rib that lies there, if the player also wears bone.
        Vec3 goal =
                state.rib != null
                                && state.rib.position().distanceTo(player.position())
                                        <= bonus.get().blocks() + RIB_REACH
                        ? state.rib.position().subtract(player.position()).multiply(1, 0, 1)
                        : way.normalize().scale(bonus.get().blocks());
        Vec3 from = player.position();
        Optional<Vec3> to = place(player, goal);
        if (to.isEmpty()) {
            sound(player, SoundEvents.ENDER_EYE_DEATH, 0.6F, 0.5F);
            return;
        }
        state.stepRests = (int) Math.round(bonus.get().rests() * 20);
        glass(player, from);
        player.connection.teleport(
                to.get().x, to.get().y, to.get().z, player.getYRot(), player.getXRot());
        state.at = player.position();
        shards(player, to.get().add(0, 0.2, 0), 10, 0.1);
        sound(player, SoundEvents.AMETHYST_BLOCK_BREAK, 1, 0.5F);
        sound(player, SoundEvents.ENDERMAN_TELEPORT, 0.5F, 1.4F);
        bonus(player, Bonus.OpenRift.class)
                .ifPresent(rift ->
                        RIFTS.add(
                                new Rift(
                                        player,
                                        player.serverLevel(),
                                        from.add(0, 1, 0),
                                        rift.radius(),
                                        player.server.getTickCount()
                                                + (int) Math.round(rift.open() * 20))));
    }

    /** The farthest place on the way where the player fits, with nothing solid before it. */
    private static Optional<Vec3> place(ServerPlayer player, Vec3 way) {
        double length = way.length();
        if (length < 0.5) {
            return Optional.empty();
        }
        Vec3 step = way.normalize();
        ServerLevel level = player.serverLevel();
        Vec3 best = null;
        AABB box = player.getDimensions(player.getPose()).makeBoundingBox(player.position());
        for (double far = 0.25; far <= length + 1e-6; far += 0.25) {
            Vec3 at = step.scale(far);
            // One block higher too, or every slope would be a wall.
            if (level.noCollision(player, box.move(at))) {
                best = player.position().add(at);
            } else if (level.noCollision(player, box.move(at.add(0, 1, 0)))
                    && level.noCollision(player, box.move(at.scale(1 - 0.25 / far)))) {
                box = box.move(0, 1, 0);
                best = new Vec3(player.getX() + at.x, box.minY, player.getZ() + at.z);
                break;
            } else {
                break;
            }
        }
        return Optional.ofNullable(best)
                .filter(at -> at.distanceToSqr(player.position()) > 0.5 * 0.5);
    }

    private static void glass(ServerPlayer player, Vec3 at) {
        shards(player, at.add(0, 1, 0), 24, 0.6);
        player.serverLevel()
                .sendParticles(
                        ParticleTypes.REVERSE_PORTAL,
                        at.x,
                        at.y + 1,
                        at.z,
                        30,
                        0.2,
                        0.6,
                        0.2,
                        0.03);
    }

    /** Where the player comes out there are only these, low down, or they would hide the view. */
    private static void shards(ServerPlayer player, Vec3 at, int count, double high) {
        player.serverLevel()
                .sendParticles(
                        new BlockParticleOption(
                                ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState()),
                        at.x,
                        at.y,
                        at.z,
                        count,
                        0.2,
                        high,
                        0.2,
                        0.05);
    }

    private static void catchShots(Rift rift) {
        Vec3 at = rift.at;
        // An upright crack, wider in the middle.
        for (int i = -4; i <= 4; i++) {
            rift.level.sendParticles(
                    ParticleTypes.REVERSE_PORTAL,
                    at.x,
                    at.y + i * 0.25,
                    at.z,
                    1,
                    0.02 * (5 - Math.abs(i)),
                    0.05,
                    0.02 * (5 - Math.abs(i)),
                    0);
        }
        double reach = rift.radius;
        // Fast shots pass it within a tick, so their whole way counts.
        for (Projectile shot :
                rift.level.getEntitiesOfClass(
                        Projectile.class,
                        AABB.ofSize(at, reach * 2, reach * 2, reach * 2).inflate(4))) {
            if (shot.getOwner() == rift.owner
                    || shot.getType().is(NOT_RETURNED)
                    || shot.getDeltaMovement().lengthSqr() < 0.01
                    || shot.getOwner() instanceof LivingEntity shooter
                            && !Effects.mayHarm(rift.owner, shooter)) {
                continue;
            }
            Vec3 before = shot.position().subtract(shot.getDeltaMovement());
            Vec3 next = shot.position().add(shot.getDeltaMovement());
            AABB hole = AABB.ofSize(at, reach * 2, reach * 2, reach * 2);
            if (hole.contains(shot.position())
                    || hole.clip(before, shot.position()).isPresent()
                    || hole.clip(shot.position(), next).isPresent()) {
                back(rift, shot);
            }
        }
    }

    private static void back(Rift rift, Projectile shot) {
        Entity shooter = shot.getOwner();
        double speed = shot.getDeltaMovement().length();
        Vec3 way =
                shooter == null
                        ? shot.getDeltaMovement().scale(-1)
                        : shooter.getBoundingBox().getCenter().subtract(rift.at);
        shot.setPos(rift.at);
        shot.deflect(
                (projectile, by, random) -> {
                    projectile.setDeltaMovement(way.normalize().scale(speed));
                    projectile.hasImpulse = true;
                },
                rift.owner,
                rift.owner,
                false);
        shot.hurtMarked = true;
        rift.level.playSound(
                null,
                rift.at.x,
                rift.at.y,
                rift.at.z,
                SoundEvents.AMETHYST_CLUSTER_BREAK,
                SoundSource.PLAYERS,
                1,
                0.6F);
    }

    private static void sound(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        player.serverLevel()
                .playSound(null, player.blockPosition(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Where the rib lies that this player lost, for tests. */
    public static Optional<Vec3> ribOf(ServerPlayer player) {
        return Optional.ofNullable(STATES.get(player))
                .flatMap(state -> Optional.ofNullable(state.rib))
                .map(Entity::position);
    }
}
