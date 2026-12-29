package io.github.virtuouz.slop.bosses.lives;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.called.Calls;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.entity.Boss;
import io.github.virtuouz.slop.bosses.entity.BossBehavior;
import io.github.virtuouz.slop.bosses.entity.Bosses;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.core.api.combat.BossFights;
import io.github.virtuouz.slop.core.api.scene.EndReason;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The fights of one level whose boss has ended a life and not yet begun the next. The fallen body
 * is an entity that dies as any other, so there is no boss to find or hit; what goes on is kept
 * here, and saved with the level.
 */
public final class BetweenLives extends SavedData {
    private static final String NAME = "slop_bosses_lives";

    private final ServerLevel level;
    private final List<Pause> pauses = new ArrayList<>();
    // Bodies whose fight was lost or called off while they weren't loaded.
    private final Set<UUID> toRemove = new LinkedHashSet<>();

    /**
     * What a body takes over from the one before it.
     *
     * @param fight what the fight is known by, over all bodies
     * @param began the boss the fight began with, whose loot and record it is
     * @param lives the file of its lives
     * @param life which of them, from 0
     * @param scene the one that brings it in, during which nothing hurts it, or null
     */
    public record Heritage(
            UUID fight,
            String began,
            ResourceLocation lives,
            int life,
            Vec3 home,
            float homeYaw,
            @Nullable UUID scene) {
        Heritage life(int number, @Nullable UUID entrance) {
            return new Heritage(fight, began, lives, number, home, homeYaw, entrance);
        }

        public CompoundTag save() {
            CompoundTag tag = pack(home, homeYaw);
            tag.putUUID("fight", fight);
            tag.putString("began", began);
            tag.putString("lives", lives.toString());
            tag.putInt("life", life);
            if (scene != null) {
                tag.putUUID("scene", scene);
            }
            return tag;
        }

        public static Heritage load(CompoundTag tag) {
            return new Heritage(
                    tag.getUUID("fight"),
                    tag.getString("began"),
                    ResourceLocation.parse(tag.getString("lives")),
                    tag.getInt("life"),
                    at(tag),
                    tag.getFloat("yaw"),
                    tag.hasUUID("scene") ? tag.getUUID("scene") : null);
        }
    }

    private static final class Pause {
        final UUID body;
        final Heritage next;
        final Vec3 place;
        final float yaw;
        final Fight fight = new Fight();
        @Nullable UUID scene;
        @Nullable UUID risen;
        // What was called and stays. Not saved, as nothing called is.
        @Nullable Calls called;
        // How long the body still shows its death.
        int dying;
        // Everyone is gone: the first life waits for its home to be loaded.
        boolean lost;

        Pause(UUID body, Heritage next, Vec3 place, float yaw) {
            this.body = body;
            this.next = next;
            this.place = place;
            this.yaw = yaw;
        }
    }

    private BetweenLives(ServerLevel level) {
        this.level = level;
    }

    public static void register() {
        ServerTickEvents.END_WORLD_TICK.register(level -> {
            if (level.tickRateManager().runsNormally()) {
                of(level).tick();
            }
        });
        Scenes.ENDED.register((level, run, reason) -> of(level).sceneEnded(run.uuid(), reason));
    }

    public static BetweenLives of(ServerLevel level) {
        // Without data fixer types, which Fabric API allows.
        return level.getDataStorage()
                .computeIfAbsent(
                        new SavedData.Factory<>(
                                () -> new BetweenLives(level),
                                (tag, registries) -> load(level, tag),
                                null),
                        NAME);
    }

    // Beginning

    /** A boss ended a life that isn't its last. Its scene begins, unseen by whoever fought it. */
    public void begin(Boss boss, Calls stays) {
        Pause pause =
                new Pause(
                        boss.getUUID(),
                        boss.heritage(boss.lifeNumber() + 1),
                        boss.position(),
                        boss.getYRot());
        CompoundTag fight = new CompoundTag();
        boss.fight().save(fight);
        pause.fight.load(fight);
        pause.dying = boss.dyingTicks();
        pause.called = stays;
        boss.life().scene().ifPresent(scene -> pause.scene = play(scene, pause.place));
        pauses.add(pause);
        setDirty();
    }

    @Nullable
    private UUID play(ResourceLocation scene, Vec3 at) {
        Optional<SceneRun> run = Scenes.play(level, scene, at);
        if (run.isEmpty()) {
            SlopBosses.LOGGER.error(
                    "Scene {} can't play between two lives, which begin without it", scene);
        }
        return run.map(SceneRun::uuid).orElse(null);
    }

    /** A fight was lost in a later life: the boss is replaced by its first one, at its home. */
    public void startOver(Boss boss) {
        Pause pause = new Pause(boss.getUUID(), boss.heritage(0), boss.position(), boss.getYRot());
        pause.lost = true;
        pauses.add(pause);
        boss.discard();
        setDirty();
    }

    // Each tick

    private void tick() {
        if (pauses.isEmpty() && toRemove.isEmpty()) {
            return;
        }
        List.copyOf(pauses).stream().filter(this::step).forEach(pauses::remove);
        toRemove.removeIf(this::discard);
        setDirty();
    }

    /**
     * @return whether it is over
     */
    private boolean step(Pause pause) {
        if (pause.lost) {
            return raise(
                            pause.next.life(0, null),
                            pause.next.home(),
                            pause.next.homeYaw(),
                            null,
                            null)
                    != null;
        }
        // One that can't be read after a restart is gone without a word.
        if (pause.scene != null && !Scenes.isRunning(level, pause.scene)) {
            pause.scene = null;
        }
        pause.dying--;
        if (pause.risen != null && (pause.scene == null || isDead(pause.risen))) {
            return true;
        }
        long now = level.getGameTime();
        double range = Bosses.kind(kind(pause.next)).settings().calmRange();
        if (!pause.fight.present(level, pause.place, range).isEmpty()) {
            pause.fight.seen(now);
        } else if (pause.fight.unseen(now) >= BossConfig.get().group().calmSeconds() * 20) {
            return lose(pause);
        }
        return pause.scene == null
                && pause.dying <= 0
                && raise(pause.next, pause.place, pause.yaw, pause.fight, pause.called) != null;
    }

    /**
     * @return whether nobody comes back
     */
    private boolean lose(Pause pause) {
        stopScene(pause);
        if (pause.risen != null) {
            toRemove.add(pause.risen);
        }
        pause.risen = null;
        pause.lost = true;
        sendAway(pause);
        return !first(pause).startsOver(level, pause.next.fight(), null);
    }

    /** For what concerns the whole fight. */
    private static BossBehavior first(Pause pause) {
        return Bosses.kind(Bosses.type(pause.next.began())).behavior().get();
    }

    private void stopScene(Pause pause) {
        UUID scene = pause.scene;
        // First, as the scene tells of its end.
        pause.scene = null;
        Scenes.running(level).stream()
                .filter(run -> run.uuid().equals(scene))
                .forEach(run -> Scenes.stop(level, run));
    }

    private boolean discard(UUID body) {
        Entity entity = level.getEntity(body);
        if (entity != null) {
            entity.discard();
        }
        return entity != null;
    }

    /** Killed for good, as by {@code /kill}, before its scene was over. */
    private boolean isDead(UUID body) {
        return level.getEntity(body) instanceof Boss boss && boss.isDeadOrDying();
    }

    private static String kind(Heritage next) {
        List<Life> lives = LivesFiles.get(next.lives());
        return next.life() >= lives.size()
                ? next.began()
                : lives.get(next.life()).boss().map(ResourceLocation::getPath).orElse(next.began());
    }

    /** Puts a body into the world, or null while its place isn't loaded. */
    @Nullable
    private Boss raise(
            Heritage next, Vec3 at, float yaw, @Nullable Fight fight, @Nullable Calls called) {
        BlockPos pos = BlockPos.containing(at);
        if (!level.isPositionEntityTicking(pos)) {
            return null;
        }
        Boss boss = Bosses.type(kind(next)).create(level);
        boss.moveTo(at.x, at.y, at.z, yaw, 0);
        boss.setYBodyRot(yaw);
        boss.setYHeadRot(yaw);
        boss.inherit(next, fight);
        boss.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        if (!level.addFreshEntity(boss)) {
            return null;
        }
        if (called != null) {
            boss.followers().takeOver(called);
        }
        return boss;
    }

    // What its scene does

    private Optional<Pause> of(UUID scene) {
        return pauses.stream().filter(pause -> scene.equals(pause.scene)).findFirst();
    }

    /** Whether this scene plays between two lives and the next one hasn't begun. */
    boolean awaits(UUID scene) {
        return of(scene).filter(pause -> pause.risen == null).isPresent();
    }

    /** The next life begins here. Null while the place isn't loaded. */
    @Nullable
    Boss rise(UUID scene, Vec3 at) {
        Pause pause = of(scene).orElseThrow();
        Heritage next = pause.next.life(pause.next.life(), scene);
        Boss boss = raise(next, at, pause.yaw, pause.fight, pause.called);
        if (boss != null) {
            pause.risen = boss.getUUID();
            pause.called = null;
            setDirty();
        }
        return boss;
    }

    private void sceneEnded(UUID scene, EndReason reason) {
        of(scene)
                .ifPresent(pause -> {
                    pause.scene = null;
                    switch (reason) {
                        case STOPPED -> callOff(pause);
                        case EMPTY -> {
                            if (lose(pause)) {
                                pauses.remove(pause);
                            }
                        }
                        // The next life begins without it, if it hasn't.
                        default -> {}
                    }
                    setDirty();
                });
    }

    private void callOff(Pause pause) {
        if (pause.risen != null) {
            toRemove.add(pause.risen);
        }
        sendAway(pause);
        pauses.remove(pause);
        first(pause).calledOff(level, pause.next.fight());
        setDirty();
    }

    private static void sendAway(Pause pause) {
        if (pause.called != null) {
            pause.called.end();
            pause.called = null;
        }
    }

    /** The dying body was killed once more, as by {@code /kill}: there is no next life. */
    public void callOff(Boss body) {
        List.copyOf(pauses).stream()
                .filter(pause ->
                        pause.body.equals(body.getUUID()) && pause.risen == null && !pause.lost)
                .forEach(pause -> {
                    stopScene(pause);
                    callOff(pause);
                });
    }

    /** The fights whose boss is between two lives. */
    public void tell(Consumer<BossFights.Running> fights) {
        for (Pause pause : pauses) {
            if (!pause.lost && pause.fight.engaged()) {
                double range = Bosses.kind(kind(pause.next)).settings().calmRange();
                fights.accept(
                        new BossFights.Running(
                                pause.place,
                                range,
                                pause.fight.present(level, pause.place, range)));
            }
        }
    }

    /** Whether a fight that began with this boss is between two lives. */
    public boolean isPaused(String began) {
        return pauses.stream().anyMatch(pause -> !pause.lost && pause.next.began().equals(began));
    }

    /** The same for one fight, see {@link Boss#fightId}. */
    public boolean isPaused(UUID fight) {
        return pauses.stream().anyMatch(pause -> !pause.lost && pause.next.fight().equals(fight));
    }

    // Saving

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Pause pause : pauses) {
            CompoundTag own = new CompoundTag();
            own.putUUID("body", pause.body);
            own.put("next", pause.next.save());
            own.put("place", pack(pause.place, pause.yaw));
            own.putInt("dying", pause.dying);
            own.putBoolean("lost", pause.lost);
            if (pause.scene != null) {
                own.putUUID("scene", pause.scene);
            }
            if (pause.risen != null) {
                own.putUUID("risen", pause.risen);
            }
            pause.fight.save(own);
            list.add(own);
        }
        tag.put("pauses", list);
        ListTag remove = new ListTag();
        toRemove.forEach(uuid -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("entity", uuid);
            remove.add(entry);
        });
        tag.put("remove", remove);
        return tag;
    }

    private static BetweenLives load(ServerLevel level, CompoundTag tag) {
        BetweenLives lives = new BetweenLives(level);
        for (Tag each : tag.getList("pauses", Tag.TAG_COMPOUND)) {
            CompoundTag own = (CompoundTag) each;
            CompoundTag place = own.getCompound("place");
            Pause pause =
                    new Pause(
                            own.getUUID("body"),
                            Heritage.load(own.getCompound("next")),
                            at(place),
                            place.getFloat("yaw"));
            pause.dying = own.getInt("dying");
            pause.lost = own.getBoolean("lost");
            pause.scene = own.hasUUID("scene") ? own.getUUID("scene") : null;
            pause.risen = own.hasUUID("risen") ? own.getUUID("risen") : null;
            pause.fight.load(own);
            lives.pauses.add(pause);
        }
        for (Tag each : tag.getList("remove", Tag.TAG_COMPOUND)) {
            lives.toRemove.add(((CompoundTag) each).getUUID("entity"));
        }
        return lives;
    }

    /** For tests: saves all of it and reads it back, as a restart of the server does. */
    public static void reload(ServerLevel level) {
        CompoundTag saved = of(level).save(new CompoundTag(), level.registryAccess());
        level.getDataStorage().set(NAME, load(level, saved));
    }

    private static CompoundTag pack(Vec3 at, float yaw) {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("x", at.x);
        tag.putDouble("y", at.y);
        tag.putDouble("z", at.z);
        tag.putFloat("yaw", yaw);
        return tag;
    }

    private static Vec3 at(CompoundTag tag) {
        return new Vec3(tag.getDouble("x"), tag.getDouble("y"), tag.getDouble("z"));
    }
}
