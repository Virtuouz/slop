package io.github.virtuouz.slop.testbed;

import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.combat.api.Attack;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Moveset;
import io.github.virtuouz.slop.combat.api.Movesets;
import io.github.virtuouz.slop.combat.impl.SwingTimer;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehavior;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.core.api.gear.gem.GemContext;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, new Vec3(3.5, 2, 3.5));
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

        Combo(GameTestHelper helper, ItemStack main, ItemStack off) {
            player = player(helper, main, off);
            cow = cow(helper);
        }

        void tick(GameTestHelper helper) {
            if (done || --wait > 0) {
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
        List<Combo[]> runs =
                loadouts.stream()
                        .map(loadout ->
                                new Combo[] {
                                    new Combo(helper, loadout.main().copy(), ItemStack.EMPTY),
                                    new Combo(helper, loadout.off().copy(), ItemStack.EMPTY),
                                    new Combo(helper, loadout.main().copy(), loadout.off().copy())
                                })
                        .toList();
        helper.onEachTick(() -> {
            runs.forEach(run -> {
                for (Combo combo : run) {
                    combo.tick(helper);
                }
            });
        });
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
            runs.forEach(run -> {
                for (Combo combo : run) {
                    helper.getLevel().getServer().getPlayerList().remove(combo.player);
                }
            });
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
