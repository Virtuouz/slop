package io.github.virtuouz.slop.events;

import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.Vec3;

/**
 * Somebody in an encounter. To players without this mod's looks it is a husk in some disguise, as
 * the mod adds no entity type of its own. The encounter moves it; it has no will and no drops.
 */
public final class Figure extends PathfinderMob {
    /**
     * @param entity its ID in this session
     * @param look such as {@code lantern_bearer}
     * @param state what it does, which the player's game turns into a movement
     * @param age for how many ticks already
     * @param face whose skin it wears
     */
    public record Look(int entity, String look, String state, int age, Optional<GameProfile> face)
            implements CustomPacketPayload {
        public static final Type<Look> TYPE = new Type<>(SlopEvents.id("figure"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Look> CODEC =
                StreamCodec.composite(
                        ByteBufCodecs.VAR_INT,
                        Look::entity,
                        ByteBufCodecs.STRING_UTF8,
                        Look::look,
                        ByteBufCodecs.STRING_UTF8,
                        Look::state,
                        ByteBufCodecs.VAR_INT,
                        Look::age,
                        ByteBufCodecs.optional(ByteBufCodecs.GAME_PROFILE),
                        Look::face,
                        Look::new);

        @Override
        public Type<Look> type() {
            return TYPE;
        }
    }

    static void register() {
        PayloadTypeRegistry.playS2C().register(Look.TYPE, Look.CODEC);
        EntityTrackingEvents.START_TRACKING.register((entity, player) -> {
            if (entity instanceof Figure figure) figure.tell(List.of(player));
        });
    }

    private final Component name;
    private String look;
    private String state = "";
    private int since;
    private int clock;
    private GameProfile face;

    /** Asked for each blow with whoever struck. No means that nothing happens to it. */
    BiPredicate<ServerPlayer, Float> struck = (player, amount) -> false;

    SoundEvent hurtSound = SoundEvents.EMPTY;

    Figure(ServerLevel level, String look, Component name, double health) {
        super(EntityType.HUSK, level);
        this.look = look;
        this.name = name;
        // For commands: @e[tag=slop_events.lantern_light]
        addTag("slop_events." + look);
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(1.1);
        getAttribute(Attributes.ARMOR).setBaseValue(0);
        setHealth((float) health);
        setNoAi(true);
        setPersistenceRequired();
        setSilent(true);
        // Only seen by players without this mod.
        if (look.startsWith("lantern_bearer")) {
            setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.LANTERN));
        } else if (look.startsWith("buried_bell"))
            setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.BELL));
        else if (look.equals("lantern_light")) setInvisible(true);
    }

    /** The encounter counts its time, so that both stand still together. */
    void pass() {
        clock++;
    }

    String state() {
        return state;
    }

    int since() {
        return clock - since;
    }

    void state(String next) {
        if (next.equals(state)) return;
        state = next;
        since = clock;
        tell(PlayerLookup.tracking(this));
    }

    void look(String next) {
        look = next;
        tell(PlayerLookup.tracking(this));
    }

    void face(GameProfile whose) {
        face = whose;
        var head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(whose));
        setItemSlot(EquipmentSlot.HEAD, head);
    }

    /** A light that waits to be lit is there for the server only. */
    boolean isShown() {
        return !state.equals("unlit");
    }

    private void tell(Iterable<ServerPlayer> players) {
        if (look.equals("wanderer")) return; // The game already draws a geared husk.
        var message = new Look(getId(), look, state, since(), Optional.ofNullable(face));
        for (var player : players)
            if (ServerPlayNetworking.canSend(player, Look.TYPE))
                ServerPlayNetworking.send(player, message);
    }

    /** Walks one tick over the ground, falling where there is none. */
    void walk(Vec3 way) {
        double fall = onGround() ? -0.1 : Math.max(-1.5, getDeltaMovement().y - 0.08);
        setDeltaMovement(way.x, fall, way.z);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
    }

    void turn(float yaw) {
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    void lookAt(Vec3 at) {
        var way = at.subtract(getEyePosition());
        setYHeadRot(Encounter.yaw(way));
        setXRot((float) -Math.toDegrees(Math.atan2(way.y, way.horizontalDistance())));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurt(source, amount);
        return source.getEntity() instanceof ServerPlayer player
                && struck.test(player, amount)
                && super.hurt(source, amount);
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return hurtSound;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(net.minecraft.world.entity.Entity other) {}

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    @Override
    public boolean shouldDropExperience() {
        return false;
    }

    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected net.minecraft.world.InteractionResult mobInteract(
            Player player, net.minecraft.world.InteractionHand hand) {
        return net.minecraft.world.InteractionResult.PASS;
    }

    /** Read by death messages. Players who only look at it are told nothing. */
    @Override
    public Component getDisplayName() {
        return name;
    }
}
