package io.github.virtuouz.slop.bosses.possession;

import io.github.virtuouz.slop.bosses.SlopBosses;
import io.github.virtuouz.slop.core.api.combat.Downed;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.TurtleEggBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A held player's body, moved by the server like any mob. It owns nothing: what it wears and holds
 * is only shown, and every hit on it goes to the player. It is never saved.
 *
 * <p>It fights in one way, whatever is in the hand: it raises the weapon, stops turning shortly
 * before, and brings it down in an arc. Ranged weapons are swung like any other thing.
 */
public final class Puppet extends PathfinderMob {
    /** What it is doing with its weapon. */
    public enum Attack {
        NONE,
        WINDUP,
        STRIKE
    }

    /** How long the blow is shown. */
    public static final int STRIKE_TICKS = 6;

    private static final EntityDataAccessor<Optional<UUID>> OWNER =
            data(EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> OWNER_NAME = data(EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> COLOR = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> ENDS = data(EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Integer> LASTS = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> ATTACK = data(EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> WINDUP = data(EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> SKIN_PARTS = data(EntityDataSerializers.BYTE);
    // In the order of EquipmentSlot: main hand, off hand, feet, legs, chest, head.
    private static final List<EquipmentSlot> SLOTS =
            List.of(
                    EquipmentSlot.MAINHAND,
                    EquipmentSlot.OFFHAND,
                    EquipmentSlot.FEET,
                    EquipmentSlot.LEGS,
                    EquipmentSlot.CHEST,
                    EquipmentSlot.HEAD);
    private static final List<EntityDataAccessor<ItemStack>> WORN =
            SLOTS.stream().map(slot -> data(EntityDataSerializers.ITEM_STACK)).toList();

    private static EntityType<Puppet> type;

    // The server's.
    private PossessionType numbers = PossessionType.DEFAULT;
    @Nullable private ServerPlayer owner;
    @Nullable private LivingEntity caster;
    private int attackTicks;
    private int rest;

    // A player's game counts how long the current pose has lasted.
    private int posed;

    public Puppet(EntityType<? extends Puppet> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    private static <T> EntityDataAccessor<T> data(
            net.minecraft.network.syncher.EntityDataSerializer<T> serializer) {
        return SynchedEntityData.defineId(Puppet.class, serializer);
    }

    static void register() {
        type =
                Registry.register(
                        BuiltInRegistries.ENTITY_TYPE,
                        SlopBosses.id("puppet"),
                        EntityType.Builder.<Puppet>of(Puppet::new, MobCategory.MISC)
                                .sized(0.6F, 1.8F)
                                .eyeHeight(1.62F)
                                .noSave()
                                .noSummon()
                                .clientTrackingRange(10)
                                .updateInterval(1)
                                .build("puppet"));
        FabricDefaultAttributeRegistry.register(type, attributes());
    }

    private static AttributeSupplier.Builder attributes() {
        return PathfinderMob.createMobAttributes();
    }

    public static EntityType<Puppet> type() {
        return type;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(OWNER, Optional.empty());
        builder.define(OWNER_NAME, "");
        builder.define(COLOR, PossessionType.DEFAULT.color());
        builder.define(ENDS, 0L);
        builder.define(LASTS, 1);
        builder.define(ATTACK, (byte) 0);
        builder.define(WINDUP, 1);
        builder.define(SKIN_PARTS, (byte) 0x7F);
        WORN.forEach(slot -> builder.define(slot, ItemStack.EMPTY));
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    /** Whoever possesses with it, if it is something that lives. */
    @Nullable
    public LivingEntity caster() {
        return caster;
    }

    /** Takes this player's place and looks. */
    void take(ServerPlayer player, PossessionType numbers, @Nullable LivingEntity caster) {
        this.owner = player;
        this.numbers = numbers;
        this.caster = caster;
        entityData.set(OWNER, Optional.of(player.getUUID()));
        entityData.set(OWNER_NAME, player.getGameProfile().getName());
        entityData.set(COLOR, numbers.color());
        entityData.set(ENDS, level().getGameTime() + numbers.ticks());
        entityData.set(LASTS, numbers.ticks());
        byte parts = 0;
        for (PlayerModelPart part : PlayerModelPart.values()) {
            if (player.isModelPartShown(part)) {
                parts |= (byte) part.getMask();
            }
        }
        entityData.set(SKIN_PARTS, parts);
        moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        setYHeadRot(player.getYRot());
        setYBodyRot(player.getYRot());
        setDeltaMovement(player.getDeltaMovement());
        setOnGround(player.onGround());
        fallDistance = player.fallDistance;
        invulnerableTime = player.invulnerableTime;
        setRemainingFireTicks(player.getRemainingFireTicks());
        setTicksFrozen(player.getTicksFrozen());
        setAirSupply(player.getAirSupply());
        mirror(player);
        rest = numbers.restTicks();
    }

    /** Follows what the player is and wears, every tick. */
    void mirror(ServerPlayer player) {
        for (int i = 0; i < SLOTS.size(); i++) {
            ItemStack worn = player.getItemBySlot(SLOTS.get(i));
            if (!ItemStack.matches(worn, entityData.get(WORN.get(i)))) {
                entityData.set(WORN.get(i), worn.copy());
            }
        }
        // A mob's own speed counts twice, as how hard it walks and how far that takes it.
        double walk = Math.sqrt(player.getAttributeValue(Attributes.MOVEMENT_SPEED));
        set(Attributes.MOVEMENT_SPEED, walk * numbers.speed());
        for (Holder<Attribute> attribute :
                List.of(
                        Attributes.MAX_HEALTH,
                        Attributes.SCALE,
                        Attributes.STEP_HEIGHT,
                        Attributes.GRAVITY,
                        Attributes.JUMP_STRENGTH,
                        Attributes.SAFE_FALL_DISTANCE,
                        Attributes.FALL_DAMAGE_MULTIPLIER,
                        Attributes.BURNING_TIME,
                        Attributes.OXYGEN_BONUS,
                        Attributes.WATER_MOVEMENT_EFFICIENCY,
                        Attributes.KNOCKBACK_RESISTANCE,
                        Attributes.EXPLOSION_KNOCKBACK_RESISTANCE)) {
            set(attribute, player.getAttributeValue(attribute));
        }
        mirrorHealth(player);
        setLeftHanded(player.getMainArm() == HumanoidArm.LEFT);
        setInvisible(player.isInvisible());
        setGlowingTag(player.isCurrentlyGlowing());
    }

    void mirrorHealth(ServerPlayer player) {
        // Never 0: a body that dies goes away with the possession, not by a mob's death.
        setHealth(Math.max(0.5F, player.getHealth()));
    }

    private void set(Holder<Attribute> attribute, double value) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance != null && instance.getBaseValue() != value) {
            instance.setBaseValue(value);
        }
    }

    /** What a hit does to a body, apart from the damage: it is thrown and jerks. */
    void flinch(DamageSource source, boolean fresh) {
        level().broadcastDamageEvent(this, source);
        hurtDuration = 10;
        hurtTime = 10;
        Vec3 from = source.getSourcePosition();
        if (fresh && from != null && !source.is(net.minecraft.tags.DamageTypeTags.NO_KNOCKBACK)) {
            knockback(0.4, from.x - getX(), from.z - getZ());
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved() || owner == null) {
            return false;
        }
        return Possessions.forward(owner, this, source, amount);
    }

    /** As from a command that clears mobs away: the body is given back, nobody dies. */
    @Override
    public void kill() {
        if (owner != null) {
            Possessions.release(owner);
        }
        discard();
    }

    @Override
    protected void customServerAiStep() {
        if (owner == null) {
            return;
        }
        if (rest > 0) {
            rest--;
        }
        switch (attack()) {
            case WINDUP -> windUp();
            case STRIKE -> {
                if (++attackTicks >= STRIKE_TICKS) {
                    pose(Attack.NONE);
                }
            }
            case NONE -> {}
        }
        hunt();
    }

    private void hunt() {
        ServerPlayer target = prey().orElse(null);
        setTarget(target);
        if (target == null) {
            getNavigation().stop();
            return;
        }
        // Once it has stopped turning, the blow goes where it looks.
        boolean locked =
                attack() == Attack.STRIKE
                        || attack() == Attack.WINDUP
                                && numbers.windupTicks() - attackTicks <= numbers.lockTicks();
        if (locked) {
            getNavigation().stop();
            setYHeadRot(getYRot());
            return;
        }
        getLookControl().setLookAt(target, 30, 30);
        double near = numbers.reach() * 0.75;
        if (distanceToSqr(target) <= near * near && hasLineOfSight(target)) {
            getNavigation().stop();
            float wanted = yawTo(target);
            setYRot(rotlerp(getYRot(), wanted, 30));
            setYBodyRot(getYRot());
            setYHeadRot(getYRot());
            if (attack() == Attack.NONE && rest == 0) {
                pose(Attack.WINDUP);
                sound(SoundEvents.CHAIN_PLACE, 1.5F, 0.5F);
            }
        } else if (tickCount % 5 == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(target, 1);
        }
    }

    /** The nearest one it can turn on, preferring those it can see. */
    private Optional<ServerPlayer> prey() {
        double radius = numbers.huntRadius();
        List<ServerPlayer> near =
                ((ServerLevel) level())
                        .players().stream()
                                .filter(player ->
                                        player != owner
                                                && player != caster
                                                && Possessions.free(player)
                                                && !Possessions.isPossessed(player)
                                                && player.distanceToSqr(this) <= radius * radius)
                                .sorted(Comparator.comparingDouble(this::distanceToSqr))
                                .toList();
        return Downed.standingFirst(near.stream().filter(this::hasLineOfSight).toList()).stream()
                .findFirst()
                .or(() -> near.stream().findFirst());
    }

    private float yawTo(Entity target) {
        return (float)
                Math.toDegrees(Math.atan2(-(target.getX() - getX()), target.getZ() - getZ()));
    }

    private static float rotlerp(float from, float to, float most) {
        float by = net.minecraft.util.Mth.wrapDegrees(to - from);
        return from + net.minecraft.util.Mth.clamp(by, -most, most);
    }

    private void windUp() {
        if (++attackTicks < numbers.windupTicks()) {
            return;
        }
        pose(Attack.STRIKE);
        strike();
        ItemStack weapon = owner.getMainHandItem();
        double speed = owner.getAttributeValue(Attributes.ATTACK_SPEED);
        // As quick as the weapon, but never so quick that it can't be read.
        int cooldown = weapon.isEmpty() || speed <= 0 ? 0 : (int) Math.ceil(20 / speed);
        rest = Math.max(numbers.restTicks(), cooldown - numbers.windupTicks());
    }

    /** The blow: every free player in the arc is hit. The weapon wears as when its owner hits. */
    private void strike() {
        sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, 0.7F);
        ServerLevel level = (ServerLevel) level();
        DamageSource source = damageSources().mobAttack(this);
        ItemStack weapon = owner.getMainHandItem();
        float base = (float) owner.getAttributeValue(Attributes.ATTACK_DAMAGE);
        double reach = numbers.reach() * getScale();
        Vec3 facing = Vec3.directionFromRotation(0, getYRot());
        ServerPlayer first = null;
        for (ServerPlayer victim : List.copyOf(level.players())) {
            if (victim == owner
                    || victim == caster
                    || !Possessions.free(victim)
                    || Possessions.isPossessed(victim)) {
                continue;
            }
            Vec3 to = victim.position().subtract(position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            double distance = flat.length() - victim.getBbWidth() / 2;
            if (distance > reach
                    || Math.abs(to.y) > 2
                    // Someone inside the body is hit whichever way it looks.
                    || flat.length() > 0.5
                            && flat.normalize().dot(facing)
                                    < Math.cos(Math.toRadians(numbers.arc() / 2))
                    || !hasLineOfSight(victim)) {
                continue;
            }
            float amount = EnchantmentHelper.modifyDamage(level, weapon, victim, source, base);
            if (victim.hurt(source, (float) (amount * numbers.damage()))) {
                float knockback =
                        EnchantmentHelper.modifyKnockback(level, weapon, victim, source, 0);
                if (knockback > 0) {
                    victim.knockback(knockback * 0.5, -facing.x, -facing.z);
                    victim.hurtMarked = true;
                }
                EnchantmentHelper.doPostAttackEffectsWithItemSource(level, victim, source, weapon);
                if (first == null) {
                    first = victim;
                }
            }
        }
        // Once a blow, however many it hits.
        if (first != null && !weapon.isEmpty() && weapon.hurtEnemy(first, owner)) {
            weapon.postHurtEnemy(first, owner);
            if (weapon.isEmpty()) {
                owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
        }
    }

    private void sound(SoundEvent sound, float volume, float pitch) {
        level().playSound(null, getX(), getY() + 1, getZ(), sound, getSoundSource(), volume, pitch);
    }

    private void pose(Attack attack) {
        attackTicks = 0;
        entityData.set(ATTACK, (byte) attack.ordinal());
        entityData.set(WINDUP, numbers.windupTicks());
        setAggressive(attack != Attack.NONE);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ATTACK.equals(key)) {
            posed = 0;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            posed++;
            // How a player's game learns that the player at this place isn't to be seen or aimed
            // at.
            owner().map(level()::getPlayerByUUID)
                    .ifPresent(
                            player -> ((Possessed) player).slop_bosses$setPossessed(!isRemoved()));
        }
    }

    @Override
    public void onClientRemoval() {
        super.onClientRemoval();
        owner().map(level()::getPlayerByUUID)
                .ifPresent(player -> ((Possessed) player).slop_bosses$setPossessed(false));
    }

    public Optional<UUID> owner() {
        return entityData.get(OWNER);
    }

    public String ownerName() {
        return entityData.get(OWNER_NAME);
    }

    public int color() {
        return entityData.get(COLOR);
    }

    /** How long it still lasts, in ticks. */
    public float ticksLeft(float partialTick) {
        return Math.max(0, entityData.get(ENDS) - level().getGameTime() - partialTick);
    }

    public int lasts() {
        return entityData.get(LASTS);
    }

    public Attack attack() {
        return Attack.values()[entityData.get(ATTACK)];
    }

    /** How far the weapon is raised, or how far the blow has come, from 0 to 1. */
    public float attackProgress(float partialTick) {
        int length = attack() == Attack.WINDUP ? entityData.get(WINDUP) : STRIKE_TICKS;
        return Math.min(1, (posed + partialTick) / length);
    }

    public boolean shows(PlayerModelPart part) {
        return (entityData.get(SKIN_PARTS) & part.getMask()) != 0;
    }

    @Override
    public ItemStack getItemBySlot(EquipmentSlot slot) {
        // Shown in a player's game. On the server the body has nothing to drop, take or wear out.
        int index = SLOTS.indexOf(slot);
        return level().isClientSide && index >= 0
                ? entityData.get(WORN.get(index))
                : ItemStack.EMPTY;
    }

    @Override
    public void setItemSlot(EquipmentSlot slot, ItemStack stack) {
        // Nothing can be put on it.
    }

    @Override
    public boolean canTakeItem(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return false;
    }

    @Override
    protected void dropAllDeathLoot(ServerLevel level, DamageSource source) {}

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean canUsePortal(boolean allowPassengers) {
        return false;
    }

    @Override
    public void checkDespawn() {}

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /** It tramples nothing. */
    @Override
    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        boolean fragile =
                state.getBlock() instanceof FarmBlock || state.getBlock() instanceof TurtleEggBlock;
        if (fragile && onGround) {
            if (fallDistance > 0) {
                causeFallDamage(fallDistance, 1, damageSources().fall());
            }
            resetFallDistance();
            return;
        }
        super.checkFallDamage(y, onGround, state, pos);
    }

    // The player's effects are the body's: they are kept in one place only.

    @Override
    public boolean hasEffect(Holder<MobEffect> effect) {
        return owner == null ? super.hasEffect(effect) : owner.hasEffect(effect);
    }

    @Override
    @Nullable
    public MobEffectInstance getEffect(Holder<MobEffect> effect) {
        return owner == null ? super.getEffect(effect) : owner.getEffect(effect);
    }

    @Override
    public boolean addEffect(MobEffectInstance effect, @Nullable Entity source) {
        return owner != null && owner.addEffect(effect, source);
    }

    @Override
    public void forceAddEffect(MobEffectInstance effect, @Nullable Entity source) {
        if (owner != null) {
            owner.forceAddEffect(effect, source);
        }
    }

    @Override
    public boolean removeEffect(Holder<MobEffect> effect) {
        return owner != null && owner.removeEffect(effect);
    }

    @Override
    public void heal(float amount) {
        if (owner != null) {
            owner.heal(amount);
            mirrorHealth(owner);
        }
    }

    @Override
    public boolean canFreeze() {
        return owner == null || owner.canFreeze();
    }

    @Override
    public boolean isInvertedHealAndHarm() {
        return false;
    }

    // The player's own sounds play where it stands.
    @Override
    @Nullable
    protected SoundEvent getHurtSound(DamageSource source) {
        return null;
    }

    @Override
    public Component getName() {
        return Component.translatableWithFallback(
                "entity.slop_bosses.puppet.named", "Possessed %s", ownerName());
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return super.getDefaultDimensions(Pose.STANDING);
    }
}
