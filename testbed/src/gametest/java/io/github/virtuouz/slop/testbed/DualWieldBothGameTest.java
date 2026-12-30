package io.github.virtuouz.slop.testbed;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.move.Run;
import io.github.virtuouz.slop.combat.impl.move.engine.Engine;
import io.github.virtuouz.slop.combat.impl.move.engine.Weapon;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.slf4j.LoggerFactory;

/** A weapon in each hand, with this repository's weapons, effects and gems. */
public final class DualWieldBothGameTest implements FabricGameTest {
    // Which gem saw a hit, and whether it was the weapon it sits in.
    private static final Map<UUID, List<String>> GEMS = new ConcurrentHashMap<>();

    /** A gem that only notes the hits it hears of. */
    private record Noting(ResourceLocation type) implements GemBehavior {
        @Override
        public List<Component> describe() {
            return List.of();
        }

        @Override
        public void hit(GemContext gem, LivingEntity target, float damage) {
            GEMS.computeIfAbsent(gem.owner().getUUID(), key -> new ArrayList<>())
                    .add(type.getPath());
        }
    }

    static {
        for (String name : new String[] {"main", "off"}) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("slop_testbed_test", name);
            GemBehaviors.register(id, MapCodec.unit(new Noting(id)));
        }
    }

    private static ItemStack slop(
            GameTestHelper helper, Item item, List<String> effects, List<String> gems) {
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                0.5,
                                Optional.of(weapons("epic")),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                effects.stream()
                                        .map(name -> new RolledEffect(weapons(name), 0.1))
                                        .toList(),
                                gems.stream().map(DualWieldBothGameTest::weapons).toList(),
                                Optional.empty(),
                                1)));
        Weapons.refresh(stack, helper.getLevel().registryAccess());
        return stack;
    }

    private static ResourceLocation weapons(String name) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", name);
    }

    private static ServerPlayer player(GameTestHelper helper, ItemStack main, ItemStack off) {
        ServerPlayer player = SwingEffectGameTest.player(helper, main);
        player.setItemSlot(EquipmentSlot.OFFHAND, off);
        return player;
    }

    private static Mob cow(GameTestHelper helper) {
        return cow(helper, new Vec3(3.5, 2, 3.5));
    }

    private static Mob cow(GameTestHelper helper, Vec3 at) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, at);
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        cow.setHealth(1000);
        return cow;
    }

    /** One whole light combo, and what it does over its time. */
    private static final class Combo {
        final ServerPlayer player;
        final Mob cow;
        int number;
        int wait = 2;
        boolean waitingForHit;
        double ticks;
        double length;
        boolean done;
        double perSecond;

        // A weapon alone that fights with moves: its first node, and when the phrase began.
        String first;
        double began;

        Combo(GameTestHelper helper, ItemStack main, ItemStack off) {
            player = player(helper, main, off);
            cow = cow(helper);
        }

        /** A sword alone, apart from all others: its blade hurts whatever it passes. */
        Combo(GameTestHelper helper, ItemStack main, Vec3 at) {
            player = SwingEffectGameTest.player(helper, main, at);
            cow = cow(helper, at.add(0, 0, 2));
        }

        /** Taps in every tick until the phrase begins again, and counts what it did until then. */
        private void cuts() {
            Run run = Engine.of(player).orElse(null);
            if (run != null && first == null) {
                first = run.node();
                began = run.start();
                number = run.action();
            } else if (run != null && run.action() != number && run.node().equals(first)) {
                done = true;
                perSecond = (1000 - cow.getHealth()) / ((run.start() - began) / 20);
                return;
            }
            Cuts.tap(player);
        }

        void tick(GameTestHelper helper) {
            if (done || --wait > 0) {
                return;
            }
            if (Weapon.of(player).isPresent()) {
                cuts();
                return;
            }
            Optional<DualWielding.Pair> pair = DualWielding.of(player);
            Moveset moveset =
                    pair.map(DualWielding.Pair::weapon)
                            .or(() ->
                                    Movesets.of(player.registryAccess(), player.getMainHandItem()))
                            .orElseThrow()
                            .moveset();
            if (waitingForHit) {
                helper.assertTrue(
                        Swings.hits(player, number, List.of(cow.getId())), "Hits refused");
                waitingForHit = false;
                wait = (int) Math.ceil(length) - wait(moveset) + 1;
                ticks += length;
                return;
            }
            if (number == moveset.light().size()) {
                done = true;
                perSecond = (1000 - cow.getHealth()) / (ticks / 20);
                return;
            }
            helper.assertTrue(Swings.attack(player, ++number, 0), "Swing refused");
            double speed =
                    pair.map(DualWielding.Pair::speed)
                            .orElseGet(() -> player.getAttributeValue(Attributes.ATTACK_SPEED));
            length = SwingTimer.length(moveset.light().get(number - 1), speed);
            wait = wait(moveset);
            waitingForHit = true;
        }

        private int wait(Moveset moveset) {
            Attack attack = moveset.light().get(number - 1);
            return Math.max(1, attack.hitTick(length));
        }
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 400)
    public void replacingOneGreatswordBeforeTheLastBlowEndsThePair(GameTestHelper helper) {
        Item item = WeaponItems.ULTRA_GREATSWORD;
        ItemStack light = slop(helper, item, List.of("featherweight"), List.of());
        ItemStack gem = slop(helper, item, List.of(), List.of("giants_grip"));
        ItemStack plain = slop(helper, item, List.of(), List.of());
        Combo combo = new Combo(helper, light, gem);
        ServerPlayer player = combo.player;
        helper.assertTrue(DualWielding.of(player).isPresent(), "No mixed pair");
        helper.onEachTick(() -> {
            if (combo.number != 5 || !combo.waitingForHit || combo.wait > 1) {
                combo.tick(helper);
                return;
            }
            float before = combo.cow.getHealth();
            helper.assertTrue(before < 1000, "No earlier contact");
            player.setItemSlot(EquipmentSlot.OFFHAND, plain);
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Plain offhand paired");
            helper.assertTrue(
                    !Swings.hits(player, 5, List.of(combo.cow.getId())), "Accepted stale finisher");
            helper.assertTrue(combo.cow.getHealth() == before, "Changed committed damage");
            helper.getLevel().getServer().getPlayerList().remove(player);
            helper.succeed();
        });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theDaggerMissesBesideItsLineWhileTheSwordHits(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack dagger = slop(helper, WeaponItems.DAGGER, List.of(), List.of());
        ServerPlayer player = player(helper, sword, dagger);
        Mob target = helper.spawnWithNoFreeWill(EntityType.HUSK, new Vec3(5.5, 2, 3.5));
        target.setNoAi(true);
        helper.runAfterDelay(2, () -> helper.assertTrue(Swings.attack(player, 1, 1), "No heavy"));
        helper.runAfterDelay(
                6,
                () -> {
                    helper.assertTrue(
                            Swings.hits(player, 1, List.of(target.getId())), "Heavy refused");
                    helper.assertTrue(sword.getDamageValue() == 1, "Sword arc missed");
                    helper.assertTrue(
                            dagger.getDamageValue() == 0, "Dagger borrowed the sword arc");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aRefusedOffhandLeavesTheWholeSwordGraph(GameTestHelper helper) {
        ItemStack plain = slop(helper, WeaponItems.ULTRA_GREATSWORD, List.of(), List.of());
        ServerPlayer player = player(helper, new ItemStack(Items.IRON_SWORD), plain);
        Weapon sword = Weapon.of(player).orElseThrow();
        helper.assertTrue(
                sword.pair().isEmpty() && sword.moves().heavy().isPresent(),
                "Lost solo sword moves");
        player.setItemSlot(
                EquipmentSlot.OFFHAND,
                slop(helper, WeaponItems.ULTRA_GREATSWORD, List.of("featherweight"), List.of()));
        helper.assertTrue(
                DualWielding.of(player).isPresent() && Weapon.of(player).isEmpty(),
                "Solo graph hid the pair");
        player.setItemSlot(EquipmentSlot.OFFHAND, plain);
        helper.assertTrue(
                Weapon.of(player).orElseThrow().equals(sword), "Solo graph did not return");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    private record Loadout(String name, ItemStack main, ItemStack off, boolean equal) {}

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 600)
    public void aPairDoesAboutASeventhMoreThanItsWeapons(GameTestHelper helper) {
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        ItemStack dagger = slop(helper, WeaponItems.DAGGER, List.of(), List.of());
        ItemStack axe = new ItemStack(Items.IRON_AXE);
        ItemStack strong = new ItemStack(Items.NETHERITE_SWORD);
        ItemStack weak = new ItemStack(Items.WOODEN_SWORD);
        List<Loadout> loadouts =
                List.of(
                        new Loadout("sword+sword", sword, sword, true),
                        new Loadout("dagger+dagger", dagger, dagger, true),
                        new Loadout("sword+dagger", sword, dagger, false),
                        new Loadout("axe+axe", axe, axe, true),
                        new Loadout("netherite+wooden", strong, weak, false),
                        new Loadout("wooden+netherite", weak, strong, false),
                        new Loadout("netherite+netherite", strong, strong, true));
        // Each kind of sword alone once, at a place of its own.
        Map<Item, Combo> alone = new HashMap<>();
        List<Vec3> places =
                List.of(new Vec3(0.5, 2, 4.5), new Vec3(6.5, 2, 4.5), new Vec3(3.5, 2, 5.5));
        Function<ItemStack, Combo> single =
                stack ->
                        stack.is(ItemTags.SWORDS)
                                ? alone.computeIfAbsent(
                                        stack.getItem(),
                                        item ->
                                                new Combo(
                                                        helper,
                                                        stack.copy(),
                                                        places.get(alone.size())))
                                : new Combo(helper, stack.copy(), ItemStack.EMPTY);
        List<Combo[]> runs =
                loadouts.stream()
                        .map(loadout ->
                                new Combo[] {
                                    single.apply(loadout.main()),
                                    single.apply(loadout.off()),
                                    new Combo(helper, loadout.main().copy(), loadout.off().copy())
                                })
                        .toList();
        Set<Combo> all = Collections.newSetFromMap(new IdentityHashMap<>());
        runs.forEach(run -> all.addAll(List.of(run)));
        helper.onEachTick(() -> all.forEach(combo -> combo.tick(helper)));
        helper.succeedWhen(() -> {
            helper.assertTrue(
                    runs.stream().allMatch(run -> run[0].done && run[1].done && run[2].done),
                    "Still swinging");
            double best = 0;
            double strongest = 0;
            for (int i = 0; i < loadouts.size(); i++) {
                Loadout loadout = loadouts.get(i);
                Combo[] run = runs.get(i);
                double ratio = run[2].perSecond / run[0].perSecond;
                LoggerFactory.getLogger("dual")
                        .info(
                                String.format(
                                        Locale.ROOT,
                                        "%s: main alone %.2f, off alone %.2f, pair %.2f a second (%.3f)",
                                        loadout.name(),
                                        run[0].perSecond,
                                        run[1].perSecond,
                                        run[2].perSecond,
                                        ratio));
                double better = Math.max(run[0].perSecond, run[1].perSecond);
                if (loadout.equal()) {
                    helper.assertTrue(ratio > 1.13 && ratio < 1.17, loadout.name() + ": " + ratio);
                }
                helper.assertTrue(
                        run[2].perSecond < better * 1.17, loadout.name() + " beats its best");
                if (loadout.name().equals("netherite+netherite")) {
                    strongest = run[2].perSecond;
                } else if (loadout.name().contains("wooden")) {
                    best = Math.max(best, run[2].perSecond);
                }
            }
            helper.assertTrue(best < strongest, "A weak weapon helps a strong one too much");
            all.forEach(
                    combo -> helper.getLevel().getServer().getPlayerList().remove(combo.player));
        });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void effectsAndGemsAreTheStrikingWeapons(GameTestHelper helper) {
        ItemStack main = slop(helper, WeaponItems.SWORD, List.of(), List.of("testbed_main"));
        ItemStack off =
                slop(helper, WeaponItems.SWORD, List.of("bleeding"), List.of("testbed_off"));
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        List<String> acted =
                SwingEffectGameTest.ACTED.computeIfAbsent(
                        player.getUUID(), key -> new ArrayList<>());
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < 2; i++) {
            int number = i + 1;
            helper.runAfterDelay(
                    1 + i * 17,
                    () -> helper.assertTrue(Swings.attack(player, number, 0), "Refused"));
            helper.runAfterDelay(
                    3 + i * 17,
                    () -> {
                        Swings.hits(player, number, List.of(cow.getId()));
                        seen.add(GEMS.getOrDefault(player.getUUID(), List.of()) + " " + acted);
                    });
        }
        helper.runAfterDelay(
                25,
                () -> {
                    helper.assertTrue(
                            seen.equals(List.of("[main] []", "[main, off] [bleeding]")),
                            "Saw " + seen);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOffWeaponsGemsWorkInAPairWithATwoHandedOne(GameTestHelper helper) {
        ServerPlayer player =
                player(
                        helper,
                        slop(helper, WeaponItems.HAMMER, List.of(), List.of("testbed_main")),
                        slop(helper, WeaponItems.SWORD, List.of(), List.of("testbed_off")));
        helper.assertTrue(GemBehaviors.active(player).size() == 1, "Awake without a pair");
        player.getAttribute(DualWielding.grip()).setBaseValue(1);
        helper.assertTrue(GemBehaviors.active(player).size() == 2, "Asleep in a pair");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }
}
