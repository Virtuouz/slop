package io.github.virtuouz.slop.events;

import io.github.virtuouz.slop.core.api.condition.Condition;
import io.github.virtuouz.slop.core.api.event.EventActions;
import io.github.virtuouz.slop.core.api.scene.SceneDefinition;
import io.github.virtuouz.slop.core.api.scene.SceneRun;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import io.github.virtuouz.slop.core.api.scene.step.SkyStep;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import org.jetbrains.annotations.Nullable;

/** Only the roster, participation, clocks and provider data cross a restart. */
final class EventRun {
    enum Result {
        RUNNING,
        COMPLETE,
        EMPTY,
        SUNRISE,
        PEACE,
        NO_SITE,
        /** An encounter has told its end itself. */
        TOLD
    }

    final EventDefinition event;
    final EventBook book;
    final UUID run;
    final ServerLevel level;
    BlockPos origin;
    final UUID anchor;
    final Waves waves;
    final Map<UUID, Integer> participation = new HashMap<>();
    private final Set<UUID> fighters = new HashSet<>();
    private final Set<UUID> present = new HashSet<>();
    private int absent;
    final Set<ServerPlayer> watching = new HashSet<>();
    private final List<Effect> effects = new ArrayList<>();
    private SceneRun scene;
    private SceneRun sky;
    private long startedAt;
    private CompoundTag data = new CompoundTag();
    int pressure;
    int phase;
    int ticks;
    int elapsed;
    private boolean entered;
    private boolean active;
    private boolean awaiting;
    // Only encounters set these. Nobody earns anything by merely being there.
    private @Nullable Set<UUID> earned;
    private boolean told;

    EventRun(
            EventBook book,
            EventDefinition event,
            UUID run,
            ServerLevel level,
            BlockPos origin,
            UUID anchor) {
        this.event = event;
        this.book = book;
        this.run = run;
        this.level = level;
        this.origin = origin;
        this.anchor = anchor;
        startedAt = level.getDayTime();
        waves = new Waves(this);
    }

    private final class Effect implements Swarm.Context, Encounter.Context {
        private final EventActions.Action action;
        private final CompoundTag state;

        Effect(EventActions.Action action, String index) {
            this.action = action;
            state = data.getCompound(index);
            data.put(index, state);
        }

        @Override
        public UUID anchor() {
            return anchor;
        }

        @Override
        public UUID run() {
            return run;
        }

        @Override
        public ServerLevel level() {
            return level;
        }

        @Override
        public BlockPos origin() {
            return origin;
        }

        @Override
        public int phaseTicks() {
            return ticks;
        }

        @Override
        public CompoundTag data() {
            return state;
        }

        @Override
        public void finish(Collection<UUID> players) {
            earned = new HashSet<>(players);
            told = true;
        }

        @Override
        public void follow(BlockPos center) {
            origin = center;
        }

        @Override
        public boolean nearby(ServerPlayer player) {
            return EventRun.this.nearby(player);
        }

        @Override
        public void swarm(
                EntityType<? extends Mob> type,
                int count,
                int extra,
                int blocks,
                int duration,
                @Nullable ResourceLocation leader) {
            int players = (int) level.players().stream().filter(EventRun.this::nearby).count();
            int requested = count + extra * Math.max(0, players - 1);
            waves.request(
                    type,
                    scaled(requested),
                    new Swarm(EventRun.this, type, blocks, duration),
                    leader);
        }

        private int scaled(int count) {
            return (int) Math.min(128, Math.round(count * (1 + pressure / 100.0)));
        }

        @Override
        public void wave(EntityType<? extends Mob> type, int count) {
            waves.request(type, scaled(count), null, null);
        }
    }

    String status() {
        return event.id()
                + " / "
                + event.phases().get(phase).name()
                + " ("
                + left()
                + " ticks left)"
                + (absent > 0
                        ? " paused, "
                                + Math.max(0, event.graceSeconds() * 20 - absent)
                                + " ticks to return"
                        : "");
    }

    /** As players read time. */
    private String clock() {
        int seconds = (left() + 19) / 20;
        return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
    }

    private int left() {
        var current = event.phases().get(phase);
        int left = Math.min(event.limit() - elapsed, current.ticks() - ticks);
        int day = Math.floorMod(level.getDayTime(), 24000);
        if (current.untilTime() >= 0) left = Math.min(left, Math.max(0, current.untilTime() - day));
        if (event.sunrise()) left = Math.min(left, 24000 - day);
        return left;
    }

    boolean nearby(ServerPlayer player) {
        return player.serverLevel() == level
                && player.isAlive()
                && !player.isSpectator()
                && origin.closerToCenterThan(player.position(), event.radius());
    }

    private boolean sunrise() {
        long now = level.getDayTime();
        return event.sunrise()
                && (now < startedAt
                        || Math.floorDiv(now, 24000) != Math.floorDiv(startedAt, 24000));
    }

    Result tick() {
        if (sunrise()) return Result.SUNRISE;
        if (event.unfit(level)) return Result.PEACE;
        // Everybody sees it, also while nobody is at the home, as after a restart.
        if (event.skyEverywhere() && sky == null) showSky();
        var players = level.players();
        var online = level.getServer().getPlayerList();
        watching.removeIf(player -> {
            boolean connected = online.getPlayer(player.getUUID()) == player;
            if (connected && nearby(player)) return false;
            leave(player);
            if (connected && !event.quiet() && player.isAlive() && !player.isSpectator()) {
                player.sendSystemMessage(
                        Component.literal(
                                "Leaving "
                                        + event.name()
                                        + ". If nobody stays, return within "
                                        + event.graceSeconds()
                                        + " seconds."));
            }
            return true;
        });
        if (players.stream().noneMatch(this::nearby)) {
            waves.pause();
            if (awaiting && (absent == 0 || online.getPlayerCount() == 0)) return Result.RUNNING;
            if (online.getPlayerCount() == 0 || ++absent >= event.graceSeconds() * 20)
                return Result.EMPTY;
            return Result.RUNNING;
        }
        awaiting = false;
        absent = 0;
        var current = event.phases().get(phase);
        boolean opening = !active;
        if (opening) {
            if (sky == null) showSky();
            for (var factory : current.actions()) {
                var effect = new Effect(factory.get(), Integer.toString(effects.size()));
                effects.add(effect);
                if (effect.action instanceof Encounter && earned == null) earned = new HashSet<>();
                effect.action.open(effect, entered);
            }
            if (!current.steps().isEmpty())
                scene =
                        Scenes.present(
                                level,
                                event.id(),
                                current.steps(),
                                origin.getCenter(),
                                event.radius(),
                                ticks);
            entered = true;
            active = true;
        }
        for (var player : players) {
            if (!nearby(player)) continue;
            if (watching.add(player) || opening) {
                if (!event.quiet())
                    player.sendSystemMessage(
                            Component.literal(
                                    event.name()
                                            + " / "
                                            + current.name()
                                            + " ("
                                            + clock()
                                            + " left)"));
                for (var effect : effects) effect.action.view(player, true);
            }
            present.add(player.getUUID());
            participation.merge(player.getUUID(), 1, Integer::sum);
        }
        for (var effect : effects) effect.action.tick(effect);
        if (told) return Result.TOLD;
        if (!waves.tick()) return Result.NO_SITE;
        ticks++;
        elapsed++;
        if (elapsed >= event.limit()) return Result.COMPLETE;
        if (ticks >= current.ticks()
                || current.untilTime() >= 0
                        && Math.floorMod(level.getDayTime(), 24000) >= current.untilTime()
                || current.clear() && waves.clear()
                || current.until() != null
                        && current.until().test(level.getServer(), anchor) == Condition.Outcome.MET)
            return advance();
        return Result.RUNNING;
    }

    Result advance() {
        if (phase + 1 >= event.phases().size()) return Result.COMPLETE;
        closePhase();
        phase++;
        present.clear();
        ticks = 0;
        entered = false;
        data = new CompoundTag();
        showSky();
        return Result.RUNNING;
    }

    private ResourceLocation look() {
        return event.sky().equals(SlopEvents.id("blood_moon"))
                ? SlopEvents.id(SlopEvents.CONFIG.get().bloodMoon().getSerializedName())
                : event.sky();
    }

    /** The settings may name another look while the event runs. */
    void refreshSky() {
        if (sky != null
                && !sky.isOver()
                && !(sky.scene().steps().getFirst().step() instanceof SkyStep step
                        && step.sky().equals(look()))) showSky();
    }

    private void showSky() {
        if (event.sky() == null) return;
        if (sky != null && !sky.isOver()) Scenes.stop(level, sky);
        // Far away it goes on while the fight waits, so there it can't end with the phase's ticks.
        int lasts = event.skyEverywhere() ? 10_000_000 : event.phases().get(phase).ticks();
        var step = new SkyStep(look(), phase, lasts, event.sunrise());
        var steps = List.of(new SceneDefinition.Timed(0, false, step));
        var center = origin.getCenter();
        sky =
                event.skyEverywhere()
                        ? Scenes.presentEverywhere(level, event.id(), steps, center, ticks)
                        : Scenes.present(level, event.id(), steps, center, event.radius(), ticks);
    }

    void fought(UUID player) {
        fighters.add(player);
    }

    /** Whether an encounter ran, and nobody has earned anything in it. */
    boolean unearned() {
        return earned != null && earned.isEmpty();
    }

    Set<UUID> participants() {
        if (earned != null) return earned;
        var result = new HashSet<>(fighters);
        participation.forEach((id, time) -> {
            if (present.contains(id) && time >= SlopEvents.CONFIG.get().participation())
                result.add(id);
        });
        return result;
    }

    private void leave(ServerPlayer player) {
        for (var effect : effects) cleanup(() -> effect.action.view(player, false));
    }

    private void cleanup(Runnable work) {
        try {
            work.run();
        } catch (RuntimeException error) {
            SlopEvents.LOG.error("Failed to release {}", event.id(), error);
        }
    }

    private void closePhase() {
        // Keep the audience across phases so crossing the boundary still gives a warning.
        watching.forEach(this::leave);
        for (var effect : effects) cleanup(effect.action::close);
        effects.clear();
        if (scene != null && !scene.isOver()) cleanup(() -> Scenes.stop(level, scene));
        scene = null;
        active = false;
    }

    void release() {
        closePhase();
        if (sky != null && !sky.isOver()) cleanup(() -> Scenes.stop(level, sky));
        watching.clear();
        waves.release();
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.putString("event", event.id().toString());
        tag.putString("source", event.source());
        tag.putLong("startedAt", startedAt);
        tag.putUUID("run", run);
        tag.putUUID("anchor", anchor);
        tag.putString("dimension", level.dimension().location().toString());
        tag.putLong("origin", origin.asLong());
        tag.putInt("phase", phase);
        tag.putInt("pressure", pressure);
        tag.putInt("ticks", ticks);
        tag.putInt("elapsed", elapsed);
        tag.putBoolean("entered", entered);
        tag.put("effects", data.copy());
        tag.put("mobs", waves.save());
        var players = new CompoundTag();
        participation.forEach((id, time) -> players.putInt(id.toString(), time));
        tag.put("players", players);
        tag.putInt("absent", absent);
        tag.put("fighters", ids(fighters));
        tag.put("present", ids(present));
        return tag;
    }

    private static CompoundTag ids(Set<UUID> players) {
        var tag = new CompoundTag();
        for (var id : players) tag.putBoolean(id.toString(), true);
        return tag;
    }

    static EventRun load(
            EventBook book, EventDefinition event, ServerLevel level, CompoundTag tag) {
        var back =
                new EventRun(
                        book,
                        event,
                        tag.getUUID("run"),
                        level,
                        BlockPos.of(tag.getLong("origin")),
                        tag.getUUID("anchor"));
        if (tag.contains("startedAt")) back.startedAt = tag.getLong("startedAt");
        back.phase = tag.getInt("phase");
        back.pressure = Math.clamp(tag.getInt("pressure"), 0, 200);
        back.ticks = tag.getInt("ticks");
        back.elapsed = tag.getInt("elapsed");
        if (back.phase < 0
                || back.phase >= event.phases().size()
                || back.ticks < 0
                || back.elapsed < 0) throw new IllegalArgumentException("Bad phase or clock");
        back.entered = tag.getBoolean("entered");
        back.data = tag.getCompound("effects").copy();
        back.waves.load(tag.getList("mobs", Tag.TAG_COMPOUND));
        var players = tag.getCompound("players");
        for (var id : players.getAllKeys())
            back.participation.put(UUID.fromString(id), players.getInt(id));
        back.absent = tag.getInt("absent");
        for (var id : tag.getCompound("fighters").getAllKeys())
            back.fighters.add(UUID.fromString(id));
        for (var id : tag.getCompound("present").getAllKeys())
            back.present.add(UUID.fromString(id));
        back.awaiting = true;
        return back;
    }
}
