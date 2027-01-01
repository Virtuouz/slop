package io.github.virtuouz.slop.mobaffixes.client;

import io.github.virtuouz.slop.mobaffixes.body.BodyPose;
import io.github.virtuouz.slop.mobaffixes.miniboss.BossPoses;
import io.github.virtuouz.slop.mobaffixes.mixin.CreeperAccessor;
import io.github.virtuouz.slop.mobaffixes.mob.DetailDistance;
import io.github.virtuouz.slop.mobaffixes.mob.LookNames;
import io.github.virtuouz.slop.mobaffixes.mob.MobLooks;
import io.github.virtuouz.slop.mobaffixes.mob.Tier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Creeper;
import org.jetbrains.annotations.Nullable;

/** What the server last said about each mob in sight that has a model, and what draws it. */
public final class VisibleBosses {
    /** Makes and keeps the renderers, and returns null for what it can't draw. */
    public interface Models {
        @Nullable
        EntityRenderer<?> title(String title);

        @Nullable
        EntityRenderer<?> look(String look);

        /** Only a finished look made for exactly this name, which may replace a boss's model. */
        @Nullable
        EntityRenderer<?> ownLook(String look);
    }

    private static final Models NONE =
            new Models() {
                @Override
                public EntityRenderer<?> title(String title) {
                    return null;
                }

                @Override
                public EntityRenderer<?> look(String look) {
                    return null;
                }

                @Override
                public EntityRenderer<?> ownLook(String look) {
                    return null;
                }
            };

    private static final Map<Integer, BossPoses.Pose> POSES = new HashMap<>();
    private static final Map<Integer, BodyPose> BODIES = new HashMap<>();
    private static final Map<Integer, MobLooks.Look> LOOKS = new HashMap<>();
    private static final Map<Integer, Long> MOVE_STARTS = new HashMap<>();
    private static final Map<Integer, Integer> MOVE_TICKS = new HashMap<>();
    // The mobs that were last too far away for their look.
    private static final Set<Integer> FAR = new HashSet<>();
    private static Function<EntityRendererProvider.Context, Models> factory = context -> NONE;
    private static Models models = NONE;

    private VisibleBosses() {}

    // A client-side copy (such as a pickup particle's item) can share a server mob's ID.
    @Nullable
    private static <T> T forMob(Map<Integer, T> values, Entity entity) {
        return entity instanceof Mob ? values.get(entity.getId()) : null;
    }

    /** The tier of a mob that has a look, as the server told it. */
    public static Optional<Tier> tier(Entity entity) {
        return Optional.ofNullable(forMob(LOOKS, entity)).map(look -> LookNames.tier(look.look()));
    }

    static void put(BossPoses.Pose pose, long time) {
        BossPoses.Pose last = POSES.put(pose.entity(), pose);
        // Told again about the same move, it keeps the start of its wind-up.
        if (last == null || last.serial() != pose.serial() || !last.move().equals(pose.move())) {
            // One who joins late is told how much of the wind-up is left.
            MOVE_STARTS.put(pose.entity(), time - (pose.windUp() - pose.strikeIn()));
            MOVE_TICKS.put(pose.entity(), pose.windUp());
        }
    }

    static void put(MobLooks.Look look, @Nullable ClientLevel level) {
        LOOKS.put(look.entity(), look);
        if (level != null) {
            apply(level.getEntity(look.entity()));
        }
    }

    /** Lets a creeper's swelling, with or without a model, fit its real fuse. */
    static void apply(@Nullable Entity entity) {
        if (entity instanceof Creeper creeper) {
            MobLooks.Look look = forMob(LOOKS, entity);
            if (look != null && look.fuse() > 0) {
                ((CreeperAccessor) creeper).slop_mob_affixes$setFuse(look.fuse());
            }
        }
    }

    static void put(BodyPose body) {
        BODIES.put(body.entity(), body);
    }

    static void remove(int entity) {
        POSES.remove(entity);
        BODIES.remove(entity);
        LOOKS.remove(entity);
        MOVE_STARTS.remove(entity);
        MOVE_TICKS.remove(entity);
        FAR.remove(entity);
    }

    static void clear() {
        POSES.clear();
        BODIES.clear();
        LOOKS.clear();
        MOVE_STARTS.clear();
        MOVE_TICKS.clear();
        FAR.clear();
    }

    @Nullable
    public static BossPoses.Pose pose(Entity entity) {
        return forMob(POSES, entity);
    }

    static boolean isPart(Entity entity) {
        return entity instanceof Interaction
                && BODIES.values().stream().anyMatch(body -> body.parts().contains(entity.getId()));
    }

    @Nullable
    public static BodyPose body(Entity entity) {
        return forMob(BODIES, entity);
    }

    /** Ticks since the last move began, or 0. */
    public static float passed(Entity entity, float partialTick) {
        Long start = forMob(MOVE_STARTS, entity);
        return start == null ? 0 : entity.level().getGameTime() - start + partialTick;
    }

    /** How long the last move's wind-up is, in ticks, and at least 1. */
    public static int windUpTicks(Entity entity) {
        Integer ticks = forMob(MOVE_TICKS, entity);
        return ticks == null ? 1 : Math.max(1, ticks);
    }

    /** How much of the move's wind-up has passed, from 0 to 1. */
    public static float windUp(Entity entity, float partialTick) {
        return Math.clamp(passed(entity, partialTick) / windUpTicks(entity), 0, 1);
    }

    public static List<String> marks(Entity entity) {
        MobLooks.Look look = forMob(LOOKS, entity);
        return look == null ? List.of() : look.marks();
    }

    public static void setFactory(Function<EntityRendererProvider.Context, Models> renderers) {
        factory = renderers;
    }

    /** The game makes all its renderers again whenever resource packs are reloaded. */
    public static void reload(EntityRendererProvider.Context context) {
        models = factory.apply(context);
    }

    /** The custom renderer, or null for the mob's own. */
    @Nullable
    public static EntityRenderer<?> renderer(Entity entity) {
        BossPoses.Pose pose = pose(entity);
        String title = pose == null ? "" : pose.title();
        MobLooks.Look look = forMob(LOOKS, entity);
        // A boss's own finished look replaces its old model whether tier looks are on or not.
        boolean newBoss =
                look != null && !title.isEmpty() && LookNames.tier(look.look()).isMiniboss();
        if (look != null
                && (newBoss || ClientSettings.get().tierLooks() && !tooFar(entity, look, pose))) {
            EntityRenderer<?> renderer =
                    title.isEmpty() ? models.look(look.look()) : models.ownLook(look.look());
            if (renderer != null) {
                return renderer;
            }
        }
        return title.isEmpty() ? null : models.title(title);
    }

    /**
     * Whether a mob from Leather to Diamond is so far away that the vanilla model will do. Not
     * during an ability, as the look shows the warning.
     */
    private static boolean tooFar(
            Entity entity, MobLooks.Look look, @Nullable BossPoses.Pose pose) {
        float scale = entity instanceof Mob mob ? mob.getScale() : 1;
        boolean far =
                DetailDistance.far(
                        FAR.contains(entity.getId()),
                        Minecraft.getInstance()
                                .gameRenderer
                                .getMainCamera()
                                .getPosition()
                                .distanceToSqr(entity.position()),
                        ClientSettings.get().lookDistance() * Math.max(1, scale));
        if (!far) {
            FAR.remove(entity.getId());
            return false;
        }
        FAR.add(entity.getId());
        boolean busy =
                pose != null && !(pose.move().isEmpty() && pose.loop().isEmpty())
                        || entity instanceof Creeper creeper && creeper.getSwelling(1) > 0;
        boolean boss =
                pose != null && !pose.title().isEmpty() || LookNames.tier(look.look()).isMiniboss();
        return !busy && !boss;
    }
}
