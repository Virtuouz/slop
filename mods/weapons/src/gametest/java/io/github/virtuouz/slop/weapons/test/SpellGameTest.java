package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.HitShare;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.weapons.impl.LesserSpells;
import io.github.virtuouz.slop.weapons.impl.SpellRelease;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponGear;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.netty.buffer.Unpooled;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Registry;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

public final class SpellGameTest implements FabricGameTest, ModInitializer, GearMod {
    // Weapons' tests run without Combat. For these players alone let the core see the heavy
    // trigger.
    private static final String HEAVIES = "spell_test_heavies";

    @Override
    public void onInitialize() {
        Gear.register(id("test_spells"), this);
        Stagger.ADDED.register((mob, player, points) -> {
            if (mob.getTags().contains("spell_test")) {
                mob.addTag("stagger_" + points);
            }
        });
    }

    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return ResourceKey.createRegistryKey(id("no_test_effects"));
    }

    @Override
    public List<GearPiece> worn(Player player) {
        if (!player.getTags().contains(HEAVIES)) {
            return List.of();
        }
        ItemStack stack = player.getMainHandItem();
        var spell = LesserSpells.of(player.registryAccess(), stack, true);
        return List.of(new Held(stack, spell.stream().toList()));
    }

    private record Held(ItemStack stack, List<GearEffect> effects) implements GearPiece {
        @Override
        public GearSlot slot() {
            return GearSlot.WEAPON;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aReleaseKeepsTheWeaponAndWorldCoordinates(GameTestHelper helper) {
        Vec3 at = new Vec3(14999997.125, 64, -13999999.25);
        ItemStack stack = weapon("echo");
        stack.set(WeaponComponent.SIZE, "large");
        for (var kind : SpellRelease.Kind.values()) {
            var sent =
                    new SpellRelease(
                            kind,
                            2,
                            17,
                            at,
                            new Vec3(0, 0, 1),
                            true,
                            kind == SpellRelease.Kind.ECHO ? stack : ItemStack.EMPTY,
                            10,
                            2.5F,
                            0.625F,
                            List.of(at.add(0.125, 0.75, 0), at.add(-1.5, 0, 1)));
            var buffer =
                    new RegistryFriendlyByteBuf(
                            Unpooled.buffer(), helper.getLevel().registryAccess());
            try {
                SpellRelease.CODEC.encode(buffer, sent);
                var got = SpellRelease.CODEC.decode(buffer);
                helper.assertTrue(
                        got.kind() == kind
                                && got.owner() == 2
                                && got.target() == 17
                                && got.left()
                                && got.center().equals(at)
                                && got.forward().equals(sent.forward())
                                && got.ticks() == 10
                                && got.radius() == 2.5F
                                && got.fed() == 0.625F
                                && got.points().equals(sent.points())
                                && ItemStack.matches(got.weapon(), sent.weapon())
                                && !buffer.isReadable(),
                        "Changed release " + kind);
            } finally {
                buffer.release();
            }
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theSlotSurvivesSleepRefitsAndLoading(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        for (String name : List.of("echo", "gathering_light", "late_fire", "gone")) {
            ItemStack stack = weapon(name);
            var spell = LesserSpells.of(registries, stack, false).orElseThrow();
            if (name.equals("gone")) {
                helper.assertTrue(spell.data().isEmpty(), "Missing spell");
            } else {
                helper.assertTrue(
                        spell.data().isPresent()
                                && spell.asleep().isPresent() == name.equals("late_fire"),
                        "Without Combat " + name);
                helper.assertTrue(awake(helper, stack), "Arcane handle " + name);
            }
            helper.assertTrue(
                    BenchPresses.swap(
                                    registries,
                                    stack,
                                    new ItemStack(Items.IRON_INGOT, 4),
                                    id("short_grip"))
                            .isEmpty(),
                    "Remove arcane handle");
            helper.assertFalse(awake(helper, stack), "Awake on iron " + name);
            stack = ItemStack.parse(registries, stack.save(registries)).orElseThrow();
            helper.assertTrue(
                    Weapons.data(stack).spell().equals(Optional.of(id(name))), "Lost " + name);
            helper.assertTrue(
                    BenchPresses.swap(
                                    registries,
                                    stack,
                                    new ItemStack(Items.LAPIS_LAZULI, 4),
                                    id("straight_blade"))
                            .isEmpty(),
                    "Fit arcane blade");
            helper.assertTrue(awake(helper, stack) != name.equals("gone"), "Arcane blade " + name);
            stack.setDamageValue(stack.getMaxDamage());
            helper.assertFalse(awake(helper, stack), "Broken " + name);
        }
        ItemStack old = weapon("echo");
        old.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(Weapons.data(old).withSpell(Optional.empty())));
        old = ItemStack.parse(registries, old.save(registries)).orElseThrow();
        Weapons.refresh(old, registries);
        helper.assertTrue(
                BenchPresses.swap(
                                registries,
                                old,
                                new ItemStack(Items.LAPIS_LAZULI, 4),
                                id("straight_blade"))
                        .isEmpty(),
                "Replace old blade");
        helper.assertTrue(Weapons.data(old).spell().isEmpty(), "A refit rolled a spell");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theAnvilRollsOnceWhenTaken(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        player.getRandom().setSeed(339);
        var anvil = new WeaponGear().reroll().orElseThrow();
        Set<String> rolls = new HashSet<>();
        for (int i = 0; i < 160; i++) {
            ItemStack stack = weapon("late_fire");
            anvil.hide(player, stack);
            helper.assertTrue(Weapons.data(stack).spell().isEmpty(), "Preview leaked the spell");
            anvil.roll(player, stack);
            rolls.add(Weapons.data(stack).spell().map(ResourceLocation::getPath).orElse("empty"));
        }
        helper.assertTrue(rolls.equals(Set.of("empty", "echo", "gathering_light")), "" + rolls);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void echoCountsTheStrikingHandAndOneEnemy(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Mob boss = mob(helper, 1);
        boss.addTag("boss");
        Mob other = mob(helper, 2);
        player.setItemInHand(InteractionHand.OFF_HAND, weapon("echo"));
        helper.assertTrue(Effects.isBoss(boss), "Expected a boss");
        for (int tick = 1; tick <= 4; tick++) {
            helper.runAfterDelay(tick, () -> hit(player, boss, 8, false));
        }
        helper.runAfterDelay(
                5,
                () -> {
                    swap(player);
                    hit(player, boss, 8, false);
                });
        helper.runAfterDelay(6, () -> hit(player, other, 8, false));
        for (int tick = 7; tick <= 10; tick++) {
            helper.runAfterDelay(tick, () -> hit(player, boss, 8, false));
        }
        helper.runAfterDelay(11, () -> swap(player));
        helper.runAfterDelay(20, () -> near(helper, 20, boss.getHealth(), "Before tick ten"));
        helper.runAfterDelay(
                21,
                () -> {
                    near(helper, 16, boss.getHealth(), "Half of the fourth hit");
                    near(helper, 0.125, (20 - boss.getHealth()) / (4 * 8.0), "One enemy");
                    near(helper, 20, other.getHealth(), "Other enemy");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void echoUsesTheDamageOfARealVanillaHit(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        player.setNoGravity(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon("echo"));
        Mob target = mob(helper, 1);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        target.setHealth(200);
        float[] health = new float[5];
        health[0] = target.getHealth();
        for (int tick = 1; tick <= 4; tick++) {
            int hit = tick;
            helper.runAfterDelay(
                    tick,
                    () -> {
                        for (int i = 0; i < 40; i++) {
                            player.doTick();
                        }
                        target.invulnerableTime = 0;
                        player.attack(target);
                        health[hit] = target.getHealth();
                        helper.assertTrue(health[hit] < health[hit - 1], "Missed attack");
                    });
        }
        helper.runAfterDelay(
                15,
                () -> {
                    near(
                            helper,
                            health[4] - (health[3] - health[4]) / 2,
                            target.getHealth(),
                            "After armor");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void lightNeedsFourSecondsWithoutAnyHit(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Mob mob = mob(helper, 1);
        Mob boss = mob(helper, 2);
        boss.addTag("boss");
        boss.addTag("spell_test");
        player.setItemInHand(InteractionHand.OFF_HAND, weapon("gathering_light"));
        hit(player, mob, 5, false);
        near(helper, 0, mob.getDeltaMovement().length(), "Other hand");
        swap(player);
        helper.runAfterDelay(
                79,
                () -> {
                    hit(player, mob, 5, false);
                    near(helper, 0, mob.getDeltaMovement().length(), "Too soon");
                });
        helper.runAfterDelay(
                159,
                () -> {
                    hit(player, boss, 5, false);
                    helper.assertTrue(boss.getTags().contains("stagger_15.0"), "Boss stagger");
                    near(helper, 0, boss.getDeltaMovement().length(), "Moved boss");
                    player.setItemInHand(InteractionHand.MAIN_HAND, weapon("gathering_light"));
                    hit(player, mob, 5, false);
                    near(helper, 0, mob.getDeltaMovement().length(), "Swap reset the pause");
                    done(helper, player);
                });
    }

    /** Only the first of a swing's blows comes after a pause, so it acts for all of them. */
    @GameTest(template = EMPTY_STRUCTURE)
    public void lightIsWholeOnTheFirstOfSmallBlows(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon("gathering_light"));
        Mob boss = mob(helper, 1);
        boss.addTag("boss");
        boss.addTag("spell_test");
        HitShare.during(player, 0.25, () -> hit(player, boss, 2, false));
        helper.assertTrue(boss.getTags().contains("stagger_15.0"), "Stagger " + boss.getTags());
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void echoIsHalfASwingWithSmallBlows(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon("echo"));
        Mob target = mob(helper, 1);
        for (int tick = 1; tick <= 8; tick++) {
            helper.runAfterDelay(
                    tick, () -> HitShare.during(player, 0.5, () -> hit(player, target, 4, false)));
        }
        helper.runAfterDelay(17, () -> near(helper, 20, target.getHealth(), "Too soon"));
        helper.runAfterDelay(
                19,
                () -> {
                    near(helper, 16, target.getHealth(), "Half of a swing of 8");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aSpectatorsEchoIsOver(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon("echo"));
        Mob target = mob(helper, 1);
        for (int tick = 1; tick <= 4; tick++) {
            helper.runAfterDelay(tick, () -> hit(player, target, 8, false));
        }
        helper.runAfterDelay(5, () -> player.setGameMode(GameType.SPECTATOR));
        helper.runAfterDelay(
                16,
                () -> {
                    near(helper, 20, target.getHealth(), "Struck by a spectator");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lightThrowsFiveBlocksOnFlatGround(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Mob target = mob(helper, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon("gathering_light"));
        target.setOnGround(true);
        hit(player, target, 5, false);
        Vec3 motion = target.getDeltaMovement();
        // Integrate vanilla drag on a level stone floor, without hitting the test's walls.
        double distance = 0;
        double height = 0;
        double horizontal = motion.horizontalDistance();
        double vertical = motion.y;
        for (int i = 0; i < 40; i++) {
            distance += horizontal;
            horizontal *= height == 0 ? 0.6 * 0.91 : 0.91;
            height = Math.max(0, height + vertical);
            vertical = (vertical - 0.08) * 0.98;
        }
        helper.assertTrue(Math.abs(distance - 5) < 0.05, "Throw " + distance);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 340)
    public void lateFireFeedsFromEitherHandButRestsForBoth(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        Mob boss = mob(helper, 1);
        boss.addTag("boss");
        Mob near = mob(helper, 3);
        Mob far = mob(helper, 4);
        helper.assertTrue(Effects.isBoss(boss), "Expected a boss");
        player.addTag(HEAVIES);
        player.setItemInHand(InteractionHand.OFF_HAND, weapon("late_fire"));
        hit(player, boss, 8, true);
        swap(player);
        hit(player, boss, 8, false);
        helper.runAfterDelay(1, () -> hit(player, boss, 8, true));
        // Of 100 damage in ten seconds, 50 feed it. The cap cuts 15 to 12.
        helper.runAfterDelay(2, () -> swap(player));
        for (int tick : List.of(10, 25, 40, 55, 70)) {
            helper.runAfterDelay(tick, () -> hit(player, boss, 10, false));
        }
        helper.runAfterDelay(81, () -> near(helper, 20, boss.getHealth(), "Before burst"));
        helper.runAfterDelay(
                82,
                () -> {
                    near(helper, 8, boss.getHealth(), "Cap");
                    near(helper, 0.12, (20 - boss.getHealth()) / 100.0, "One enemy");
                    near(helper, 14, near.getHealth(), "Half nearby");
                    near(helper, 20, far.getHealth(), "Outside radius");
                    player.setItemInHand(InteractionHand.MAIN_HAND, weapon("late_fire"));
                    hit(player, boss, 10, true);
                    hit(player, boss, 10, false);
                });
        helper.runAfterDelay(120, () -> hit(player, boss, 12, false));
        helper.runAfterDelay(
                200,
                () -> {
                    near(helper, 8, boss.getHealth(), "New weapon bypassed rest");
                    hit(player, boss, 10, true);
                });
        helper.runAfterDelay(
                201,
                () -> {
                    swap(player);
                    hit(player, boss, 10, true);
                    hit(player, near, 10, false);
                    hit(player, boss, 10, false);
                });
        helper.runAfterDelay(
                282,
                () -> {
                    near(helper, 5, boss.getHealth(), "30% after rest, excludes planting blow");
                    near(helper, 12.5, near.getHealth(), "Splash excludes hits on others");
                    done(helper, player);
                });
    }

    private static boolean awake(GameTestHelper helper, ItemStack stack) {
        GearEffect spell =
                LesserSpells.of(helper.getLevel().registryAccess(), stack, true).orElseThrow();
        return spell.data().isPresent() && spell.asleep().isEmpty();
    }

    private static ItemStack weapon(String spell) {
        ItemStack stack = new ItemStack(WeaponItems.SWORD);
        WeaponData data =
                new WeaponData(
                        0.5,
                        Optional.of(id("rare")),
                        Optional.of(id("iron")),
                        Optional.of(id("lapis")),
                        Optional.of(id("straight_blade")),
                        Optional.of(id("short_grip")),
                        List.of(),
                        List.of(),
                        Optional.empty(),
                        WeaponData.VERSION);
        stack.set(WeaponComponent.TYPE, WeaponComponent.of(data.withSpell(Optional.of(id(spell)))));
        return stack;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static Mob mob(GameTestHelper helper, int x) {
        Mob mob = helper.spawnWithNoFreeWill(EntityType.HUSK, x, 2, 1);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setPersistenceRequired();
        return mob;
    }

    // Combat exposes the striking weapon as the main hand for the duration of its hit.
    private static void swap(ServerPlayer player) {
        ItemStack first = player.getMainHandItem();
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getOffhandItem());
        player.setItemInHand(InteractionHand.OFF_HAND, first);
    }

    private static void hit(ServerPlayer player, Mob target, float damage, boolean heavy) {
        CombatSignals.HIT.invoker().onHit(player, target, damage, heavy, 1);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.getInventory().selected = 0;
        player.setPos(helper.absoluteVec(new Vec3(1.5, 2, 0.5)));
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private static void near(GameTestHelper helper, double expected, double actual, String what) {
        helper.assertTrue(
                Math.abs(expected - actual) < 1e-4,
                what + " expected " + expected + ", got " + actual);
    }
}
