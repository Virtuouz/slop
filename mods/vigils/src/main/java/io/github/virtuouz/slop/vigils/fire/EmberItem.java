package io.github.virtuouz.slop.vigils.fire;

import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.effect.Effects;
import io.github.virtuouz.slop.vigils.SlopVigils;
import io.github.virtuouz.slop.vigils.journey.Journeys;
import java.util.Optional;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A coal of a fire in broken fingers of stone. Whoever breathes on it learns where the fire is, and
 * that uses it up. Without an {@link Ember}, or with one gone out, it is cold.
 */
public final class EmberItem extends Item {
    public static final Item ITEM = new EmberItem(new Item.Properties().stacksTo(1));

    /** What flies off it. */
    public static final SimpleParticleType SPARK = FabricParticleTypes.simple();

    /** How long one breathes on it, in ticks. */
    public static final int BREATH = 40;

    private static final int SPARKS = 48;

    // Holds the fire's land while somebody breathes, to see whether it still stands there.
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create(
                    "slop_vigils_ember",
                    (one, other) -> Long.compare(one.toLong(), other.toLong()),
                    BREATH * 2);

    private EmberItem(Properties properties) {
        super(properties);
    }

    public static void register() {
        Registry.register(
                BuiltInRegistries.DATA_COMPONENT_TYPE, SlopVigils.id("ember"), Ember.TYPE);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, SlopVigils.id("spark"), SPARK);
        Registry.register(BuiltInRegistries.ITEM, SlopVigils.id("ember"), ITEM);
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.TOOLS_AND_UTILITIES)
                .register(entries -> entries.accept(ITEM));
    }

    public static @Nullable Ember ember(ItemStack stack) {
        return stack.get(Ember.TYPE);
    }

    static ItemStack of(Fire fire, boolean owners, long now) {
        ItemStack stack = new ItemStack(ITEM);
        stack.set(Ember.TYPE, Ember.of(fire, owners, now));
        return stack;
    }

    // Taking one

    /** Whether this can carry an ember away: a coal, or an ember that has gone cold. */
    static boolean carries(ItemStack stack, Level level) {
        if (stack.is(ITEM)) {
            Ember ember = ember(stack);
            return ember == null || ember.isCold(level.getGameTime());
        }
        return stack.is(ItemTags.COALS);
    }

    /** A player who knows this fire holds something to it that carries an ember. */
    static void take(ServerPlayer player, InteractionHand hand, Fire fire) {
        boolean owner = fire.belongsTo(player);
        if (!fire.open() && !owner) {
            // A guest was let in, but can't let in others.
            Visits.tell(player, Component.translatable("slop_vigils.ember.only_owner"));
            return;
        }
        ServerLevel level = player.serverLevel();
        if (BloodMoon.isOver(level)) {
            Visits.tell(player, Component.translatable("slop_vigils.why.out_here"));
            return;
        }
        ItemStack taken = of(fire, owner, level.getGameTime());
        player.setItemInHand(
                hand,
                ItemUtils.createFilledResult(player.getItemInHand(hand), player, taken, false));
        level.playSound(
                null, fire.at().pos(), SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.4F, 0.6F);
        Vec3 at = Vec3.atCenterOf(fire.at().pos());
        Effects.cloud(level, SPARK, at, 14, new Vec3(0.15, 0.15, 0.15), 0.04);
    }

    // Giving it to oneself

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        Ember ember = ember(stack);
        if (!(player instanceof ServerPlayer reader)) {
            // Their game raises it once the server says so, as only that knows the fires.
            return InteractionResultHolder.consume(stack);
        }
        Optional<Component> why = refusal(reader, ember);
        if (why.isPresent()) {
            Visits.tell(reader, why.get());
            return InteractionResultHolder.fail(stack);
        }
        Fire fire = Fires.of(reader.server).get(ember.fire());
        ChunkPos chunk = new ChunkPos(fire.at().pos());
        Fires.level(reader.server, fire)
                .getChunkSource()
                .addRegionTicket(TICKET, chunk, 0, chunk);
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    /** Why this player can't learn anything from it now. */
    private static Optional<Component> refusal(ServerPlayer player, @Nullable Ember ember) {
        if (Held.is(player) || player.isSpectator() || Journeys.isOn(player)) {
            return why("not_now");
        }
        if (ember == null || ember.isCold(player.level().getGameTime())) {
            return why("is_cold");
        }
        Fires fires = Fires.of(player.server);
        Fire fire = fires.get(ember.fire());
        ServerLevel level = fire == null ? null : Fires.level(player.server, fire);
        if (level == null) {
            return Optional.of(Component.translatable("slop_vigils.ember.gone", ember.title()));
        }
        BlockPos pos = fire.at().pos();
        if (level.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null
                && !(level.getBlockEntity(pos) instanceof VigilEntity vigil
                        && vigil.fire(level).id().equals(fire.id()))) {
            // The list was wrong, as after a crash or when a tool changed the world.
            fires.remove(player.server, fire.id());
            return Optional.of(Component.translatable("slop_vigils.ember.gone", ember.title()));
        }
        boolean invites = invites(ember, fire);
        if (!fire.letsIn(player) && !invites && !teachesPrivate(ember)) {
            return Optional.of(
                    Component.translatable("slop_vigils.ember.closed", Visits.owner(fire)));
        }
        boolean guest = fire.belongsTo(player) || fire.guests().has(player.getUUID());
        if ((fire.belongsTo(player) || Known.knows(player, fire.id())) && (guest || !invites)) {
            return Optional.of(Component.translatable("slop_vigils.ember.known", fire.title()));
        }
        return Optional.empty();
    }

    /** Whether it makes a guest of whoever uses it. */
    private static boolean invites(Ember ember, Fire fire) {
        return ember.invites() && Guests.invited() && ember.round() == fire.guests().round();
    }

    /** Where embers don't invite, the owner's still show the way, for when the fire is opened. */
    private static boolean teachesPrivate(Ember ember) {
        return ember.owners() && !Guests.invited();
    }

    private static Optional<Component> why(String key) {
        return Optional.of(Component.translatable("slop_vigils.ember." + key));
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (level instanceof ServerLevel server && left % 2 == 0) {
            // Off the coal and past the face, more and more.
            Vec3 ahead = user.getLookAngle();
            Vec3 at = user.getEyePosition().add(ahead.scale(0.6)).add(0, -0.2, 0);
            Effects.cloud(
                    server,
                    SPARK,
                    at.add(ahead.scale(0.05)),
                    1 + (BREATH - left) / 14,
                    new Vec3(0.07, 0.05, 0.07),
                    0.025);
            if (left % 12 == 0) {
                server.playSound(
                        null,
                        user.blockPosition(),
                        SoundEvents.FIRE_AMBIENT,
                        SoundSource.PLAYERS,
                        0.5F,
                        0.7F + (BREATH - left) * 0.015F);
            }
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!(user instanceof ServerPlayer player)) {
            return stack;
        }
        Ember ember = ember(stack);
        Optional<Component> why = refusal(player, ember);
        if (why.isPresent()) {
            Visits.tell(player, why.get());
            return stack;
        }
        // Used up first: whatever goes wrong afterwards, it never teaches twice.
        stack.consume(1, player);
        teach(player, ember);
        return stack;
    }

    private static void teach(ServerPlayer player, Ember ember) {
        Fires fires = Fires.of(player.server);
        Fire fire = fires.get(ember.fire());
        if (invites(ember, fire)) {
            fires.invite(fire.id(), player.getUUID());
            fire = fires.get(fire.id());
        }
        Known.teach(player, fire);
        Visits.tell(
                player,
                (fire.letsIn(player)
                                ? Component.translatable("slop_vigils.known", fire.title())
                                : Component.translatable(
                                        "slop_vigils.ember.learned_private",
                                        fire.title(),
                                        Visits.owner(fire)))
                        .withStyle(ChatFormatting.GOLD));
        ServerLevel level = player.serverLevel();
        Vec3 at = player.position().add(0, 1.1, 0);
        level.playSound(
                null,
                player.blockPosition(),
                SoundEvents.FIRECHARGE_USE,
                SoundSource.PLAYERS,
                0.5F,
                0.7F);
        // The coal breaks up, and its sparks wind around them and into the chest.
        for (int i = 0; i < SPARKS; i++) {
            double turn = i * 2.4;
            double height = (double) i / SPARKS * 1.7 - 0.9;
            Vec3 out = new Vec3(Math.cos(turn), 0, Math.sin(turn));
            Vec3 along = new Vec3(-out.z, 0, out.x);
            Effects.fling(
                    level,
                    SPARK,
                    at.add(out.scale(0.75)).add(0, height, 0),
                    along.scale(0.07).add(out.scale(-0.05)).add(0, -height * 0.05, 0));
        }
    }

    // How it is held and called

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity user) {
        return BREATH;
    }

    /** Raised to the mouth. */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.TOOT_HORN;
    }

    @Override
    public Component getName(ItemStack stack) {
        Ember ember = ember(stack);
        return ember == null
                ? super.getName(stack)
                : Component.translatable("item.slop_vigils.ember.of", ember.title());
    }
}
