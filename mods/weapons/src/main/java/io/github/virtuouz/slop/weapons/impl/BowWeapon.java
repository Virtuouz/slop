package io.github.virtuouz.slop.weapons.impl;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.Held;
import io.github.virtuouz.slop.core.api.combat.Rolling;
import io.github.virtuouz.slop.core.api.gear.MaterialFamily;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Limbs;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.mixin.ArrowAccessor;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Vanilla owns the ammunition, flight, pickup and projectile enchantments. */
public final class BowWeapon extends BowItem implements WeaponItem, DrawnBow {
    public static final int MARGIN = 2;
    public static final int STAGGER = 10;
    public static final double BONUS = .2;

    /**
     * On a bow whose archer just rolled, until the draw after it is over. Players see each other
     * draw, so it goes to all of them, but it is never saved.
     */
    static final DataComponentType<Integer> AFTER_ROLL =
            DataComponentType.<Integer>builder().networkSynchronized(ByteBufCodecs.VAR_INT).build();

    // For so many ticks after a roll, and up to as many more.
    private static final int READY = 20;

    // Arrows that follow the first of a release.
    private static final Map<ServerPlayer, Release> LATER = new WeakHashMap<>();

    private final double usualRate;

    /**
     * @param limbs those of a plain one
     * @param rate full draws a second while no data says so
     */
    BowWeapon(String limbs, double rate) {
        super(
                new Item.Properties()
                        .durability(DURABILITY)
                        .component(WeaponComponent.TYPE, iron(limbs)));
        usualRate = rate;
    }

    /** How this bow's limbs shoot. */
    public static Limbs limbs(ItemStack stack, HolderLookup.Provider registries) {
        return Weapons.data(stack)
                .part(Part.Slot.LIMBS)
                .flatMap(id -> WeaponRegistries.get(registries, WeaponRegistries.PARTS, id))
                .flatMap(Part::bow)
                .orElse(Limbs.PLAIN);
    }

    @Override
    public Shape shape(ItemStack stack, HolderLookup.Provider registries) {
        return limbs(stack, registries).shape();
    }

    /** Limbs of a shape of their own give the bow its name. */
    @Override
    public Component getName(ItemStack stack) {
        return Weapons.data(stack)
                .part(Part.Slot.LIMBS)
                .<Component>map(id ->
                        Component.translatableWithFallback(
                                id.toLanguageKey("bow"), super.getName(stack).getString()))
                .orElseGet(() -> super.getName(stack));
    }

    private static WeaponComponent iron(String limbs) {
        var plain =
                new WeaponData(
                        0,
                        Optional.empty(),
                        Optional.of(WeaponItems.id("iron")),
                        Optional.of(WeaponItems.id(limbs)),
                        Optional.of(WeaponItems.id("bow_grip")),
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        WeaponData.VERSION);
        return WeaponComponent.of(plain.withBase(Base.CRAFTED));
    }

    @Override
    public int getEnchantmentValue() {
        return ENCHANTABILITY;
    }

    @Override
    public int drawTicks(ItemStack stack, HolderLookup.Provider registries) {
        boolean bone =
                Weapons.material(registries, stack)
                        .filter(m -> m.family().equals(MaterialFamily.BONE))
                        .isPresent();
        double rate =
                WeaponRegistries.typeOf(registries, this)
                        .map(type -> Weapons.base(stack, registries, type).hitsPerSecond())
                        .orElse(usualRate);
        double part = stack.has(AFTER_ROLL) ? limbs(stack, registries).afterRoll() : 1;
        return drawTicks(rate / part, bone, Weapons.rolled(stack).speed());
    }

    public static int drawTicks(double rate, boolean bone, double speed) {
        return Math.max(10, (int) Math.round((20 / rate - (bone ? 2 : 0)) / speed));
    }

    private static boolean ready(Player player, ItemStack stack) {
        return player.isAlive()
                && !player.isSpectator()
                && !Rolling.is(player)
                && !(player instanceof ServerPlayer server && Held.is(server))
                && !Weapons.isBroken(stack);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(
            Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        return ready(player, stack)
                ? super.use(level, player, hand)
                : InteractionResultHolder.fail(stack);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (!(level instanceof ServerLevel world)
                || !(user instanceof ServerPlayer player)
                || !ready(player, stack)
                || player.getUseItem() != stack
                || player.getItemInHand(player.getUsedItemHand()) != stack) return;
        // Both edges of the use travel over the same connection. No client clock or charge.
        int ticks = player.getTicksUsingItem();
        if (ticks < 4) return;
        var ammo = draw(stack, player.getProjectile(stack), player);
        if (ammo.isEmpty()) return;
        int full = drawTicks(stack, level.registryAccess());
        stack.remove(AFTER_ROLL);
        boolean perfect = Math.abs(ticks - full) <= MARGIN;
        Limbs limbs = limbs(stack, level.registryAccess());
        float power = (float) Math.pow(Math.min(1, (double) ticks / (full - MARGIN)), limbs.snap());
        float speed = (float) limbs.arrowSpeed() * power;
        float error = ticks > shakeAfter(full) ? 6 : 0;
        double damage =
                Weapons.shot(stack, level.registryAccess(), Network.Settings.own()).damage();
        // Vanilla multiplies by impact speed. A weak shot loses both speed and force.
        double strength = damage / 2 / limbs.arrowSpeed() * power * (perfect ? 1 + BONUS : 1);
        boolean whole = ticks >= full - MARGIN;
        var shot = new Shot(new Volley(player, stack, perfect), whole, perfect);
        var release =
                new Release(
                        shot,
                        stack,
                        player.getUsedItemHand(),
                        ammo,
                        strength,
                        speed,
                        error,
                        whole ? limbs.pierces() : 0,
                        (perfect ? 1.45f : 0.8f + power * 0.3f)
                                * (limbs.stance() == Stance.LONG ? .75f : 1),
                        limbs.arrows());
        release.loose(this, world, player);
        if (release.left > 0) LATER.put(player, release);
        if (perfect) {
            // At the string, beside the sight. In front of the eyes they hide the target.
            int side = player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            var beside = Vec3.directionFromRotation(0, player.getYRot() + 90 * side).scale(.55);
            var at = player.getEyePosition().add(player.getLookAngle().scale(1.1)).add(beside);
            world.sendParticles(ParticleTypes.CRIT, at.x, at.y - .35, at.z, 5, .06, .06, .06, .05);
        }
        stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(player.getUsedItemHand()));
        player.awardStat(Stats.ITEM_USED.get(this));
    }

    @Override
    public void inventoryTick(
            ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        WeaponItem.tick(stack, level, entity, selected);
        if (!(entity instanceof ServerPlayer player)) return;
        Release later = LATER.get(player);
        if (later != null && later.stack == stack) {
            if (!ready(player, stack) || player.getItemInHand(later.hand) != stack)
                LATER.remove(player);
            else if (--later.wait <= 0) {
                later.loose(this, player.serverLevel(), player);
                if (later.left == 0) LATER.remove(player);
            }
        }
        rolled(player, stack);
    }

    /** A roll readies the next draw of limbs that are quick after one. */
    private static void rolled(ServerPlayer player, ItemStack stack) {
        boolean held = player.getMainHandItem() == stack || player.getOffhandItem() == stack;
        if (held && Rolling.is(player)) {
            if (limbs(stack, player.registryAccess()).afterRoll() < 1) stack.set(AFTER_ROLL, READY);
            return;
        }
        Integer left = stack.get(AFTER_ROLL);
        if (left == null || held && player.getUseItem() == stack) return;
        // Set rarely: every change goes to all who see the player.
        if (!held || player.tickCount % READY == 0) {
            if (!held || left == 0) stack.remove(AFTER_ROLL);
            else stack.set(AFTER_ROLL, 0);
        }
    }

    /** The heaviest bows are heard by everybody near. */
    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        super.onUseTick(level, user, stack, remaining);
        if (!(level instanceof ServerLevel world)) return;
        int ticks = user.getTicksUsingItem();
        int full = drawTicks(stack, level.registryAccess());
        if (ticks != 4 && ticks != full / 2) return;
        limbs(stack, level.registryAccess())
                .creak()
                .ifPresent(sound ->
                        world.playSound(
                                null,
                                user.getX(),
                                user.getY(),
                                user.getZ(),
                                sound,
                                SoundSource.PLAYERS,
                                1.5f,
                                ticks == 4 ? .5f : .62f));
    }

    @Override
    public boolean canBeEnchantedWith(
            ItemStack stack, Holder<Enchantment> enchantment, EnchantingContext context) {
        return WeaponItem.fits(this, enchantment)
                && super.canBeEnchantedWith(stack, enchantment, context);
    }

    @Override
    public void appendHoverText(
            ItemStack stack, Item.TooltipContext context, List<Component> lines, TooltipFlag flag) {
        WeaponItem.describe(stack, context, lines);
    }

    /** One release and which of its arrows are still on the strings. */
    private static final class Release {
        private final Shot shot;
        private final ItemStack stack;
        private final InteractionHand hand;
        private final List<ItemStack> ammo;
        private final double strength;
        private final float speed;
        private final float error;
        private final int pierces;
        private final float pitch;
        private final Optional<Limbs.Many> many;
        private final int count;
        private int left;
        private int wait;

        Release(
                Shot shot,
                ItemStack stack,
                InteractionHand hand,
                List<ItemStack> ammo,
                double strength,
                float speed,
                float error,
                int pierces,
                float pitch,
                Optional<Limbs.Many> many) {
            this.shot = shot;
            this.stack = stack;
            this.hand = hand;
            this.ammo = ammo;
            this.strength = strength;
            this.speed = speed;
            this.error = error;
            this.pierces = pierces;
            this.pitch = pitch;
            this.many = many;
            count = many.map(Limbs.Many::count).orElse(1);
            left = count;
        }

        /** All at once, or the next one. */
        void loose(BowWeapon bow, ServerLevel world, ServerPlayer player) {
            int apart = many.map(Limbs.Many::apart).orElse(0);
            int now = apart == 0 ? left : 1;
            int first = count - left;
            double spread = many.map(Limbs.Many::spread).orElse(0.0);
            float enchanted = EnchantmentHelper.processProjectileSpread(world, stack, player, 0);
            for (int i = 0; i < ammo.size(); i++) {
                float angle = ammo.size() == 1 ? 0 : enchanted * (2f * i / (ammo.size() - 1) - 1);
                for (int n = first; n < first + now; n++) {
                    // From the middle outwards, so that the first is the one that was aimed.
                    double aside = (n + 1) / 2 * (n % 2 == 0 ? 1 : -1) * spread;
                    one(bow, world, player, i, n > 0, angle + (float) aside);
                }
            }
            left -= now;
            wait = apart;
            float volume = count == 1 || apart == 0 ? 1 : .6f;
            sound(world, player, SoundEvents.ARROW_SHOOT, volume, pitch + .08f * first);
            many.flatMap(Limbs.Many::note)
                    .ifPresent(note -> sound(world, player, note, 1, NOTES[first % NOTES.length]));
        }

        private void one(
                BowWeapon bow,
                ServerLevel world,
                ServerPlayer player,
                int index,
                boolean extra,
                float angle) {
            AbstractArrow arrow =
                    (AbstractArrow)
                            bow.createProjectile(world, player, stack, ammo.get(index), false);
            arrow.setBaseDamage(arrow.getBaseDamage() * strength / count);
            // One arrow went into the bow, so one can be picked up.
            if (extra) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            if (pierces > arrow.getPierceLevel())
                ((ArrowAccessor) arrow).slopWeapons$pierce((byte) pierces);
            shot.attach(arrow);
            bow.shootProjectile(player, arrow, index, speed, error, angle, null);
            // Start at the bow when there is room. Never skip a wall or a nearby target.
            var ahead = arrow.getDeltaMovement().normalize().scale(.82);
            var path = arrow.getBoundingBox().expandTowards(ahead);
            if (world.noCollision(arrow, path) && world.getEntities(player, path).isEmpty()) {
                arrow.setPos(arrow.position().add(ahead));
            }
            world.addFreshEntity(arrow);
        }

        private static final float[] NOTES = {.75f, .94f, 1.12f, 1.5f};

        private static void sound(
                ServerLevel world, Player player, SoundEvent sound, float volume, float pitch) {
            world.playSound(
                    null,
                    player.getX(),
                    player.getY(),
                    player.getZ(),
                    sound,
                    SoundSource.PLAYERS,
                    volume,
                    pitch);
        }
    }
}
