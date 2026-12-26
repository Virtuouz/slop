package io.github.virtuouz.slop.weapons.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.combat.Stagger;
import io.github.virtuouz.slop.core.api.combat.StaggerTarget;
import io.github.virtuouz.slop.core.api.combat.WeakStates;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.RolledEffect;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.score.ScoreRange;
import io.github.virtuouz.slop.core.api.loot.LootRequest;
import io.github.virtuouz.slop.weapons.impl.WeaponComponent;
import io.github.virtuouz.slop.weapons.impl.WeaponData;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.WeaponRoller;
import io.github.virtuouz.slop.weapons.impl.Weapons;
import io.github.virtuouz.slop.weapons.impl.data.WeaponRegistries;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameType;

public final class EffectGameTest implements FabricGameTest {
    private static final double CLOSE = 1e-4;
    private static final double SHARE = 0.1;
    // Of a weapon with a score of 0.5.
    private static final double BUDGET = 12.8;

    /** Every effect that acted, by whose it was. */
    private static final Map<ServerPlayer, List<ResourceLocation>> ACTED =
            new ConcurrentHashMap<>();

    private static final Set<ResourceLocation> REFUSED = ConcurrentHashMap.newKeySet();

    static {
        Effects.BEFORE.register((EffectContext context) -> {
            ACTED.computeIfAbsent(context.owner(), key -> new ArrayList<>()).add(context.effect());
            return !context.owner().getTags().contains("refuse");
        });
        WeakStates.register(test("exposed"), entity -> entity.getTags().contains("exposed"));
        Stagger.register(test("boss"), mob -> mob.getTags().contains("boss") ? new Bar() : null);
    }

    private static final class Bar implements StaggerTarget {
        @Override
        public double capacity(Mob mob) {
            return 100;
        }

        @Override
        public void onFull(Mob mob) {}
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bleedingHurtsOverThreeSeconds(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "bleeding"));
        Mob husk = mob(helper, EntityType.HUSK);
        Mob skeleton = mob(helper, EntityType.WITHER_SKELETON);
        // Its damage is paid for.
        near(helper, BUDGET * 0.9 / 1.6, damage(player.getMainHandItem()), "Weapon damage");
        hit(player, husk);
        hit(player, skeleton);
        near(helper, 20, husk.getHealth(), "Not at once");
        helper.runAfterDelay(
                70,
                () -> {
                    // Damage per hit, whatever the armor.
                    near(helper, 20 - BUDGET * SHARE / 1.6, husk.getHealth(), "Bled");
                    near(helper, 20, skeleton.getHealth(), "A skeleton has no blood");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void bleedingStacksUpToSix(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "bleeding"));
        Mob husk = mob(helper, EntityType.HUSK);
        for (int i = 0; i < 9; i++) {
            hit(player, husk);
        }
        helper.runAfterDelay(
                70,
                () -> {
                    near(helper, 20 - 6 * BUDGET * SHARE / 1.6, husk.getHealth(), "Six stacks");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void graveChillSlowsButNeverStops(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "grave_chill"));
        Mob husk = mob(helper, EntityType.HUSK);
        Mob boss = mob(helper, EntityType.HUSK);
        boss.addTag("boss");
        Mob villager = mob(helper, EntityType.VILLAGER);
        double speed = husk.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double villagers = villager.getAttributeValue(Attributes.MOVEMENT_SPEED);
        // One hit in five.
        for (int i = 0; i < 100; i++) {
            hit(player, husk);
            hit(player, boss);
            hit(player, villager);
        }
        double slowed = speed * (1 - BUDGET * SHARE / 3);
        near(helper, slowed, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Slowed");
        near(
                helper,
                villagers,
                villager.getAttributeValue(Attributes.MOVEMENT_SPEED),
                "A villager isn't");
        helper.runAfterDelay(
                40,
                () -> {
                    near(
                            helper,
                            slowed,
                            husk.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            "Still");
                    near(
                            helper,
                            speed,
                            boss.getAttributeValue(Attributes.MOVEMENT_SPEED),
                            "Boss, half");
                });
        helper.runAfterDelay(
                70,
                () -> {
                    near(helper, speed, husk.getAttributeValue(Attributes.MOVEMENT_SPEED), "Over");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void opportunistHitsTheWeakHarder(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "opportunist"));
        double bonus = BUDGET * SHARE / (1.6 * 0.35);
        Mob healthy = mob(helper, EntityType.HUSK);
        Mob low = mob(helper, EntityType.HUSK);
        low.setHealth(5.5F);
        Mob exposed = mob(helper, EntityType.HUSK);
        exposed.addTag("exposed");
        // A weapon's hit has just landed: the bonus gets through and leaves protection as it was.
        low.invulnerableTime = 20;
        hit(player, healthy);
        hit(player, low);
        hit(player, exposed);
        near(helper, 20, healthy.getHealth(), "Nothing on a healthy enemy");
        near(helper, 5.5 - bonus, low.getHealth(), "Below 30%");
        near(helper, 20 - bonus, exposed.getHealth(), "Weak state");
        helper.assertTrue(low.invulnerableTime == 20, "Protection " + low.invulnerableTime);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void statBoostsLastWhileTheWeaponIsHeld(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "vitality", "swiftness"));
        double speed = 0.1;
        near(helper, 20 + BUDGET * SHARE / 0.35, player.getMaxHealth(), "Vitality");
        near(
                helper,
                speed * (1 + BUDGET * SHARE / 14),
                player.getAttributeValue(Attributes.MOVEMENT_SPEED),
                "Swiftness");

        ItemStack broken = player.getMainHandItem();
        broken.setDamageValue(broken.getMaxDamage());
        Weapons.refresh(broken, player.registryAccess());
        player.doTick();
        player.doTick();
        near(helper, 20, player.getMaxHealth(), "A broken weapon gives nothing");
        near(helper, speed, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "Broken");

        hold(player, weapon(WeaponItems.DAGGER, "vitality", "swiftness"));
        helper.assertTrue(player.getMaxHealth() > 20, "Held again");
        hold(player, ItemStack.EMPTY);
        near(helper, 20, player.getMaxHealth(), "Empty hand");
        near(helper, speed, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "Empty hand");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swiftnessIsAtMostATenth(GameTestHelper helper) {
        ItemStack sword = weapon(WeaponItems.SWORD, 1, 0.3, "swiftness");
        ServerPlayer player = player(helper, sword);
        near(helper, 0.11, player.getAttributeValue(Attributes.MOVEMENT_SPEED), "At most 10%");
        // What the maximum leaves over stays with the damage: 0.1 costs 1.4 points.
        near(helper, (20.8 - 1.4) / 1.6, damage(sword), "Damage");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void changingHandsNeitherHealsNorHurts(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "vitality"));
        float most = player.getMaxHealth();
        player.setHealth(most);
        helper.runAfterDelay(
                2,
                () -> {
                    hold(player, ItemStack.EMPTY);
                    near(helper, 20, player.getHealth(), "Vanilla cuts it");
                });
        helper.runAfterDelay(4, () -> hold(player, weapon(WeaponItems.SWORD, "vitality")));
        helper.runAfterDelay(
                6,
                () -> {
                    near(helper, most, player.getHealth(), "Given back");
                    player.setHealth(10);
                });
        helper.runAfterDelay(8, () -> hold(player, ItemStack.EMPTY));
        helper.runAfterDelay(10, () -> hold(player, weapon(WeaponItems.SWORD, "vitality")));
        helper.runAfterDelay(
                12,
                () -> {
                    near(helper, 10, player.getHealth(), "Nothing healed");
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void lastBreathHealsOnAKill(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "last_breath"));
        Mob husk = mob(helper, EntityType.HUSK);
        charge(player);
        // Charging lets a fed player heal.
        player.setHealth(5);
        player.attack(husk);
        near(helper, 5, player.getHealth(), "A hit alone heals nothing");
        husk.setHealth(1);
        husk.invulnerableTime = 0;
        charge(player);
        player.setHealth(5);
        player.attack(husk);
        helper.assertTrue(husk.isDeadOrDying(), "Still alive");
        near(helper, 5 + BUDGET * SHARE / 0.4, player.getHealth(), "Healed");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void extraDamageThatFinishesAnEnemyIsAKill(GameTestHelper helper) {
        ServerPlayer player =
                player(helper, weapon(WeaponItems.SWORD, "opportunist", "last_breath"));
        player.setHealth(5);
        Mob husk = mob(helper, EntityType.HUSK);
        husk.setHealth(1);
        hit(player, husk);
        helper.assertTrue(husk.isDeadOrDying(), "The bonus damage should kill");
        near(helper, 5 + BUDGET * SHARE / 0.4, player.getHealth(), "Healed once");
        helper.assertTrue(
                ACTED.get(player).equals(List.of(id("opportunist"), id("last_breath"))),
                "Acted " + ACTED.get(player));
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void effectDamageSetsOffNoEffect(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "bleeding", "last_breath"));
        Mob pig = mob(helper, EntityType.PIG);
        hit(player, pig);
        pig.setHealth(0.1F);
        player.setHealth(5);
        helper.runAfterDelay(
                20,
                () -> {
                    helper.assertTrue(pig.isDeadOrDying(), "The bleeding should kill");
                    helper.assertTrue(
                            ACTED.get(player).equals(List.of(id("bleeding"))),
                            "Acted " + ACTED.get(player));
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyFullSwingsCountWithoutTheEngine(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.DAGGER, "bleeding"));
        Mob husk = mob(helper, EntityType.HUSK);
        charge(player);
        player.attack(husk);
        for (int i = 0; i < 5; i++) {
            husk.invulnerableTime = 0;
            player.attack(husk);
        }
        helper.assertTrue(ACTED.get(player).size() == 1, "Acted " + ACTED.get(player));
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void swappingCopiesKeepsTheCount(GameTestHelper helper) {
        ItemStack first = weapon(WeaponItems.SWORD, "slop_weapons_test:third");
        ItemStack second = first.copy();
        ServerPlayer player = player(helper, first);
        Mob husk = mob(helper, EntityType.HUSK);
        hit(player, husk);
        hold(player, second);
        hit(player, husk);
        near(helper, 20, husk.getHealth(), "Not yet");
        hold(player, first);
        hit(player, husk);
        near(helper, 15, husk.getHealth(), "The third hit");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void otherTriggersAndCooldowns(GameTestHelper helper) {
        ServerPlayer player =
                player(helper, weapon(WeaponItems.SWORD, "slop_weapons_test:exposed"));
        ServerPlayer holder = player(helper, weapon(WeaponItems.SWORD, "slop_weapons_test:held"));
        Mob husk = mob(helper, EntityType.HUSK);
        player.teleportTo(husk.getX(), husk.getY(), husk.getZ());
        player.setHealth(5);
        holder.setHealth(5);
        WeakStates.STARTED.invoker().onChange(husk);
        WeakStates.STARTED.invoker().onChange(husk);
        near(helper, 6, player.getHealth(), "Once, then it rests");
        helper.runAfterDelay(
                45,
                () -> {
                    helper.assertTrue(holder.getHealth() >= 7, "While held " + holder.getHealth());
                    helper.getLevel().getServer().getPlayerList().remove(holder);
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModCanStopAnEffect(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "opportunist"));
        player.addTag("refuse");
        Mob husk = mob(helper, EntityType.HUSK);
        husk.setHealth(5);
        hit(player, husk);
        near(helper, 5, husk.getHealth(), "Refused");
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void effectsSpareVillagersPetsAndPlayersWithoutPvp(GameTestHelper helper) {
        ServerPlayer player = player(helper, weapon(WeaponItems.SWORD, "bleeding"));
        ServerPlayer friend = player(helper, ItemStack.EMPTY);
        Mob villager = mob(helper, EntityType.VILLAGER);
        var wolf = helper.spawnWithNoFreeWill(EntityType.WOLF, 1, 2, 1);
        wolf.tame(player);
        float wolfs = wolf.getHealth();
        var server = helper.getLevel().getServer();
        boolean pvp = server.isPvpAllowed();
        server.setPvpAllowed(false);
        helper.assertFalse(Effects.mayHarm(player, friend), "PvP is off");
        Effects.damage(player, friend, 5);
        server.setPvpAllowed(pvp);
        hit(player, villager);
        hit(player, wolf);
        helper.runAfterDelay(
                70,
                () -> {
                    near(helper, 20, villager.getHealth(), "Villager");
                    near(helper, wolfs, wolf.getHealth(), "Pet");
                    near(helper, 20, friend.getHealth(), "Friend");
                    helper.getLevel().getServer().getPlayerList().remove(friend);
                    done(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void effectsThatCantActAreNotRolled(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        RandomSource random = RandomSource.create(73);
        var request =
                new LootRequest(
                        new ScoreRange(130, 165),
                        Optional.of(test("bare")),
                        Optional.empty(),
                        Optional.empty());
        Set<ResourceLocation> rolled =
                java.util.stream.IntStream.range(0, 500)
                        .mapToObj(i -> WeaponRoller.roll(request, registries, random).orElseThrow())
                        .flatMap(stack -> Weapons.data(stack).effects().stream())
                        .map(RolledEffect::id)
                        .collect(Collectors.toSet());
        helper.assertTrue(rolled.equals(Set.of(test("here"), test("third"))), "Rolled " + rolled);
        // The mod's own effects all come up on its own weapons.
        Set<String> own =
                java.util.stream.IntStream.range(0, 500)
                        .mapToObj(i ->
                                WeaponRoller.roll(
                                                new LootRequest(
                                                        new ScoreRange(130, 165),
                                                        Optional.empty(),
                                                        Optional.empty(),
                                                        Optional.empty()),
                                                registries,
                                                random)
                                        .orElseThrow())
                        .flatMap(stack -> Weapons.data(stack).effects().stream())
                        .map(effect -> effect.id().getPath())
                        .collect(Collectors.toSet());
        helper.assertTrue(own.size() == 6, "Rolled " + own);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void sleepingEffectsDoNoHarm(GameTestHelper helper) {
        ItemStack sword =
                weapon(
                        WeaponItems.SWORD,
                        "slop_weapons_test:needs_engine",
                        "slop_weapons_test:heavy",
                        "gone");
        ServerPlayer player = player(helper, sword);
        near(helper, BUDGET / 1.6, damage(sword), "They take no share");
        player.setHealth(5);
        Mob husk = mob(helper, EntityType.HUSK);
        hit(player, husk);
        CombatSignals.HIT.invoker().onHit(player, husk, 1, true, 0);
        near(helper, 5, player.getHealth(), "They do nothing");
        String lines =
                sword.getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        helper.assertTrue(lines.contains("tooltip.slop_weapons.asleep.needs"), lines);
        done(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theTooltipSaysWhatAnEffectDoes(GameTestHelper helper) {
        String lines =
                weapon(
                                WeaponItems.SWORD,
                                "bleeding",
                                "grave_chill",
                                "opportunist",
                                "vitality",
                                "swiftness",
                                "last_breath")
                        .getTooltipLines(
                                Item.TooltipContext.of(helper.getLevel()), null, TooltipFlag.NORMAL)
                        .toString();
        for (String part :
                List.of(
                        "effect.slop_weapons.bleeding",
                        "action.slop_weapons.damage_over_time",
                        "action.slop_weapons.slow",
                        "tooltip.slop_weapons.chance",
                        "condition.slop_weapons.target_health_below",
                        "tooltip.slop_weapons.boost",
                        "tooltip.slop_weapons.boost.percent",
                        "action.slop_weapons.heal")) {
            helper.assertTrue(lines.contains(part), part + " is missing: " + lines);
        }
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void effectFilesAreCheckedAndReachThePlayer(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        // What the server sends to a joining player is what it read.
        registries
                .lookupOrThrow(WeaponRegistries.EFFECTS)
                .listElements()
                .forEach(holder -> {
                    EffectData effect = holder.value().value().orElseThrow();
                    var sent = EffectData.CODEC.encodeStart(JsonOps.INSTANCE, effect).getOrThrow();
                    EffectData read = EffectData.CODEC.parse(JsonOps.INSTANCE, sent).getOrThrow();
                    var again = EffectData.CODEC.encodeStart(JsonOps.INSTANCE, read).getOrThrow();
                    helper.assertTrue(again.equals(sent), holder.key().location() + ": " + sent);
                });

        String good =
                "{'trigger':'slop_weapons:hit','actions':[{'type':'slop_weapons:heal',"
                        + "'amount':1}],'price':{'type':'per_unit','points':1},'share':[0.1,0.2]}";
        helper.assertTrue(problem(good).isEmpty(), problem(good));
        Map<String, String> broken =
                Map.of(
                        good.replace("slop_weapons:hit", "slop_weapons:hti"), "trigger",
                        good.replace("'amount':1", "'amonut':1"), "amonut",
                        good.replace("'amount':1", "'amount':'$power'"), "amount",
                        good.replace("[0.1,0.2]", "[0.3,0.2]"), "share",
                        good.replace("'share'", "'shares':1,'share'"), "shares",
                        good.replace("per_unit", "per_unti"), "price",
                        good.replace("'trigger':'slop_weapons:hit',", ""), "trigger");
        broken.forEach((json, field) ->
                helper.assertTrue(
                        problem(json).contains(field), field + ": " + problem(json) + json));
        helper.succeed();
    }

    private static String problem(String json) {
        return EffectData.CODEC
                .parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')))
                .error()
                .map(error -> error.message())
                .orElse("");
    }

    @SuppressWarnings("removal")
    private static ServerPlayer player(GameTestHelper helper, ItemStack held) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().selected = 0;
        hold(player, held);
        return player;
    }

    private static void done(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    /** Puts it in the main hand and lets vanilla apply what it gives. */
    private static void hold(ServerPlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        // The first writes a new weapon's numbers, the second applies them.
        player.doTick();
        player.doTick();
    }

    private static void charge(ServerPlayer player) {
        for (int i = 0; i < 40; i++) {
            player.doTick();
        }
    }

    private static Mob mob(GameTestHelper helper, EntityType<? extends Mob> type) {
        return helper.spawnWithNoFreeWill(type, 1, 2, 1);
    }

    /** As the combat engine reports a light hit. */
    private static void hit(ServerPlayer player, Mob target) {
        CombatSignals.HIT.invoker().onHit(player, target, 1, false, 0);
    }

    private static ItemStack weapon(Item item, String... effects) {
        return weapon(item, 0.5, SHARE, effects);
    }

    private static ItemStack weapon(Item item, double score, double share, String... effects) {
        List<RolledEffect> rolled = new ArrayList<>();
        for (String effect : effects) {
            rolled.add(
                    new RolledEffect(
                            effect.contains(":") ? ResourceLocation.parse(effect) : id(effect),
                            share));
        }
        ItemStack stack = new ItemStack(item);
        stack.set(
                WeaponComponent.TYPE,
                WeaponComponent.of(
                        new WeaponData(
                                score,
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                Optional.empty(),
                                rolled,
                                List.of(),
                                Optional.empty(),
                                1)));
        return stack;
    }

    private static double damage(ItemStack stack) {
        return 1
                + stack
                        .getOrDefault(
                                DataComponents.ATTRIBUTE_MODIFIERS,
                                net.minecraft.world.item.component.ItemAttributeModifiers.EMPTY)
                        .modifiers()
                        .stream()
                        .filter(entry -> entry.attribute().equals(Attributes.ATTACK_DAMAGE))
                        .mapToDouble(entry -> entry.modifier().amount())
                        .sum();
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons", path);
    }

    private static ResourceLocation test(String path) {
        return ResourceLocation.fromNamespaceAndPath("slop_weapons_test", path);
    }

    private static void near(GameTestHelper helper, double want, double got, String what) {
        helper.assertTrue(
                Math.abs(want - got) < CLOSE, what + ": expected " + want + ", got " + got);
    }
}
