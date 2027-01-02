package io.github.virtuouz.slop.bosses.entity;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.bosses.attack.Attacks;
import io.github.virtuouz.slop.bosses.attack.Ending;
import io.github.virtuouz.slop.bosses.called.Calls;
import io.github.virtuouz.slop.bosses.config.BossConfig;
import io.github.virtuouz.slop.bosses.config.BossSettings;
import io.github.virtuouz.slop.bosses.config.GroupRules;
import io.github.virtuouz.slop.bosses.egg.BossEggs;
import io.github.virtuouz.slop.bosses.fight.Fight;
import io.github.virtuouz.slop.bosses.fight.Loot;
import io.github.virtuouz.slop.bosses.follower.Followers;
import io.github.virtuouz.slop.bosses.lives.BetweenLives;
import io.github.virtuouz.slop.bosses.lives.Life;
import io.github.virtuouz.slop.bosses.lives.LivesFiles;
import io.github.virtuouz.slop.bosses.net.ShakeMessage;
import io.github.virtuouz.slop.core.api.combat.BossBlows;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.HitPauses;
import io.github.virtuouz.slop.core.api.combat.MoveDriver;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.api.scene.Scenes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * Any of the bosses. What they share is here: the arrival, phases, the weak state, the boss bar, a
 * group's fight, the parts of a large body and the way home. A boss's own fight is its {@link
 * BossBehavior}, and what else tells them apart its {@link BossKind}.
 */
public class Boss extends Monster implements Animated {
    private static final EntityDataAccessor<String> LOOK =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> STAGE =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<String> ANIMATION =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> ANIMATION_SERIAL =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> PACE =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<String> LOOP =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> IDLE =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> WALK =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> HIDDEN =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> WEAK =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.BOOLEAN);
    // Of its own box at scale 1, or 0 for as high as its kind.
    private static final EntityDataAccessor<Float> HEIGHT =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> JUMPS =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> FAREWELL =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> GONE =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ARRIVING =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.BOOLEAN);

    // Which of its kind's forms it has, or empty for the usual one.
    private static final EntityDataAccessor<String> FORM =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.STRING);

    // The places its hands point at, left and right.
    private static final List<EntityDataAccessor<Vector3f>> AIMS =
            List.of(
                    SynchedEntityData.defineId(Boss.class, EntityDataSerializers.VECTOR3),
                    SynchedEntityData.defineId(Boss.class, EntityDataSerializers.VECTOR3));

    private static final EntityDataAccessor<Float> WEAR =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> AWAKE =
            SynchedEntityData.defineId(Boss.class, EntityDataSerializers.INT);

    private static final double MOST_HEALTH = 1024;
    private static final int THINK_TICKS = 10;
    private static final int BAR_TICKS = 5;
    private static final boolean TITLES = FabricLoader.getInstance().isModLoaded("slop_titles");
    private static final int PHASE_TICKS = 30;
    private static final int WEAK_END_TICKS = 20;
    // How fast parts go to where the weak state has them, unless its kind says how long it takes.
    private static final double BOW_SPEED = 0.8;
    // As far as this it walks home; from farther off, or after this long, it is put there.
    private static final double WALK_HOME = 32;
    private static final int WALK_HOME_TICKS = 300;
    private static final double SHAKE_RADIUS = 48;
    // A player's game draws it from this far, if the server tells of it.
    private static final double DRAWN_FROM = 512;

    // How much of the way to a new place a hand turns in a tick.
    private static final double AIM_SPEED = 0.4;

    // With the body of the form it has now.
    private BossKind kind;
    private BossBehavior behavior;
    private final Fight fight = new Fight();
    private final Followers followers;
    @Nullable private Attacks attacks;
    private final HitPauses pauses = new HitPauses();
    // The part that a hit goes through at this moment.
    @Nullable private String struckPart;
    private final List<BossPart> parts = new ArrayList<>();
    private final List<BossProp> props = new ArrayList<>();
    // Where parts are now and where they are going, for those a fight has moved.
    private final Map<String, Vec3> partAt = new LinkedHashMap<>();
    private final Map<String, Move> partMoves = new LinkedHashMap<>();
    @Nullable private ServerBossEvent bar;
    private final Map<String, Vec3> partSizes = new HashMap<>();
    @Nullable private Component barName;
    @Nullable private GroupRules testRules;
    @Nullable private Vec3 home;
    private float homeYaw;
    private boolean prepared;
    private int arrivalLeft;
    private int weakLeft;
    private int goneLeft;
    // How far the parts are on their way to the weak pose, from 0 to 1.
    private double bent;
    private long noWeakBefore;
    private boolean staggered;
    private int phase;
    private int animationLeft;
    private int homeTicks;
    private final Terrain terrain = new Terrain();

    // The boss its fight began with, the file of its lives, and which of them this is.
    private String began;
    private ResourceLocation lives;
    private int life;
    // The body its fight began with, or null for this one.
    @Nullable private UUID fightId;
    // This body's life has ended, and the fight goes on without it.
    private boolean fell;
    // The file of its attacks, if a life or a form names one.
    @Nullable private ResourceLocation fightFile;
    // The scene that brings it into this life. Nothing hurts it before that is over.
    @Nullable private UUID entrance;
    // Where its hands are seen to point, now and a tick ago. Only used where it is drawn.
    private final Vec3[] aimNow = {Vec3.ZERO, Vec3.ZERO};
    private final Vec3[] aimBefore = {Vec3.ZERO, Vec3.ZERO};

    // What wear() was a tick ago, for drawing between the two.
    private float wearBefore;
    private float wearNow;

    private record Move(Vec3 to, double speed) {}

    private final StaggerTarget stagger =
            new StaggerTarget() {
                @Override
                public double capacity(Mob mob) {
                    return isAlive() && !isArriving() && !isGone() && !isWeak() && !isChanging()
                            ? settings().staggerBar()
                            : 0;
                }

                @Override
                public void onFull(Mob mob) {
                    staggered = true;
                }

                @Override
                @Nullable
                public ServerBossEvent bossBar(Mob mob) {
                    return bar;
                }
            };

    @SuppressWarnings("this-escape") // as every entity of the game does
    public Boss(EntityType<? extends Boss> type, Level level) {
        super(type, level);
        kind = Bosses.kind(type);
        behavior = kind.behavior().get();
        began = kind.name();
        lives = SlopBosses.id(began);
        followers = new Followers(this);
        if (behavior.hasFightFile()) {
            attacks = new Attacks(this, SlopBosses.id(kind.name()));
        }
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 100)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    public Terrain terrain() {
        return terrain;
    }

    public BossKind kind() {
        return kind;
    }

    public BossBehavior behavior() {
        return behavior;
    }

    public BossSettings settings() {
        return kind.settings();
    }

    public GroupRules rules() {
        return testRules != null ? testRules : behavior.rules(this, BossConfig.get().group());
    }

    /** Other rules than the config's, for this one boss. For tests. */
    public void setRules(@Nullable GroupRules rules) {
        testRules = rules;
    }

    public Fight fight() {
        return fight;
    }

    /** The creatures that belong to it. */
    public Followers followers() {
        return followers;
    }

    /** What it attacks with, or null if its behavior does that by itself. */
    @Nullable
    public Attacks attacks() {
        return attacks;
    }

    /** Gives it the attacks of another file. For tests. */
    public void useAttacks(ResourceLocation fight) {
        attacks = new Attacks(this, fight);
    }

    private void breakOff(Ending ending) {
        if (attacks != null && !level().isClientSide) {
            attacks.breakOff(ending);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, "");
        builder.define(FORM, "");
        builder.define(STAGE, 0);
        builder.define(ANIMATION, "");
        builder.define(ANIMATION_SERIAL, 0);
        builder.define(PACE, 1F);
        builder.define(LOOP, "");
        builder.define(IDLE, "idle");
        builder.define(WALK, "walk");
        builder.define(HIDDEN, "");
        builder.define(WEAK, false);
        builder.define(HEIGHT, 0F);
        builder.define(ARRIVING, false);
        builder.define(GONE, false);
        builder.define(FAREWELL, false);
        builder.define(JUMPS, 0);
        AIMS.forEach(aim -> builder.define(aim, new Vector3f()));
        builder.define(WEAR, 0F);
        builder.define(AWAKE, 0);
    }

    // Set up

    /** Takes the config's numbers and this place as its own, and starts to arrive. */
    private void prepare() {
        if (prepared) {
            return;
        }
        prepared = true;
        BossSettings settings = settings();
        getAttribute(Attributes.SCALE).setBaseValue(settings.scale());
        getAttribute(Attributes.ARMOR).setBaseValue(settings.armor());
        if (home == null) {
            home = position();
            homeYaw = getYRot();
        }
        if (terrain.mobile(this) && !behavior.hovers()) {
            getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.05);
        }
        beginLife();
        if (life > 0) {
            fight.recount(this, settings().calmRange(), rules());
        }
        refreshDimensions();
        if (kind.rooted()) {
            setNoGravity(true);
        }
        // One that a scene brings in stays unhurt until the scene is over, however short this is.
        arrivalLeft = Math.max(ticks(settings.arrivalSeconds()), entrance == null ? 0 : 1);
        if (arrivalLeft > 0) {
            entityData.set(ARRIVING, true);
            play("spawn", arrivalLeft);
        }
    }

    @Override
    public SpawnGroupData finalizeSpawn(
            ServerLevelAccessor level,
            DifficultyInstance difficulty,
            MobSpawnType reason,
            @Nullable SpawnGroupData data) {
        SpawnGroupData result = super.finalizeSpawn(level, difficulty, reason, data);
        prepare();
        return result;
    }

    /**
     * The game makes one mob in twenty left-handed. A boss's model and clips are made for the right
     * hand, and its moves would be mirrored without them. Also for one that was saved as such.
     */
    @Override
    public boolean isLeftHanded() {
        return false;
    }

    private static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    // Lives and forms

    /** What this life is like. */
    public Life life() {
        List<Life> all = LivesFiles.get(lives);
        return life < all.size() ? all.get(life) : Life.USUAL;
    }

    /** Which of its lives this is, from 0. */
    public int lifeNumber() {
        return life;
    }

    private boolean hasNextLife() {
        return life + 1 < LivesFiles.get(lives).size();
    }

    /** The boss the fight began with. It is that one who is defeated in the end. */
    public EntityType<Boss> began() {
        return Bosses.type(began);
    }

    /** What its fight is known by, the same for all bodies it has during it. */
    public UUID fightId() {
        return fightId == null ? getUUID() : fightId;
    }

    /** This body only shows its death, and the fight goes on without it. */
    public boolean hasFallen() {
        return fell;
    }

    /** The table of its drops, those of all its lives. */
    public ResourceKey<LootTable> lootOfAll() {
        // One it was given for itself counts too.
        return began() == getType() ? getLootTable() : began().getDefaultLootTable();
    }

    /** What a body with another of its lives takes over from this one. */
    public BetweenLives.Heritage heritage(int number) {
        return new BetweenLives.Heritage(fightId(), began, lives, number, home, homeYaw, null);
    }

    /** Goes on with a fight that began with another body. Before it is put into the world. */
    public void inherit(BetweenLives.Heritage from, @Nullable Fight goesOn) {
        fightId = from.fight();
        began = from.began();
        lives = from.lives();
        life = from.life();
        home = from.home();
        homeYaw = from.homeYaw();
        entrance = from.scene();
        if (goesOn != null) {
            CompoundTag tag = new CompoundTag();
            goesOn.save(tag);
            fight.load(tag);
        }
    }

    /** Gives it the lives of a file from the first one on, whatever its own are. For trying out. */
    public void useLives(ResourceLocation file) {
        lives = file;
        life = 0;
        began = kind.name();
        // Nothing of what came before counts.
        breakOff(Ending.GAVE_UP);
        followers.dissolve();
        beginLife();
    }

    /** With full health, and in the form this life begins with. */
    private void beginLife() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.min(fullHealth(), MOST_HEALTH));
        setHealth(getMaxHealth());
        firstForm();
    }

    private double fullHealth() {
        return settings().health() * life().health();
    }

    private void firstForm() {
        Life now = life();
        String form = now.form().orElse("");
        if (!form.equals(form())) {
            changeForm(form, null);
        }
        ResourceLocation file = now.fight().orElse(null);
        if (!Objects.equals(file, fightFile)) {
            useFight(file);
        }
    }

    /** Which of its kind's forms it has, or empty for the usual one. */
    public String form() {
        return entityData.get(FORM);
    }

    /**
     * Changes into another form of its kind in the middle of its fight: with its model, hitboxes,
     * size and movement. Its health, its bar, its target and whoever fights it stay. What it is
     * doing is broken off; a scene, an animation or {@link #vanish} can hide the moment.
     *
     * @param form of {@link BossKind#forms}, or empty for the usual one
     * @param fight the file of its attacks from now on, or null to keep those it has, if its
     *     behavior in that form does
     * @return false if it has no such form or is dead
     */
    public boolean changeForm(String form, @Nullable ResourceLocation fight) {
        BossForm to = kind.forms().get(form);
        if (level().isClientSide || !isAlive() || to == null && !form.isEmpty()) {
            return false;
        }
        endWeak();
        terrain.reset();
        breakOff(Ending.CHANGED);
        stopAnimation();
        loop("");
        setGait("idle", "walk");
        entityData.set(HIDDEN, "");
        partMoves.clear();
        partSizes.clear();
        partAt.clear();
        bent = 0;
        BossBehavior before = behavior;
        setLook(to == null ? "" : to.look());
        entityData.set(FORM, form);
        entityData.set(HEIGHT, 0F);
        if (behavior != before) {
            before.removed(this);
        }
        // Those of the same name stay, so that nobody's aim is lost.
        for (BossPart part : List.copyOf(parts)) {
            if (kind.parts().stream().noneMatch(spec -> spec.name().equals(part.partName()))) {
                part.discard();
                parts.remove(part);
            }
        }
        setNoGravity(kind.rooted());
        if (fight != null) {
            useFight(fight);
        } else if (!behavior.keepsAttacks() || attacks == null && behavior.hasFightFile()) {
            useFight(null);
        }
        return true;
    }

    /** The attacks of a file, or those its behavior comes with. */
    private void useFight(@Nullable ResourceLocation file) {
        terrain.reset();
        breakOff(Ending.CHANGED);
        fightFile = file;
        if (file == null && !behavior.hasFightFile()) {
            attacks = null;
            return;
        }
        ResourceLocation next = file != null ? file : SlopBosses.id(kind.name());
        attacks = attacks == null ? new Attacks(this, next) : attacks.with(next);
    }

    /** Also in players' games, where the form arrives as data. */
    private void takeBody() {
        BossKind next = Bosses.kind(getType()).in(form());
        if (next.behavior() != kind.behavior()) {
            behavior = next.behavior().get();
        }
        kind = next;
    }

    // What players see

    @Override
    public String look() {
        return entityData.get(LOOK);
    }

    public void setLook(String look) {
        entityData.set(LOOK, look);
    }

    /** Which of its model's stages shows, from 0. See {@link Look}. */
    @Override
    public int stage() {
        return entityData.get(STAGE);
    }

    public void setStage(int stage) {
        entityData.set(STAGE, Math.clamp(stage, 0, 16));
    }

    /** Plays an animation of its model once, which lasts this long. */
    public void play(String animation, int ticks) {
        play(animation, ticks, 1);
    }

    /**
     * The same, faster or slower than it was made.
     *
     * @param ticks how long it then lasts
     */
    public void play(String animation, int ticks, float pace) {
        entityData.set(PACE, pace);
        entityData.set(ANIMATION, animation);
        entityData.set(ANIMATION_SERIAL, entityData.get(ANIMATION_SERIAL) + 1);
        animationLeft = Math.max(1, ticks);
    }

    /** Stops the animation that plays once. */
    public void stopAnimation() {
        entityData.set(ANIMATION, "");
        animationLeft = 0;
    }

    @Override
    public String animation() {
        return entityData.get(ANIMATION);
    }

    @Override
    public float animationPace() {
        return entityData.get(PACE);
    }

    @Override
    public int animationSerial() {
        return entityData.get(ANIMATION_SERIAL);
    }

    /**
     * Where a hand points while its animation says that it points at something: with the bone
     * {@code aim_left} or {@code aim_right}, for models that have them.
     */
    public void aim(boolean right, Vec3 at) {
        entityData.set(AIMS.get(right ? 1 : 0), at.toVector3f());
    }

    /** The same, as it is told to who sees it. */
    public Vec3 aim(boolean right) {
        return new Vec3(entityData.get(AIMS.get(right ? 1 : 0)));
    }

    /** For the model: the place between two ticks, to which the hand moves over without a jerk. */
    public Vec3 aimSeen(boolean right, float partialTick) {
        int hand = right ? 1 : 0;
        return aimBefore[hand].lerp(aimNow[hand], partialTick);
    }

    private void followAims() {
        for (int hand = 0; hand < 2; hand++) {
            Vec3 goal = aim(hand == 1);
            aimBefore[hand] = aimNow[hand];
            // One it is given for the first time it takes at once.
            aimNow[hand] =
                    aimNow[hand].equals(Vec3.ZERO) ? goal : aimNow[hand].lerp(goal, AIM_SPEED);
        }
    }

    /** An animation to repeat instead of idle and walking, or empty for none. */
    public void loop(String animation) {
        entityData.set(LOOP, animation);
    }

    @Override
    public String loop() {
        return entityData.get(LOOP);
    }

    /**
     * Other animations for standing and walking, such as for hovering and flying. Getting into the
     * air and down again is for the fight to {@link #play}.
     */
    public void setGait(String idle, String walk) {
        entityData.set(IDLE, idle);
        entityData.set(WALK, walk);
    }

    @Override
    public String idleAnimation() {
        return entityData.get(IDLE);
    }

    @Override
    public String walkAnimation() {
        return entityData.get(WALK);
    }

    /** Stops or starts drawing a bone and all on it, such as a lantern's flame. */
    public void hideBone(String bone, boolean hidden) {
        entityData.set(
                HIDDEN,
                Bones.with(
                        entityData.get(HIDDEN), bone, hidden != bone.startsWith(Look.EXTRA_BONES)));
    }

    @Override
    public Set<String> hiddenBones() {
        return Bones.read(entityData.get(HIDDEN));
    }

    /** How far it is in its second worn state, from 0 to 1, for a model that has one. */
    public float wear() {
        return entityData.get(WEAR);
    }

    public void setWear(float wear) {
        entityData.set(WEAR, Math.clamp(wear, 0, 1));
    }

    @Override
    public float wear(float partialTick) {
        return Mth.lerp(partialTick, wearBefore, wearNow);
    }

    @Override
    public int awake() {
        return entityData.get(AWAKE);
    }

    void setAwake(int instruments) {
        entityData.set(AWAKE, instruments);
    }

    @Override
    public float scattered(float partialTick) {
        return behavior.scattered(this, partialTick);
    }

    @Override
    public boolean isDying() {
        return isDeadOrDying();
    }

    @Override
    public boolean isFlinching() {
        return hurtTime > 0;
    }

    /**
     * Puts a further model in the arena, wearing one of the kind's looks and scaled as the boss is.
     * Null if nothing is loaded there.
     */
    @Nullable
    public BossProp addProp(String look, Vec3 at, float yaw) {
        if (level().isClientSide || !level().isLoaded(BlockPos.containing(at))) {
            return null;
        }
        BossProp prop = Bosses.propType().create(level());
        prop.belongTo(this, look);
        prop.moveTo(at.x, at.y, at.z, yaw, 0);
        level().addFreshEntity(prop);
        props.removeIf(Entity::isRemoved);
        props.add(prop);
        return prop;
    }

    /** The further models it has in its arena now. */
    public List<BossProp> props() {
        props.removeIf(Entity::isRemoved);
        return List.copyOf(props);
    }

    /** Another name on the boss bar, or null for its own, which each of its lives may have. */
    public void setBarName(@Nullable Component name) {
        barName = name;
        updateBar();
    }

    /** Shakes the view of the players around it. */
    public void shake(float strength, int ticks) {
        ShakeMessage.send(
                (ServerLevel) level(),
                position(),
                SHAKE_RADIUS * Math.max(1, getScale()),
                strength,
                ticks);
    }

    // States

    /** It can't be hurt and does nothing yet. */
    public boolean isArriving() {
        return entityData.get(ARRIVING);
    }

    /** In its weak state: held still, and every hit counts for more. */
    public boolean isWeak() {
        return entityData.get(WEAK);
    }

    /**
     * Keeps it in its arrival, unhurt and still, until {@link #finishArrival}: for a scene that
     * brings it in and takes longer than the arrival of the settings.
     */
    public void awaitArrival() {
        arrivalLeft = Integer.MAX_VALUE;
        entityData.set(ARRIVING, true);
    }

    /** Ends the arrival in the next tick. */
    public void finishArrival() {
        if (arrivalLeft > 0) {
            arrivalLeft = 1;
        }
    }

    /**
     * Puts it elsewhere at once. Players' games would otherwise show it gliding there, which a boss
     * that sank here and rises there must not.
     */
    public void jumpTo(Vec3 to) {
        getNavigation().stop();
        teleportTo(to.x, to.y, to.z);
        entityData.set(JUMPS, entityData.get(JUMPS) + 1);
        followers.bossJumped();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (FORM.equals(key)) {
            takeBody();
        }
        if (HEIGHT.equals(key) || FORM.equals(key)) {
            // A box that changes size may be moved by the game to make room. It stays put.
            Vec3 at = position();
            refreshDimensions();
            setPos(at);
        }
        // The place arrives just before this, and the game has started to glide there.
        if (JUMPS.equals(key) && level().isClientSide && tickCount > 0) {
            setPos(lerpTargetX(), lerpTargetY(), lerpTargetZ());
            setOldPosAndRot();
        }
    }

    /**
     * Takes it out of the world for a moment, as for a move that sinks away and rises elsewhere: it
     * isn't drawn, can't be hit or hurt, and doesn't walk. Its fight goes on and can move it
     * meanwhile. It comes back by itself after this long, or with {@link #comeBack}.
     */
    public void vanish(int ticks) {
        if (level().isClientSide || !isAlive() || ticks <= 0) {
            return;
        }
        endWeak();
        breakOff(Ending.VANISHED);
        goneLeft = ticks;
        entityData.set(GONE, true);
        getNavigation().stop();
        removeParts();
    }

    public void comeBack() {
        goneLeft = 0;
        entityData.set(GONE, false);
    }

    /** Vanished for a moment. */
    public boolean isGone() {
        return entityData.get(GONE);
    }

    /** Between two stages: it can't be hurt and does nothing else. Known to the server only. */
    public boolean isChanging() {
        return behavior.changing(this);
    }

    /** Which phase it is in, from 0. */
    public int phase() {
        return phase;
    }

    /**
     * The shares of health at which each phase after the first begins: its file's, or its config's.
     */
    public List<Double> phaseHealth() {
        List<Double> starts = attacks == null ? null : attacks.phaseStarts();
        return starts == null ? settings().phaseHealth() : starts;
    }

    /** How long its weak state still lasts. */
    public int weakTicks() {
        return weakLeft;
    }

    /** Starts the weak state for the time in the settings. */
    public boolean expose() {
        return expose(ticks(settings().weakSeconds()));
    }

    public boolean expose(int ticks) {
        if (level().isClientSide
                || !isAlive()
                || isArriving()
                || isGone()
                || isWeak()
                || isChanging()
                || ticks <= 0) {
            return false;
        }
        weakLeft = ticks;
        staggered = false;
        entityData.set(WEAK, true);
        getNavigation().stop();
        breakOff(Ending.WEAK);
        behavior.weakStarted(this);
        WeakStates.STARTED.invoker().onChange(this);
        updateBar();
        return true;
    }

    private void endWeak() {
        if (!isWeak()) {
            return;
        }
        weakLeft = 0;
        noWeakBefore = level().getGameTime() + ticks(settings().weakMinGapSeconds());
        entityData.set(WEAK, false);
        // Not every model has one.
        if (animation().isEmpty()) {
            int ticks = kind.weak().endTicks();
            play("weak_end", ticks > 0 ? ticks : WEAK_END_TICKS);
        }
        behavior.weakEnded(this);
        WeakStates.ENDED.invoker().onChange(this);
        updateBar();
    }

    /** A step of the parts to where the weak state has them, or back. */
    private void bend() {
        boolean down = behavior.bows(this);
        int ticks = down ? kind.weak().startTicks() : kind.weak().endTicks();
        if (ticks <= 0) {
            double farthest =
                    kind.weak().parts().stream()
                            .mapToDouble(to -> distance(to.name(), to))
                            .max()
                            .orElse(0);
            ticks = Math.max(1, (int) Math.ceil(farthest / BOW_SPEED));
        }
        bent = Math.clamp(bent + (down ? 1.0 : -1.0) / ticks, 0, 1);
    }

    /**
     * The height of its own box follows the bend, as the parts do. It only grows into room that is
     * free, so that it doesn't get up into a ceiling.
     */
    private void crouch() {
        float low = kind.weak().height();
        if (low <= 0) {
            return;
        }
        float now = entityData.get(HEIGHT) > 0 ? entityData.get(HEIGHT) : kind.height();
        float wanted = Mth.lerp((float) bent, kind.height(), low);
        if (wanted > now) {
            AABB box = getBoundingBox();
            AABB above =
                    new AABB(
                            box.minX,
                            box.maxY,
                            box.minZ,
                            box.maxX,
                            box.minY + wanted * getScale(),
                            box.maxZ);
            if (!level().noBlockCollision(this, above.deflate(1.0E-6))) {
                return;
            }
        }
        if (wanted != now) {
            entityData.set(HEIGHT, wanted);
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        // Also asked before the kind is set.
        EntityDimensions usual =
                kind == null || form().isEmpty()
                        ? super.getDefaultDimensions(pose)
                        : EntityDimensions.scalable(kind.width(), kind.height())
                                .withEyeHeight(kind.eyeHeight());
        float height = kind == null ? 0 : entityData.get(HEIGHT);
        if (height <= 0) {
            return usual;
        }
        return EntityDimensions.scalable(usual.width(), height)
                .withEyeHeight(usual.eyeHeight() * height / usual.height());
    }

    private double distance(String name, PartSpec to) {
        return kind.parts().stream()
                .filter(spec -> spec.name().equals(name))
                .mapToDouble(spec -> offset(spec).distanceTo(offset(to)))
                .findFirst()
                .orElse(0);
    }

    /** Its stagger bar is full, and it is about to fall into its weak state. */
    public boolean isBroughtDown() {
        return staggered && !isWeak() && !isChanging() && level().getGameTime() >= noWeakBefore;
    }

    /** What the combat engine asks of its stagger bar, or null if it has none. */
    @Nullable
    public StaggerTarget staggerTarget() {
        return settings().staggerBar() > 0 ? stagger : null;
    }

    // Each tick

    @Override
    public void tick() {
        if (!level().isClientSide) {
            prepare();
        }
        super.tick();
        wearBefore = tickCount <= 1 ? wear() : wearNow;
        wearNow = wear();
        if (kind.rooted()) {
            yBodyRot = getYRot();
        }
        if (!level().isClientSide && isAlive()) {
            serverTick();
        }
        if (level().isClientSide) {
            followAims();
        }
        followers.tick();
    }

    private void serverTick() {
        if (animationLeft > 0 && --animationLeft == 0) {
            entityData.set(ANIMATION, "");
        }
        if (arrivalLeft > 0) {
            if (fight.engaged()) {
                // It goes on from an earlier life, and nobody is missed while it arrives.
                fight.seen(level().getGameTime());
            }
            if (entrance != null && !Scenes.isRunning((ServerLevel) level(), entrance)) {
                entrance = null;
            }
            if (entrance != null && arrivalLeft == 1) {
                // Its scene goes on for longer than its arrival.
            } else if (--arrivalLeft == 0) {
                entityData.set(ARRIVING, false);
                shake(1, 20);
                behavior.arrived(this);
            }
        } else {
            if (goneLeft > 0 && --goneLeft == 0) {
                comeBack();
            }
            if (weakLeft > 0 && --weakLeft == 0) {
                endWeak();
            }
            if (isBroughtDown() && (attacks == null || !attacks.kneelsLater())) {
                staggered = false;
                if (attacks == null || attacks.staggers()) {
                    behavior.staggered(this);
                }
            }
            updatePhase();
            think();
            if (isRemoved()) {
                return;
            }
        }
        if (kind.rooted()) {
            turn();
        }
        behavior.tick(this);
        if (attacks != null) {
            attacks.tick();
        }
        followAims();
        bend();
        crouch();
        placeParts();
        if (tickCount % BAR_TICKS == 0 || bar == null) {
            updateBar();
        }
    }

    private void updatePhase() {
        // Not while it heals by itself, or it would pass the same threshold again after a reset.
        if (!fight.engaged()) {
            return;
        }
        float share = getHealth() / getMaxHealth();
        // A little slack, as health is a float.
        int passed =
                (int)
                        phaseHealth().stream()
                                .filter(threshold -> share <= threshold + 1.0E-4)
                                .count();
        if (passed > phase) {
            phase = passed;
            // Before its cry, which would otherwise be stopped with them.
            breakOff(Ending.PHASE);
            play("phase", PHASE_TICKS);
            shake(0.7F, PHASE_TICKS);
            behavior.phaseChanged(this, phase);
        }
    }

    /** The fight, and what to do without one. */
    private void think() {
        long now = level().getGameTime();
        GroupRules rules = rules();
        BossSettings settings = settings();
        long patience = ticks(rules.calmSeconds());
        if (fight.engaged() && fight.unseen(now) > patience + 2 * THINK_TICKS) {
            // It was away, unloaded, for longer than it waits.
            heal(healPerTick() * (fight.unseen(now) - patience));
            giveUp();
            if (isRemoved()) {
                return;
            }
        }
        if (tickCount % THINK_TICKS == 0) {
            if (!terrain.returning()) {
                notice(behavior.range(this, settings.aggroRange()));
            }
            if (fight.engaged()) {
                if (!fight.present(this, settings.calmRange()).isEmpty()) {
                    fight.seen(now);
                    fight.grow(this, settings.calmRange(), rules);
                } else if (fight.unseen(now) >= patience) {
                    giveUp();
                    if (isRemoved()) {
                        return;
                    }
                }
            }
            var current = getTarget();
            var next = fight.choose(this, settings.calmRange(), current);
            // Keep looking at a lone recovering fighter. Attacks checks eligibility every
            // tick, while dropping and reacquiring this target would restart the opener.
            if (next != null
                    || BossBlows.mayTarget(current)
                    || !fight.present(this, settings.calmRange()).contains(current))
                setTarget(next);
        }
        if (!fight.engaged() && getHealth() < getMaxHealth()) {
            heal(healPerTick());
        }
        if (getTarget() != null) {
            getLookControl().setLookAt(getTarget(), 10, 40);
        }
        move();
    }

    private float healPerTick() {
        return (float) (getMaxHealth() * rules().healPercent() / 100 / 20);
    }

    private void notice(double range) {
        for (Player player : level().players()) {
            if (player instanceof ServerPlayer near
                    && near.isAlive()
                    && !near.isCreative()
                    && !near.isSpectator()
                    && distanceToSqr(near) <= range * range
                    && (hasNoBody() || hasLineOfSight(near))) {
                fight.join(near.getUUID(), level().getGameTime());
            }
        }
    }

    /**
     * Nobody is left: everything the fight changed is undone, and it goes home. In a later life its
     * first one takes its place there.
     */
    public void giveUp() {
        terrain.wall.forget();
        terrain.reset();
        fight.clear();
        comeBack();
        phase = 0;
        staggered = false;
        endWeak();
        noWeakBefore = 0;
        barName = null;
        partMoves.clear();
        partSizes.clear();
        partAt.clear();
        bent = 0;
        loop("");
        setGait("idle", "walk");
        entityData.set(HIDDEN, "");
        props.forEach(Entity::discard);
        props.clear();
        setStage(0);
        setTarget(null);
        getNavigation().stop();
        homeTicks = 0;
        followers.reset();
        breakOff(Ending.GAVE_UP);
        if (life == 0) {
            // First, as another form may behave differently.
            firstForm();
        }
        behavior.reset(this);
        if (life > 0) {
            ServerLevel server = (ServerLevel) level();
            if (Bosses.kind(began()).behavior().get().startsOver(server, fightId(), this)) {
                BetweenLives.of(server).startOver(this);
                return;
            }
        }
        updateBar();
    }

    /** Where it belongs, once it has been anywhere. */
    @Nullable
    public Vec3 home() {
        return home;
    }

    private void move() {
        if (fight.engaged()) {
            if (terrain.mobile(this) && getTarget() != null) {
                terrain.tick(this, getTarget());
            } else if (terrain.committed()) {
                terrain.reset();
            }
            return;
        }
        terrain.home(this, homeTicks > 0 && homeTicks < WALK_HOME_TICKS);
        if (isNoAi() || isWeak() || isChanging() || behavior.hovers() || MoveDriver.busy(this)) {
            return;
        }
        if (home == null) {
            return;
        }
        double across = position().subtract(home).horizontalDistance();
        if (across <= (kind.rooted() ? 0.1 : 1.5) && Math.abs(getY() - home.y) < 4) {
            if (homeTicks > 0) {
                homeTicks = 0;
                getNavigation().stop();
                setYRot(homeYaw);
                setYBodyRot(homeYaw);
                setYHeadRot(homeYaw);
            }
            return;
        }
        homeTicks++;
        if (kind.rooted() || across > WALK_HOME || homeTicks > WALK_HOME_TICKS) {
            returnAtOnce();
        } else if (homeTicks % THINK_TICKS == 1) {
            getNavigation().moveTo(home.x, home.y, home.z, 1);
        }
    }

    /** Only into a loaded chunk: otherwise it waits for a player to come near its place. */
    private boolean returnAtOnce() {
        if (home == null || !level().isLoaded(BlockPos.containing(home))) {
            return false;
        }
        if (terrain.response() == Terrain.Response.RETURN) {
            if (!level().noCollision(this, getBoundingBox().move(home.subtract(position())))) {
                return false;
            }
            Terrain.signal(this);
        }
        teleportTo(home.x, home.y, home.z);
        if (terrain.response() == Terrain.Response.RETURN) {
            Terrain.signal(this);
        }
        setDeltaMovement(Vec3.ZERO);
        resetFallDistance();
        return true;
    }

    private void turn() {
        if (isArriving() || isWeak() || isChanging()) {
            return;
        }
        float goal = getYRot();
        if (getTarget() != null) {
            Vec3 to = getTarget().position().subtract(position());
            goal = (float) (Mth.atan2(to.z, to.x) * Mth.RAD_TO_DEG) - 90;
        } else if (!fight.engaged()) {
            goal = homeYaw;
        }
        setYRot(Mth.approachDegrees(getYRot(), goal, kind.turnDegrees()));
        yBodyRot = getYRot();
    }

    // Parts

    /** The hitboxes beyond its own. */
    public List<BossPart> parts() {
        return List.copyOf(parts);
    }

    boolean has(BossPart part) {
        return parts.contains(part);
    }

    @Nullable
    public BossPart part(String name) {
        return parts.stream().filter(part -> part.partName().equals(name)).findFirst().orElse(null);
    }

    /**
     * Moves a part, such as a hand that comes down to the players.
     *
     * @param to right, up and ahead, as in {@link PartSpec}
     * @param blocksPerTick how fast, at scale 1
     */
    public void movePart(String name, Vec3 to, double blocksPerTick) {
        partMoves.put(name, new Move(to, blocksPerTick));
    }

    /** Another size for a part, or its own again with a width of 0. */
    public void sizePart(String name, float width, float height) {
        if (width > 0) {
            partSizes.put(name, new Vec3(width, height, 0));
        } else {
            partSizes.remove(name);
        }
    }

    /** Sends a part back to where it belongs. */
    public void resetPart(String name, double blocksPerTick) {
        kind.parts().stream()
                .filter(spec -> spec.name().equals(name))
                .forEach(spec -> movePart(name, offset(spec), blocksPerTick));
    }

    private static Vec3 offset(PartSpec spec) {
        return new Vec3(spec.right(), spec.up(), spec.ahead());
    }

    private void placeParts() {
        List<BossBehavior.PartBox> boxes = isGone() ? null : behavior.boxes(this);
        if (boxes != null) {
            parts.removeIf(Entity::isRemoved);
            boxes.forEach(box -> placePart(box.name(), box.at(), box.width(), box.height()));
            return;
        }
        if (kind.parts().isEmpty() || isGone()) {
            return;
        }
        parts.removeIf(Entity::isRemoved);
        float scale = getScale();
        Vec3 front = Vec3.directionFromRotation(0, yBodyRot);
        Map<String, Vec3> centers = behavior.partCenters(this);
        for (PartSpec spec : kind.parts()) {
            Vec3 at = partAt.getOrDefault(spec.name(), offset(spec));
            Move move = partMoves.get(spec.name());
            if (move != null) {
                Vec3 left = move.to.subtract(at);
                at =
                        left.length() <= move.speed
                                ? move.to
                                : at.add(left.normalize().scale(move.speed));
                partAt.put(spec.name(), at);
            }
            // The weak pose goes over wherever the part is otherwise.
            PartSpec weak = weakSpec(spec.name());
            Vec3 size = partSizes.get(spec.name());
            float width = size == null ? spec.width() : (float) size.x;
            float height = size == null ? spec.height() : (float) size.y;
            if (weak != null) {
                at = at.lerp(offset(weak), bent);
                width = (float) Mth.lerp(bent, width, weak.width());
                height = (float) Mth.lerp(bent, height, weak.height());
            }
            Vec3 center = centers.get(spec.name());
            if (center != null && move == null) {
                at = center.subtract(0, height / 2, 0);
                partAt.put(spec.name(), at);
            }
            Vec3 spot =
                    position()
                            .add(front.scale(at.z * scale))
                            .add(-front.z * at.x * scale, at.y * scale, front.x * at.x * scale);
            placePart(spec.name(), spot, width * scale, height * scale);
        }
    }

    private void placePart(String partName, Vec3 spot, float width, float height) {
        BossPart part = part(partName);
        if (part == null) {
            // One put where no chunk is would be lost.
            if (!level().isLoaded(BlockPos.containing(spot))) {
                return;
            }
            part = Bosses.partType().create(level());
            part.belongTo(this, partName);
            part.size(width, height);
            part.moveTo(spot.x, spot.y, spot.z, 0, 0);
            parts.add(part);
            level().addFreshEntity(part);
        } else {
            part.size(width, height);
            if (!part.position().equals(spot)) {
                part.setPos(spot);
            }
        }
    }

    @Nullable
    private PartSpec weakSpec(String name) {
        return kind.weak().parts().stream()
                .filter(spec -> spec.name().equals(name))
                .findFirst()
                .orElse(null);
    }

    private void removeParts() {
        parts.forEach(Entity::discard);
        parts.clear();
    }

    // Boss bar

    @Nullable
    public ServerBossEvent bossBar() {
        return bar;
    }

    private void updateBar() {
        if (level().isClientSide || !isAlive() || !prepared) {
            return;
        }
        Component name =
                barName != null
                        ? barName
                        : life().name()
                                .<Component>map(this::lifeName)
                                .orElseGet(this::getDisplayName);
        if (bar == null) {
            bar = new ServerBossEvent(name, kind.barColor(), BossEvent.BossBarOverlay.PROGRESS);
        }
        bar.setName(name);
        bar.setColor(isWeak() ? BossEvent.BossBarColor.WHITE : kind.barColor());
        bar.setProgress(Math.clamp(getHealth() / getMaxHealth(), 0F, 1F));
        if (TITLES) {
            SlopTitlesSupport.describe(this, bar);
        }
        double range = behavior.range(this, settings().barRange());
        List<ServerPlayer> fighting = fight.present(this, settings().calmRange());
        List<ServerPlayer> here = ((ServerLevel) level()).players();
        for (ServerPlayer player : here) {
            if (distanceToSqr(player) <= range * range || fighting.contains(player)) {
                bar.addPlayer(player);
            } else {
                bar.removePlayer(player);
            }
        }
        // Those who left the level or the game.
        List.copyOf(bar.getPlayers()).stream()
                .filter(player -> !here.contains(player))
                .forEach(bar::removePlayer);
    }

    /** Carries what kind of boss it is, like the game's own names, for mods that dress the bar. */
    private Component lifeName(String key) {
        return Component.translatable(key)
                .withStyle(style -> style.withHoverEvent(createHoverEvent()));
    }

    private void removeBar() {
        if (bar != null) {
            bar.removeAllPlayers();
            bar = null;
        }
    }

    // Damage and death

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source)
                || hasNoBody()
                        && struckPart == null
                        && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || (isArriving() || isGone() || isChanging() || terrain.returning())
                        && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || Followers.sameSide(this, source.getEntity())
                        && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING)
                || source.is(DamageTypes.DROWN);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        ServerPlayer player = attacker(source);
        if (player != null && !level().isClientSide && !isInvulnerableTo(source)) {
            // First, as the group's size decides what this hit is worth.
            fight.join(player.getUUID(), level().getGameTime());
            fight.seen(level().getGameTime());
        }
        // Its health grows with the number of players, so the blows of all of them have to count.
        return pauses.hurt(this, source, () -> super.hurt(source, amount));
    }

    /** Runs a blow that goes through one of its parts, so that its attacks learn which. */
    boolean struck(BossPart part, BooleanSupplier blow) {
        String before = struckPart;
        struckPart = part.partName();
        Vec3 own = position();
        if (hasNoBody()) {
            // Everything that comes of the blow, such as its sound, happens where it struck.
            setPos(part.getBoundingBox().getCenter());
        }
        try {
            return blow.getAsBoolean();
        } finally {
            struckPart = before;
            if (hasNoBody() && !isRemoved()) {
                setPos(own);
            }
        }
    }

    /** A projectile hit one of its parts. */
    public void projectileHit(BossPart part, Projectile projectile) {
        behavior.projectileHit(this, part.partName(), projectile);
        if (attacks != null) {
            attacks.projectileHit(part.partName(), projectile);
        }
    }

    @Nullable
    private static ServerPlayer attacker(DamageSource source) {
        Entity by = source.getEntity();
        if (by instanceof OwnableEntity pet) {
            by = pet.getOwner();
        }
        return by instanceof ServerPlayer player ? player : null;
    }

    /** How many times each point of its health counts. */
    public double toughness() {
        return Math.max(1, fullHealth() / MOST_HEALTH) * fight.group();
    }

    @Override
    protected float getDamageAfterMagicAbsorb(DamageSource source, float amount) {
        float damage = super.getDamageAfterMagicAbsorb(source, amount);
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return damage;
        }
        double weak = isWeak() ? settings().weakDamageMultiplier() : 1;
        return (float) (damage / toughness() * weak);
    }

    @Override
    protected void actuallyHurt(DamageSource source, float amount) {
        float before = getHealth();
        // What gets past everything gets past this too.
        if (!source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            amount = behavior.damageTaken(this, source, amount);
        }
        super.actuallyHurt(source, amount);
        ServerPlayer player = attacker(source);
        float lost = before - Math.max(0, getHealth());
        followers.bossHurt(Math.max(0, lost));
        if (attacks != null && lost > 0) {
            attacks.bossHurt(struckPart, source, lost);
        }
        if (player != null && lost > 0) {
            fight.dealt(player.getUUID(), lost);
            fight.grow(this, settings().calmRange(), rules());
        }
    }

    @Override
    public void die(DamageSource source) {
        terrain.wall.forget();
        if (!level().isClientSide) {
            // What kills everything ends it for good.
            boolean falls =
                    hasNextLife()
                            && !dead
                            && !isRemoved()
                            && !source.is(DamageTypes.GENERIC_KILL)
                            && !source.is(DamageTypes.FELL_OUT_OF_WORLD);
            endWeak();
            comeBack();
            Calls stays = falls ? followers.handOver() : null;
            followers.bossDied();
            breakOff(Ending.DIED);
            behavior.lifeEnded(this);
            if (!falls && !fell) {
                BossBehavior first = Bosses.kind(began()).behavior().get();
                (first.getClass() == behavior.getClass() ? behavior : first).died(this);
            }
            removeParts();
            removeBar();
            // A flying boss falls: its death is posed on the ground.
            if (!kind.rooted() && !behavior.hovers()) {
                setNoGravity(false);
            }
            entityData.set(FAREWELL, kind.farewellTicks() > 0 && !dead);
            if (falls) {
                fall(source, stays);
                return;
            }
        }
        super.die(source);
    }

    /**
     * Ends a life that isn't its last. Players see and hear a death like any other, with its
     * experience, but no mod is told of one: no loot, no record, no advancement.
     */
    private void fall(DamageSource source, Calls stays) {
        dead = true;
        fell = true;
        getCombatTracker().recheckStatus();
        gameEvent(GameEvent.ENTITY_DIE);
        dropExperience(source.getEntity());
        CombatSignals.FELLED.invoker().onFelled(this, source);
        level().broadcastEntityEvent(this, EntityEvent.DEATH);
        setPose(Pose.DYING);
        BetweenLives.of((ServerLevel) level()).begin(this, stays);
    }

    /** {@code /kill} also reaches a body that only shows its death, and then no life follows. */
    @Override
    public void kill() {
        if (isDeadOrDying() && level() instanceof ServerLevel server) {
            BetweenLives.of(server).callOff(this);
        }
        super.kill();
    }

    /** How long its body stays once it is defeated. */
    public int dyingTicks() {
        return behavior.dyingTicks(
                this, kind.farewellTicks() + Math.max(1, ticks(settings().deathSeconds())));
    }

    /** Defeated, and taking its farewell before its death. */
    public boolean isFarewell() {
        return entityData.get(FAREWELL);
    }

    /**
     * It stays as long as its farewell and its death take to show. It was defeated when its health
     * ran out: the drops are out, nothing hurts it, and it does nothing any more, also after a
     * restart.
     */
    @Override
    protected void tickDeath() {
        deathTime++;
        if (!level().isClientSide()) {
            behavior.dying(this);
        }
        if (!level().isClientSide() && deathTime >= kind.farewellTicks()) {
            entityData.set(FAREWELL, false);
        }
        if (!level().isClientSide()) {
            behavior.dying(this, deathTime);
        }
        if (deathTime >= dyingTicks() && !level().isClientSide() && !isRemoved()) {
            if (!kind().ownDeath() && !hasNoBody()) {
                level().broadcastEntityEvent(this, EntityEvent.POOF);
            }
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected void dropFromLootTable(DamageSource source, boolean hitByPlayer) {
        Loot.drop(this, source);
    }

    /** Drops something where whoever defeated it can find it. */
    @Nullable
    public ItemEntity leave(ItemStack stack) {
        ItemEntity dropped = spawnAtLocation(stack);
        if (dropped != null) {
            dropped.setPos(behavior.dropsAt(this));
        }
        return dropped;
    }

    @Override
    protected void dropExperience(@Nullable Entity killer) {
        // The game lets it fall where the boss is, so it is there for as long as that takes.
        Vec3 at = position();
        Vec3 drops = behavior.dropsAt(this);
        setPosRaw(drops.x, drops.y, drops.z);
        super.dropExperience(killer);
        setPosRaw(at.x, at.y, at.z);
    }

    @Override
    protected int getBaseExperienceReward() {
        return life().xp().orElse(settings().xp());
    }

    @Override
    public void remove(RemovalReason reason) {
        terrain.wall.forget();
        if (!level().isClientSide) {
            breakOff(Ending.UNLOADED);
            behavior.removed(this);
            removeParts();
            removeBar();
            followers.dismiss();
        }
        super.remove(reason);
    }

    /** Its chunk was unloaded, or the server stops. Its parts go by themselves. */
    public void unloaded() {
        removeBar();
        if (!level().isClientSide) {
            breakOff(Ending.UNLOADED);
            behavior.removed(this);
        }
        if (isWeak() && !level().isClientSide) {
            // The state is saved and goes on when it is back; whoever reacted to it lets go.
            WeakStates.ENDED.invoker().onChange(this);
        }
    }

    // Staying

    @Override
    public void checkDespawn() {
        // Never: not for distance, and not on peaceful.
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || isArriving() || isGone() || isWeak() || isChanging();
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public boolean startRiding(Entity vehicle, boolean force) {
        return false;
    }

    @Override
    protected void onBelowWorld() {
        if (!returnAtOnce()) {
            super.onBelowWorld();
        }
    }

    /** The middle button gives its spawn egg, as vanilla's does for its mobs. */
    @Override
    @Nullable
    public ItemStack getPickResult() {
        return BossEggs.of(getType());
    }

    @Override
    public boolean isPushable() {
        return !kind.rooted() && !isGone() && super.isPushable();
    }

    @Override
    public boolean isPickable() {
        return !isGone() && !hasNoBody() && super.isPickable();
    }

    @Override
    public boolean isAttackable() {
        // A blow at one of its parts is passed on to it.
        return !isGone() && (!hasNoBody() || struckPart != null) && super.isAttackable();
    }

    @Override
    public boolean isAffectedByPotions() {
        return !isGone() && !hasNoBody() && super.isAffectedByPotions();
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !isGone() && !hasNoBody() && super.canBeSeenAsEnemy();
    }

    /** Which also leaves out its shadow. */
    @Override
    public boolean isInvisible() {
        return isGone() || hasNoBody() || super.isInvisible();
    }

    /** What is seen of it is elsewhere. See {@link BossBehavior#hasNoBody}. */
    public boolean hasNoBody() {
        // Also asked before the behavior is set.
        return behavior != null && behavior.hasNoBody();
    }

    @Override
    public boolean ignoreExplosion(Explosion explosion) {
        return hasNoBody() || super.ignoreExplosion(explosion);
    }

    @Override
    public void push(Entity other) {
        if (!kind.rooted()) {
            super.push(other);
        }
    }

    @Override
    public void push(double x, double y, double z) {
        if (!kind.rooted()) {
            super.push(x, y, z);
        }
    }

    @Override
    public boolean isPushedByFluid() {
        return !kind.rooted() && super.isPushedByFluid();
    }

    @Override
    public void travel(Vec3 input) {
        if (kind.rooted()) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.travel(input);
    }

    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                if (kind.rooted()) {
                    return;
                }
                if (behavior.facesAhead()) {
                    yBodyRot = getYRot();
                } else {
                    super.clientTick();
                }
            }
        };
    }

    // Drawing

    @Override
    public AABB getBoundingBoxForCulling() {
        double half = kind.drawnWidth() * getScale() / 2;
        return new AABB(
                getX() - half,
                getY() - 1,
                getZ() - half,
                getX() + half,
                getY() + kind.drawnHeight() * getScale(),
                getZ() + half);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < DRAWN_FROM * DRAWN_FROM;
    }

    // Saving

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!prepared) {
            return;
        }
        CompoundTag own = new CompoundTag();
        own.putDouble("home_x", home.x);
        own.putDouble("home_y", home.y);
        own.putDouble("home_z", home.z);
        own.putFloat("home_yaw", homeYaw);
        own.put("life", heritage(life).save());
        own.putString("form", form());
        own.putBoolean("fell", fell);
        if (fightFile != null) {
            own.putString("fight_file", fightFile.toString());
        }
        if (entrance != null) {
            own.putUUID("entrance", entrance);
        }
        own.putInt("arrival", arrivalLeft);
        own.putInt("weak", weakLeft);
        own.putInt("gone", goneLeft);
        own.putLong("no_weak_before", noWeakBefore);
        own.putBoolean("staggered", staggered);
        own.putInt("phase", phase);
        own.putString("look", look());
        own.putInt("stage", stage());
        own.putString("loop", loop());
        own.putString("idle", idleAnimation());
        own.putString("walk", walkAnimation());
        own.putString("hidden", entityData.get(HIDDEN));
        own.putFloat("wear", wear());
        if (barName != null) {
            own.putString(
                    "bar_name", Component.Serializer.toJson(barName, level().registryAccess()));
        }
        fight.save(own);
        followers.save(own);
        behavior.save(own);
        if (attacks != null) {
            own.put("attacks", attacks.save());
        }
        tag.put("slop_boss", own);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (!tag.contains("slop_boss")) {
            return;
        }
        CompoundTag own = tag.getCompound("slop_boss");
        prepared = true;
        home = new Vec3(own.getDouble("home_x"), own.getDouble("home_y"), own.getDouble("home_z"));
        homeYaw = own.getFloat("home_yaw");
        // One from before there were lives has its first.
        if (own.contains("life")) {
            inherit(BetweenLives.Heritage.load(own.getCompound("life")), null);
            entityData.set(FORM, own.getString("form"));
            fell = own.getBoolean("fell");
            entrance = own.hasUUID("entrance") ? own.getUUID("entrance") : null;
            ResourceLocation file =
                    own.contains("fight_file")
                            ? ResourceLocation.parse(own.getString("fight_file"))
                            : null;
            if (file != null || attacks == null || !behavior.keepsAttacks()) {
                useFight(file);
            }
        }
        arrivalLeft = own.getInt("arrival");
        weakLeft = own.getInt("weak");
        goneLeft = own.getInt("gone");
        noWeakBefore = own.getLong("no_weak_before");
        staggered = own.getBoolean("staggered");
        phase = own.getInt("phase");
        setLook(own.getString("look"));
        setStage(own.getInt("stage"));
        loop(own.getString("loop"));
        setGait(own.getString("idle"), own.getString("walk"));
        entityData.set(HIDDEN, own.getString("hidden"));
        setWear(own.getFloat("wear"));
        barName =
                own.contains("bar_name")
                        ? Component.Serializer.fromJson(
                                own.getString("bar_name"), level().registryAccess())
                        : null;
        entityData.set(ARRIVING, arrivalLeft > 0);
        entityData.set(WEAK, weakLeft > 0);
        entityData.set(GONE, goneLeft > 0);
        fight.load(own);
        followers.load(own);
        entityData.set(FAREWELL, isDeadOrDying() && deathTime < kind.farewellTicks());
        behavior.load(own);
        if (attacks != null) {
            attacks.load(own.getCompound("attacks"));
        }
        // Its arrival goes on, with the animation from the start.
        if (arrivalLeft > 0) {
            play("spawn", Math.min(arrivalLeft, ticks(settings().arrivalSeconds())));
        }
    }
}
