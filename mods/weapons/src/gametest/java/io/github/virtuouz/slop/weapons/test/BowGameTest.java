package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.DrawnBow;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.Volley;
import io.github.virtuouz.slop.core.api.gear.bench.BenchOffer;
import io.github.virtuouz.slop.core.api.gear.bench.BenchView;
import io.github.virtuouz.slop.core.api.gear.score.GearWorth;
import io.github.virtuouz.slop.core.impl.gear.BenchTabs;
import io.github.virtuouz.slop.weapons.impl.BowWeapon;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.Workbench;
import io.github.virtuouz.slop.weapons.impl.data.Base;
import io.github.virtuouz.slop.weapons.impl.data.Part;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import io.github.virtuouz.slop.weapons.impl.gem.BloodDebt;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.fabricmc.fabric.api.item.v1.EnchantingContext;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.entity.projectile.SpectralArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

public final class BowGameTest implements FabricGameTest {
    @GameTest(template = EMPTY_STRUCTURE)
    public void everyWholeBowRecipeHasOnlyItsOwnMaterial(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        for (String kind : List.of("short", "long")) {
            for (String metal : List.of("iron", "copper", "diamond", "netherite")) {
                var recipe = id(metal + "_" + kind + "_bow");
                h.assertTrue(
                        h.getLevel().getRecipeManager().byKey(recipe).isEmpty(),
                        "Crafted whole: " + recipe);
            }
            for (String material :
                    List.of("bone", "wither_bone", "boss_bone", "lapis", "amethyst", "echo"))
                plain(h, access, material, kind);
        }
        // What is only found has no recipe.
        for (var recipe : h.getLevel().getRecipeManager().getRecipes()) {
            var made = recipe.value().getResultItem(access);
            if (made.getItem() instanceof BowWeapon) {
                var limbs = Weapons.data(made).part(Part.Slot.LIMBS).orElseThrow().getPath();
                h.assertTrue(
                        limbs.equals("short_limbs") || limbs.equals("long_limbs"),
                        recipe.id() + " crafts " + limbs);
            }
        }
        h.succeed();
    }

    private static void plain(
            GameTestHelper h, RegistryAccess access, String material, String kind) {
        var result =
                h.getLevel()
                        .getRecipeManager()
                        .byKey(id(material + "_" + kind + "_bow"))
                        .orElseThrow()
                        .value()
                        .getResultItem(access)
                        .copy();
        Weapons.refresh(result, access);
        var data = Weapons.data(result);
        h.assertTrue(
                result.is(kind.equals("long") ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW)
                        && data.material().equals(Optional.of(id(material)))
                        && data.handleMaterial().isEmpty()
                        && data.base().equals(Optional.of(Base.CRAFTED))
                        && data.part(Part.Slot.LIMBS).equals(Optional.of(id(kind + "_limbs")))
                        && data.part(Part.Slot.GRIP).equals(Optional.of(id("bow_grip")))
                        && data.spell().isEmpty()
                        && data.effects().isEmpty(),
                material);
        h.assertTrue(
                Weapons.durability(access, result).orElseThrow() == result.getMaxDamage(),
                "Wear " + material);
    }

    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", name);
    }

    private static final List<String> LONG =
            List.of("long_limbs", "ribcage_limbs", "harp_limbs", "spine_limbs", "gallows_limbs");

    private static ItemStack bow(String material, boolean rolled) {
        return bow("short_limbs", material, rolled);
    }

    private static ItemStack bow(String limbs, String material, boolean rolled) {
        ItemStack stack =
                new ItemStack(LONG.contains(limbs) ? WeaponItems.LONG_BOW : WeaponItems.SHORT_BOW);
        var data =
                new WeaponData(
                                0,
                                Optional.of(id(rolled ? "legendary" : "common")),
                                Optional.of(id(material)),
                                Optional.of(id(limbs)),
                                Optional.of(id("bow_grip")),
                                rolled
                                        ? List.of(new RolledEffect(id("last_breath"), .08))
                                        : List.of(),
                                rolled ? List.of(id("blood_debt")) : List.of(),
                                Optional.empty(),
                                WeaponData.VERSION)
                        .withBase(Base.CRAFTED);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data));
        return stack;
    }

    @SuppressWarnings("removal")
    private static ServerPlayer archer(GameTestHelper h, ItemStack weapon) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.setNoGravity(true);
        player.setPos(h.absoluteVec(new Vec3(1, 32, 1)));
        player.setXRot(0);
        player.setYRot(0);
        player.setItemInHand(HAND, weapon);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW, 64));
        player.doTick();
        player.doTick();
        return player;
    }

    private static void remove(ServerPlayer player) {
        player.server.getPlayerList().remove(player);
    }

    private static Mob target(GameTestHelper h, ServerPlayer player, int range) {
        var mob = h.spawnWithNoFreeWill(EntityType.IRON_GOLEM, 1, 2, 1);
        mob.setPos(player.position().add(0, 0, range));
        return mob;
    }

    private static List<AbstractArrow> shots(ServerPlayer player) {
        return player.serverLevel()
                .getEntitiesOfClass(
                        AbstractArrow.class,
                        player.getBoundingBox().inflate(2),
                        a -> a.getOwner() == player);
    }

    private static List<AbstractArrow> fire(ServerPlayer player, int ticks) {
        player.getMainHandItem().use(player.level(), player, HAND);
        for (int t = 0; t < ticks; t++) player.doTick();
        player.releaseUsingItem();
        return shots(player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWorkbenchReforgesNoBow(GameTestHelper h) {
        var tab = BenchTabs.all().get(Workbench.HANDLE_TAB);
        for (String material : List.of("iron", "diamond", "bone")) {
            ItemStack bow = bow(material, false);
            var view =
                    new BenchView(
                            h.getLevel().registryAccess(),
                            bow,
                            new ItemStack(Items.IRON_INGOT, 8),
                            ItemStack.EMPTY,
                            false);
            h.assertTrue(
                    !tab.isFor(view)
                            && tab.offer(view, "slop_weapons:short_grip")
                                    instanceof BenchOffer.Refused,
                    "The bench takes apart a " + material + " bow");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void releasePacketsCannotSetTheClock(GameTestHelper h) {
        var bow = bow("iron", false);
        var player = archer(h, bow);
        // The packet sequence, face and position come from the client.
        var release =
                new ServerboundPlayerActionPacket(
                        ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM,
                        new BlockPos(16, 16, 16),
                        Direction.UP,
                        16);
        player.connection.handlePlayerAction(release);
        h.assertTrue(shots(player).isEmpty(), "No draw");
        for (int ticks : List.of(5, 16)) {
            // Deliver both actions two ticks (100 ms) late.
            for (int i = 0; i < 2; i++) player.doTick();
            bow.use(player.level(), player, HAND);
            for (int i = 2; i < ticks + 2; i++) player.doTick();
            player.connection.handlePlayerAction(release);
            player.connection.handlePlayerAction(release);
            var fired = shots(player);
            h.assertTrue(
                    fired.size() == 1 && (fired.getFirst().getBaseDamage() > 2.4) == (ticks == 16),
                    "Forged or repeated release at " + ticks);
            fired.getFirst().discard();
        }
        remove(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyActualUseCounts(GameTestHelper h) {
        var bow = bow("iron", false);
        var player = archer(h, bow);
        var draw = (DrawnBow) bow.getItem();
        h.assertTrue(
                draw.drawTicks(bow, player.registryAccess()) == 16 && draw.shakeAfter(16) == 36,
                "Timing");
        h.assertTrue(draw.drawTicks(bow("bone", false), player.registryAccess()) == 14, "Bone");
        var reroll = new WeaponGear().reroll().orElseThrow();
        var payment = new ItemStack(Items.AMETHYST_SHARD, 64);
        h.assertTrue(
                reroll.accepts(player, new ItemStack(WeaponItems.SWORD), payment)
                        && !reroll.accepts(player, bow, payment),
                "Rerolled limbs");
        h.assertTrue(Rework.offered(player.registryAccess(), bow).isEmpty(), "Another grip");
        var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        for (var key :
                List.of(
                        Enchantments.INFINITY,
                        Enchantments.POWER,
                        Enchantments.PUNCH,
                        Enchantments.FLAME,
                        Enchantments.UNBREAKING,
                        Enchantments.MENDING,
                        Enchantments.SHARPNESS)) {
            h.assertTrue(
                    bow.canBeEnchantedWith(registry.getOrThrow(key), EnchantingContext.ACCEPTABLE)
                            != key.equals(Enchantments.SHARPNESS),
                    "Fit " + key);
        }
        bow.use(player.level(), player, HAND);
        // Even a forged perfect time passed directly to the item cannot create a shot.
        bow.releaseUsing(player.level(), player, bow.getUseDuration(player) - 16);
        player.releaseUsingItem();
        h.assertTrue(shots(player).isEmpty() && player.getOffhandItem().getCount() == 64, "Forged");
        for (int ticks : List.of(4, 13, 14, 16, 18, 19, 40)) {
            AbstractArrow shot = fire(player, ticks).getFirst();
            h.assertTrue(
                    (shot.getBaseDamage() > 2.4) == (ticks >= 14 && ticks <= 18),
                    "Window " + ticks);
            if (ticks == 4) h.assertTrue(shot.getDeltaMovement().length() < 1, "Quick");
            shot.discard();
        }
        h.assertTrue(
                bow.getDamageValue() == 7 && player.getOffhandItem().getCount() == 57,
                "Wear or ammo");
        bow.enchant(registry.getOrThrow(Enchantments.INFINITY), 1);
        fire(player, 16).getFirst().discard();
        h.assertTrue(player.getOffhandItem().getCount() == 57, "Infinity");
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SPECTRAL_ARROW, 2));
        var spectral = fire(player, 16).getFirst();
        h.assertTrue(
                spectral instanceof SpectralArrow && player.getOffhandItem().getCount() == 1,
                "Spectral arrow");
        spectral.discard();
        bow.enchant(registry.getOrThrow(Enchantments.POWER), 4);
        var tipped = new ItemStack(Items.TIPPED_ARROW);
        player.setItemInHand(InteractionHand.OFF_HAND, tipped);
        var powered = fire(player, 16).getFirst();
        h.assertTrue(tipped.isEmpty(), "Infinity on tipped arrow");
        player.setItemInHand(HAND, new ItemStack(Items.IRON_SWORD));
        var victim = target(h, player, 2);
        powered.tick();
        h.assertTrue(victim.getHealth() < victim.getMaxHealth() - 8, "Lost Power");
        victim.discard();
        player.setItemInHand(HAND, bow);
        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.ARROW));
        bow.setDamageValue(bow.getMaxDamage());
        h.assertTrue(fire(player, 16).isEmpty(), "Broken");
        remove(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aVolleyOwnsOneHitEvenAfterASwap(GameTestHelper h) {
        var bow = bow("iron", true);
        var player = archer(h, bow);
        var registry = player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        bow.enchant(registry.getOrThrow(Enchantments.MULTISHOT), 1);
        bow.enchant(registry.getOrThrow(Enchantments.PIERCING), 2);
        bow.enchant(registry.getOrThrow(Enchantments.FLAME), 1);
        double[] stagger = {0};
        int id = player.getId();
        Stagger.ADDED.register((mob, owner, points) -> {
            if (owner.getId() == id) stagger[0] += points;
        });
        for (int i = 0; i < 70; i++) player.tick();
        player.hurt(player.damageSources().generic(), 12);
        player.getFoodData().setFoodLevel(14);
        player.setHealth(8);
        var arrows = fire(player, 16);
        h.assertTrue(
                arrows.size() == 3 && player.getOffhandItem().getCount() == 63,
                "Multishot " + arrows);
        player.setItemInHand(HAND, new ItemStack(Items.IRON_SWORD));
        bow.remove(WeaponComponent.TYPE);
        float debt = BloodDebt.owed(player);
        h.assertTrue(debt > 0, "No debt");
        for (var arrow : arrows) {
            h.assertTrue(arrow.getPierceLevel() == 2 && arrow.isOnFire(), "Enchantments");
            h.assertTrue(
                    arrow.getWeaponItem() != bow
                            && Weapons.form(arrow.getWeaponItem(), player.registryAccess()) == 5,
                    "Copy");
            for (int i = 0; i < 2; i++) {
                Mob victim = target(h, player, 2);
                victim.setHealth(4);
                arrow.setPos(player.getEyePosition());
                arrow.setDeltaMovement(0, 0, 3);
                arrow.tick();
                h.assertTrue(victim.isDeadOrDying(), "No arrow damage");
                victim.discard();
            }
            arrow.discard();
        }
        h.assertTrue(stagger[0] == 10, "Stagger " + stagger[0]);
        h.assertTrue(
                Math.abs(BloodDebt.owed(player) - (debt - 2)) < .01,
                "Gem paid " + (debt - BloodDebt.owed(player)));
        h.assertTrue(Math.abs(player.getHealth() - 9.92) < .01, "Healed to " + player.getHealth());
        remove(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSavedArrowKeepsDamageAndGainsNothingFromANewWeapon(GameTestHelper h) {
        var player = archer(h, bow("iron", false));
        var arrow = fire(player, 16).getFirst();
        CompoundTag saved = arrow.saveWithoutId(new CompoundTag());
        Arrow restored = new Arrow(EntityType.ARROW, h.getLevel());
        restored.load(saved);
        h.assertTrue(
                restored.getOwner() == player
                        && restored.getBaseDamage() == arrow.getBaseDamage()
                        && ItemStack.matches(restored.getWeaponItem(), arrow.getWeaponItem()),
                "Arrow save");
        player.setItemInHand(HAND, bow("iron", true));
        player.setHealth(6);
        for (var shot : List.of(arrow, restored)) {
            Mob mob = target(h, player, 2);
            mob.setHealth(2);
            shot.tick();
            h.assertTrue(mob.isDeadOrDying() && player.getHealth() == 6, "Borrowed a kill");
            mob.discard();
        }
        var gone = fire(player, 16).getFirst();
        remove(player);
        Mob mob = target(h, player, 2);
        h.assertFalse(Volley.hit(gone, mob, 6), "Logged out");
        gone.discard();
        mob.discard();
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSpellComesFromTheArrowAndEndsWithTheArcher(GameTestHelper h) {
        var bow = bow("lapis", false);
        bow.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        Weapons.data(bow).withSpell(Optional.of(id("gathering_light")))));
        var player = archer(h, bow);
        var arrow = fire(player, 16).getFirst();
        player.setItemInHand(HAND, new ItemStack(Items.IRON_SWORD));
        var first = target(h, player, 2);
        arrow.tick();
        h.assertTrue(first.getDeltaMovement().z > .9, "The shot lost Gathering Light");
        first.discard();
        player.setItemInHand(HAND, bow);
        var last = fire(player, 16).getFirst();
        player.setHealth(0);
        var second = target(h, player, 2);
        h.assertFalse(Volley.hit(last, second, 7), "Dead owner");
        last.tick();
        h.assertTrue(
                second.getHealth() < second.getMaxHealth() && second.getDeltaMovement().z < .1,
                "Physical damage only");
        second.discard();
        remove(player);
        h.succeed();
    }

    /** Straight at the crosshair, below it only by what the arrow falls on its way. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theArrowFliesWhereTheArcherLooks(GameTestHelper h) {
        for (float yaw : new float[] {0, 137}) {
            for (float pitch : new float[] {-40, 0, 25}) {
                var player = archer(h, bow("iron", false));
                player.setYRot(yaw);
                player.setXRot(pitch);
                Vec3 eye = player.getEyePosition();
                Vec3 look = player.getLookAngle();
                Vec3 aside = Vec3.directionFromRotation(0, yaw + 90);
                AbstractArrow arrow = fire(player, 16).getFirst();
                Vec3 before = arrow.position();
                for (int range : new int[] {5, 10, 20}) {
                    while (arrow.position().subtract(eye).dot(look) < range) {
                        before = arrow.position();
                        arrow.tick();
                    }
                    double from = before.subtract(eye).dot(look);
                    double to = arrow.position().subtract(eye).dot(look);
                    Vec3 at = before.lerp(arrow.position(), (range - from) / (to - from));
                    Vec3 off = at.subtract(eye.add(look.scale(range)));
                    double fall = -off.y;
                    LoggerFactory.getLogger("short_bow")
                            .info(
                                    "Pitch {} at {} blocks: {} aside, {} below the sight",
                                    pitch,
                                    range,
                                    off.dot(aside),
                                    fall);
                    h.assertTrue(
                            Math.abs(off.dot(aside)) < .15
                                    && fall > 0
                                    && fall < (range == 5 ? .25 : range == 10 ? .5 : 1.6),
                            "Pitch " + pitch + " at " + range + " blocks: " + off);
                }
                arrow.discard();
                remove(player);
            }
        }
        h.succeed();
    }

    /** Loot and mobs follow the gear, so a better bow has to count for more. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void aBetterBowIsWorthMore(GameTestHelper h) {
        var access = h.getLevel().registryAccess();
        double before = 0;
        for (String material : List.of("copper", "iron", "diamond", "netherite")) {
            double worth = GearWorth.of(bow(material, false), access).orElseThrow();
            LoggerFactory.getLogger("short_bow").info("A {} bow is worth {}", material, worth);
            h.assertTrue(worth > before, material + " is worth " + worth + " after " + before);
            before = worth;
        }
        h.succeed();
    }

    /** One arrow straight into the target, and what it did. */
    private static float strike(AbstractArrow arrow, Mob target) {
        target.invulnerableTime = 0;
        float before = target.getHealth();
        for (int i = 0; i < 20 && !arrow.isRemoved() && target.getHealth() == before; i++)
            arrow.tick();
        arrow.discard();
        return before - target.getHealth();
    }

    private static boolean slowed(Mob mob) {
        return mob.getAttribute(Attributes.MOVEMENT_SPEED)
                .hasModifier(ResourceLocation.parse("slop_weapons:chill"));
    }

    /** Hit one enemy twice and the jaw is shut. Another one in between starts the count again. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void theLockjawClosesOnTheSecondHit(GameTestHelper h) {
        var bow = bow("jaw_limbs", "iron", false);
        h.assertTrue(
                bow.getHoverName().getString().equals("Lockjaw")
                        && bow("iron", false).getHoverName().getString().equals("Short Bow"),
                "Name " + bow.getHoverName().getString());
        var player = archer(h, bow);
        var plain = archer(h, bow("iron", false));
        plain.setPos(player.position().add(-9, 0, 0));
        var first = target(h, player, 2);
        var second = target(h, player, 2);
        second.setPos(player.position().add(9, 0, 0));
        var third = target(h, plain, 2);
        // Hits of one tick count as one, so each has its own.
        h.runAfterDelay(
                1,
                () -> {
                    shoot(h, player, first);
                    shoot(h, plain, third);
                    h.assertFalse(slowed(first), "One was enough");
                    first.setPos(player.position().add(9, 0, 0));
                    second.setPos(player.position().add(0, 0, 2));
                });
        h.runAfterDelay(
                2,
                () -> {
                    shoot(h, player, second);
                    shoot(h, plain, third);
                    h.assertFalse(slowed(second), "The count went over to another one");
                    h.assertFalse(slowed(third), "A plain bow bites");
                });
        h.runAfterDelay(
                3,
                () -> {
                    shoot(h, player, second);
                    h.assertTrue(slowed(second) && !slowed(first), "The jaw stayed open");
                });
        h.runAfterDelay(33, () -> h.assertTrue(slowed(second), "It let go too early"));
        h.runAfterDelay(
                46,
                () -> {
                    h.assertFalse(slowed(second), "It never lets go");
                    remove(player);
                    remove(plain);
                    h.succeed();
                });
    }

    private static void shoot(GameTestHelper h, ServerPlayer player, Mob target) {
        h.assertTrue(strike(fire(player, 16).getFirst(), target) > 0, "Missed");
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theLongbowIsForAFullDrawAndForFar(GameTestHelper h) {
        var bow = bow("long_limbs", "iron", false);
        var player = archer(h, bow);
        var draw = (DrawnBow) bow.getItem();
        h.assertTrue(draw.drawTicks(bow, player.registryAccess()) == 25, "Draw");
        h.assertTrue(
                draw.shape(bow, player.registryAccess()).stance() == DrawnBow.Stance.LONG,
                "Stance");
        var early = fire(player, 11).getFirst();
        var full = fire(player, 30).stream().filter(a -> a != early).findFirst().orElseThrow();
        double slow = early.getDeltaMovement().length();
        double fast = full.getDeltaMovement().length();
        h.assertTrue(Math.abs(fast - 3.8) < .05 && slow < 1, "Speed " + slow + " to " + fast);
        early.discard();
        var close = target(h, player, 3);
        float near = strike(full, close);
        close.discard();
        player.setXRot(-3);
        float far = strike(fire(player, 30).getFirst(), target(h, player, 28));
        h.assertTrue(near == 9 && far > near + 1 && far < 11, "Near " + near + ", far " + far);
        remove(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void everyShapeStaysInTheBudget(GameTestHelper h) {
        int sword = measure(h, 2, new ItemStack(Items.IRON_SWORD), 0);
        var all =
                h
                        .getLevel()
                        .registryAccess()
                        .registryOrThrow(WeaponRegistries.PARTS)
                        .keySet()
                        .stream()
                        .map(ResourceLocation::getPath)
                        .filter(name -> name.endsWith("_limbs"))
                        .sorted()
                        .toList();
        h.assertTrue(all.size() >= 10, "Only " + all);
        List<String> wrong = new ArrayList<>();
        for (String limbs : all) {
            var bow = bow(limbs, "iron", false);
            int full = ((BowWeapon) bow.getItem()).drawTicks(bow, h.getLevel().registryAccess());
            for (int range : List.of(2, 18, 28)) {
                int held = measure(h, range, bow.copy(), full + 4);
                int perfect = measure(h, range, bow.copy(), full);
                LoggerFactory.getLogger("bow_budget")
                        .info(
                                "{} draws {} ticks, at {} blocks, in ten seconds: held {}, perfect {},"
                                        + " sword {}",
                                limbs,
                                full,
                                range,
                                held,
                                perfect,
                                sword);
                // Arrows have lost speed after 20 blocks.
                // From afar only the middle arrow of a fan is left.
                boolean fan = limbs.equals("ribcage_limbs") && range > 2;
                if (!(fan
                        ? held > 0 && held < 30 && perfect < 40
                        : held >= (range > 20 ? 45 : 54)
                                && held <= 70
                                && perfect > held
                                && perfect <= sword))
                    wrong.add(limbs + " at " + range + ": " + held + " and " + perfect);
            }
        }
        h.assertTrue(wrong.isEmpty(), "Out of the budget: " + wrong);
        h.succeed();
    }

    /** Ticks what this archer has in the air, as the archer also ticks. */
    private static void fly(ServerPlayer player, int ticks) {
        for (int i = 0; i < ticks; i++) {
            for (var arrow : inTheAir(player)) if (!arrow.isRemoved()) arrow.tick();
            player.doTick();
        }
    }

    private static List<AbstractArrow> inTheAir(ServerPlayer player) {
        return player.serverLevel()
                .getEntitiesOfClass(
                        AbstractArrow.class,
                        player.getBoundingBox().inflate(48),
                        a -> a.getOwner() == player);
    }

    private static void clear(ServerPlayer player, Mob... mobs) {
        inTheAir(player).forEach(AbstractArrow::discard);
        for (Mob mob : mobs) mob.discard();
        remove(player);
    }

    private static Mob zombie(GameTestHelper h, ServerPlayer player, double aside, double range) {
        var mob = h.spawnWithNoFreeWill(EntityType.HUSK, 1, 2, 1);
        mob.setNoGravity(true);
        mob.setPos(player.position().add(aside, 0, range));
        return mob;
    }

    private static float lost(Mob mob) {
        return mob.getMaxHealth() - mob.getHealth();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theRibcageLoosesThreeFromOne(GameTestHelper h) {
        var player = archer(h, bow("ribcage_limbs", "iron", false));
        var near = target(h, player, 3);
        var arrows = fire(player, 30);
        h.assertTrue(
                arrows.size() == 3
                        && player.getOffhandItem().getCount() == 63
                        && arrows.stream()
                                        .filter(a -> a.pickup == AbstractArrow.Pickup.ALLOWED)
                                        .count()
                                == 1,
                "Fan of " + arrows.size());
        fly(player, 4);
        h.assertTrue(lost(near) >= 8, "All three hit once: " + lost(near));
        near.discard();
        var far = target(h, player, 14);
        float before = lost(far);
        fire(player, 30);
        fly(player, 12);
        h.assertTrue(lost(far) - before > 0 && lost(far) - before < 5, "One hits: " + lost(far));
        clear(player, far);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void powerCountsOnceInTheShotTooltip(GameTestHelper h) {
        var power =
                h.getLevel()
                        .registryAccess()
                        .lookupOrThrow(Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.POWER);
        for (String limbs : List.of("short_limbs", "harp_limbs", "ribcage_limbs")) {
            var stack = bow(limbs, "iron", false);
            double before = shownShot(h, stack);
            stack.enchant(power, 4);
            double bonus = shownShot(h, stack) - before;
            h.assertTrue(Math.abs(bonus - 6) < 0.01, limbs + " Power IV added " + bonus);
        }
        h.succeed();
    }

    private static double shownShot(GameTestHelper h, ItemStack stack) {
        for (var line :
                stack.getTooltipLines(
                        Item.TooltipContext.of(h.getLevel()), null, TooltipFlag.NORMAL)) {
            if (line.getContents() instanceof TranslatableContents text
                    && text.getKey().equals("tooltip.slop_weapons.base.shot")) {
                return Double.parseDouble(text.getArgs()[0].toString());
            }
        }
        throw new AssertionError("No shot damage");
    }

    /** Power says what a shot is worth more, however many arrows it has. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void powerCountsOnceForAllArrows(GameTestHelper h) {
        float[] more = new float[2];
        for (int i = 0; i < 2; i++) {
            String limbs = i == 0 ? "short_limbs" : "ribcage_limbs";
            for (boolean power : new boolean[] {false, true}) {
                var bow = bow(limbs, "iron", false);
                if (power)
                    bow.enchant(
                            h.getLevel()
                                    .registryAccess()
                                    .lookupOrThrow(Registries.ENCHANTMENT)
                                    .getOrThrow(Enchantments.POWER),
                            5);
                var player = archer(h, bow);
                var near = target(h, player, 3);
                fire(player, 30);
                fly(player, 4);
                more[i] += power ? lost(near) : -lost(near);
                clear(player, near);
            }
        }
        h.assertTrue(
                more[0] > 5 && Math.abs(more[0] - more[1]) <= 3,
                "Power adds " + more[0] + " and " + more[1]);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theHarpFollowsTheArcher(GameTestHelper h) {
        var bow = bow("harp_limbs", "iron", false);
        var player = archer(h, bow);
        h.assertTrue(fire(player, 34).size() == 1, "The first alone");
        for (int i = 0; i < 9; i++) {
            player.setYRot(player.getYRot() + 10);
            player.doTick();
        }
        var arrows = inTheAir(player);
        h.assertTrue(
                arrows.size() == 4
                        && arrows.stream()
                                        .map(a -> Math.round(a.getDeltaMovement().x * 10))
                                        .distinct()
                                        .count()
                                == 4,
                "Four on four ways: " + arrows.size());
        for (int i = 0; i < 9; i++) player.doTick();
        h.assertTrue(inTheAir(player).size() == 4, "More than four");
        arrows.forEach(AbstractArrow::discard);
        player.setYRot(0);
        fire(player, 34);
        player.setItemInHand(HAND, new ItemStack(Items.IRON_SWORD));
        player.getInventory().setItem(20, bow);
        for (int i = 0; i < 12; i++) player.doTick();
        player.getInventory().setItem(20, ItemStack.EMPTY);
        player.setItemInHand(HAND, bow);
        for (int i = 0; i < 12; i++) player.doTick();
        h.assertTrue(inTheAir(player).size() == 1, "It plays on in the bag");
        clear(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWishboneSplitsBeforeItHits(GameTestHelper h) {
        var player = archer(h, bow("wishbone_limbs", "iron", false));
        var left = zombie(h, player, -.6, 14);
        var right = zombie(h, player, .6, 14);
        fire(player, 20);
        fly(player, 2);
        h.assertTrue(inTheAir(player).size() == 1, "Too early");
        fly(player, 8);
        h.assertTrue(
                lost(left) > 0 && lost(right) > 0,
                "Two who stand together: " + lost(left) + ", " + lost(right));
        left.discard();
        right.discard();
        inTheAir(player).forEach(AbstractArrow::discard);
        // Aimed well beside a slim one, a half still finds it.
        var slim = zombie(h, player, .9, 14);
        fire(player, 20);
        fly(player, 10);
        float half = lost(slim);
        slim.discard();
        inTheAir(player).forEach(AbstractArrow::discard);
        var wide = target(h, player, 14);
        fire(player, 20);
        fly(player, 10);
        h.assertTrue(half > 0 && lost(wide) >= 2 * half - 1, half + " and " + lost(wide));
        clear(player, wide);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSpineGoesThroughThree(GameTestHelper h) {
        var player = archer(h, bow("spine_limbs", "iron", false));
        for (int ticks : new int[] {32, 15}) {
            Mob[] line = new Mob[4];
            for (int i = 0; i < 4; i++) line[i] = target(h, player, 3 + 2 * i);
            fire(player, ticks);
            fly(player, 10);
            long hit = Stream.of(line).filter(mob -> lost(mob) > 0).count();
            h.assertTrue(hit == (ticks == 32 ? 3 : 1), hit + " after " + ticks + " ticks");
            for (Mob mob : line) mob.discard();
            inTheAir(player).forEach(AbstractArrow::discard);
        }
        clear(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theGallowsThrowsEvenAGolem(GameTestHelper h) {
        var player = archer(h, bow("gallows_limbs", "iron", false));
        for (int ticks : new int[] {42, 24}) {
            var golem = target(h, player, 3);
            fire(player, ticks);
            fly(player, 4);
            double away = golem.getDeltaMovement().z;
            h.assertTrue(
                    lost(golem) > 0 && (away > .6) == (ticks == 42),
                    "Thrown " + away + " after " + ticks + " ticks");
            golem.discard();
        }
        clear(player);
        h.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSickleCutsOnlyOnAPerfectRelease(GameTestHelper h) {
        var perfect = archer(h, bow("sickle_limbs", "iron", false));
        var held = archer(h, bow("sickle_limbs", "iron", false));
        held.setPos(perfect.position().add(9, 0, 0));
        Mob[] cut = {zombie(h, perfect, 0, 2), zombie(h, held, 0, 2)};
        fire(perfect, 16);
        fly(perfect, 2);
        fire(held, 21);
        fly(held, 2);
        float[] before = {lost(cut[0]), lost(cut[1])};
        h.assertTrue(before[0] > 0 && before[1] > 0, "Missed");
        h.runAfterDelay(
                75,
                () -> {
                    float more = lost(cut[0]) - before[0];
                    h.assertTrue(Math.abs(more - 2) < .1, "The wound took " + more);
                    h.assertTrue(lost(cut[1]) == before[1], "Cut without the right moment");
                    clear(perfect, cut[0]);
                    clear(held, cut[1]);
                    h.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void tenSecondsFromReady(GameTestHelper h) {
        for (int range : List.of(2, 18)) {
            int sword = measure(h, range, new ItemStack(Items.IRON_SWORD), 0);
            int ordinary = measure(h, range, bow("iron", false), 20);
            int perfect = measure(h, range, bow("iron", false), 16);
            LoggerFactory.getLogger("short_bow")
                    .info(
                            "200 ticks at {} blocks. Iron sword {}, full {}, perfect {}",
                            range,
                            sword,
                            ordinary,
                            perfect);
            h.assertTrue(
                    (range == 2 ? sword >= 90 : sword == 0)
                            && ordinary >= 54
                            && ordinary <= 70
                            && perfect > ordinary
                            && perfect <= 96,
                    "Damage " + range + " " + sword + " " + ordinary + " " + perfect);
        }
        h.succeed();
    }

    /** What ten seconds of shooting do. An arrow that is still in the air at the end counts too. */
    private static int measure(GameTestHelper h, int distance, ItemStack weapon, int draw) {
        var player = archer(h, weapon);
        // Far above the mobs and archers of other tests, who would stand in the way.
        player.setPos(player.position().add(0, 150, 0));
        // Far off, aim over the fall of the arrow.
        if (distance > 20) player.setXRot(-3);
        var mob = target(h, player, distance);
        for (int i = 0; i < 22; i++) player.doTick();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1024);
        mob.setHealth(1024);
        for (int t = 0; t < 200; t++) {
            if (draw == 0) {
                if (t % 25 % 12 == 0 && t % 25 < 24 && player.canInteractWithEntity(mob, 0))
                    player.attack(mob);
            } else if (t % (draw + 1) == 0)
                player.getMainHandItem().use(player.level(), player, HAND);
            else if (t % (draw + 1) == draw) player.releaseUsingItem();
            for (var arrow : inTheAir(player)) if (!arrow.isRemoved()) arrow.tick();
            if (mob.invulnerableTime > 0) mob.invulnerableTime--;
            player.doTick();
        }
        for (int t = 0; t < 20; t++) {
            for (var arrow : inTheAir(player)) if (!arrow.isRemoved()) arrow.tick();
            if (mob.invulnerableTime > 0) mob.invulnerableTime--;
        }
        int damage = Math.round(mob.getMaxHealth() - mob.getHealth());
        inTheAir(player).forEach(AbstractArrow::discard);
        mob.discard();
        remove(player);
        return damage;
    }
}
