package io.github.virtuouz.slop.combat.test;

import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.combat.api.DualWielding;
import io.github.virtuouz.slop.combat.api.Hand;
import io.github.virtuouz.slop.combat.impl.Blocks;
import io.github.virtuouz.slop.combat.impl.Swings;
import io.github.virtuouz.slop.combat.impl.data.DualEntry;
import io.github.virtuouz.slop.combat.impl.dual.Overrides;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

/** A weapon in each hand, as the server handles it. Players stand at z 1.5 and look south. */
public final class DualWieldGameTest implements FabricGameTest {
    private static final Vec3 PLAYER = new Vec3(3.5, 2, 1.5);
    private static final Vec3 NEAR = new Vec3(3.5, 2, 3.5);
    // A sword pair's swing is 12.5 ticks long and hits in its second.
    private static final int HIT = 2;
    private static final int HEAVY_HIT = 4;

    // What happens within a hit, by the one hit.
    private static final Map<LivingEntity, BiConsumer<ServerPlayer, LivingEntity>> WITHIN =
            new HashMap<>();
    private static final Map<UUID, List<ItemStack>> AT_LEAVING = new HashMap<>();

    // What happens before an attack.
    private static final Map<Entity, Consumer<Player>> BEFORE = new HashMap<>();

    static {
        AttackEntityCallback.EVENT.register((player, level, hand, target, result) -> {
            var before = BEFORE.get(target);
            if (before != null) {
                before.accept(player);
            }
            return InteractionResult.PASS;
        });
        CombatSignals.HIT.register((attacker, target, damage, heavy, swing) -> {
            var within = WITHIN.get(target);
            if (within != null) {
                within.accept((ServerPlayer) (Object) attacker, target);
            }
        });
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, level) -> {
            if (entity instanceof ServerPlayer player) {
                AT_LEAVING.put(
                        player.getUUID(),
                        List.of(player.getMainHandItem(), player.getOffhandItem()));
            }
        });
    }

    private static ServerPlayer player(GameTestHelper helper, ItemStack main, ItemStack off) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(
                        new GameProfile(UUID.randomUUID(), "dual-test"), false);
        ServerPlayer player =
                new ServerPlayer(
                        level.getServer(), level, cookie.gameProfile(), cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        Vec3 spot = helper.absoluteVec(PLAYER);
        player.teleportTo(level, spot.x, spot.y, spot.z, 0, 0);
        player.setItemSlot(EquipmentSlot.MAINHAND, main);
        player.setItemSlot(EquipmentSlot.OFFHAND, off);
        player.setOnGround(true);
        return player;
    }

    private static Mob cow(GameTestHelper helper) {
        Mob cow = helper.spawnWithNoFreeWill(EntityType.COW, NEAR);
        cow.setNoAi(true);
        cow.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000);
        cow.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        cow.setHealth(1000);
        return cow;
    }

    private static ItemStack of(net.minecraft.world.item.Item item) {
        return new ItemStack(item);
    }

    private static void end(GameTestHelper helper, ServerPlayer player) {
        if (player.server.getPlayerList().getPlayer(player.getUUID()) == player) {
            player.server.getPlayerList().remove(player);
        }
        helper.succeed();
    }

    /**
     * Swings {@code kinds} one after another at the target, and looks after each.
     *
     * @param after given the swing's number, from 1
     */
    private static void swings(
            GameTestHelper helper,
            ServerPlayer player,
            Mob target,
            int[] kinds,
            java.util.function.IntConsumer after,
            Runnable then) {
        for (int i = 0; i < kinds.length; i++) {
            int number = i + 1;
            int kind = kinds[i];
            // Longer than any of these swings, and short of the combo's end.
            int start = 1 + i * 17;
            helper.runAfterDelay(
                    start,
                    () ->
                            helper.assertTrue(
                                    Swings.attack(player, number, kind),
                                    "Swing " + number + " refused"));
            helper.runAfterDelay(
                    start + (kind == 0 ? HIT : HEAVY_HIT),
                    () ->
                            helper.assertTrue(
                                    Swings.hits(player, number, List.of(target.getId())),
                                    "Hits " + number + " refused"));
            helper.runAfterDelay(start + 8, () -> after.accept(number));
        }
        helper.runAfterDelay(kinds.length * 17 + 2, then);
    }

    private static Map<ResourceLocation, AttributeModifier> modifiers(ServerPlayer player) {
        Map<ResourceLocation, AttributeModifier> all = new HashMap<>();
        for (var attribute :
                List.of(Attributes.ATTACK_DAMAGE, Attributes.ATTACK_SPEED, Attributes.LUCK)) {
            AttributeInstance instance = player.getAttribute(attribute);
            instance.getModifiers().forEach(m -> all.put(m.id(), m));
        }
        return all;
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 200)
    public void theHandsTakeTurnsAndEachWearsItsOwnWeapon(GameTestHelper helper) {
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.DIAMOND_SWORD);
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        List<String> worn = new ArrayList<>();
        swings(
                helper,
                player,
                cow,
                new int[] {0, 0, 0, 0, 0, 1},
                number -> worn.add(main.getDamageValue() + "/" + off.getDamageValue()),
                () -> {
                    helper.assertTrue(
                            worn.equals(List.of("1/0", "1/1", "2/1", "2/2", "3/3", "4/4")),
                            "Wear: " + worn);
                    helper.assertTrue(
                            player.getMainHandItem() == main && player.getOffhandItem() == off,
                            "The weapons changed places");
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void theOffHandHitsWithItsOwnEnchantmentsAndAttributes(GameTestHelper helper) {
        var enchantments = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.DIAMOND_SWORD);
        off.enchant(enchantments.getOrThrow(Enchantments.FIRE_ASPECT), 1);
        off.enchant(enchantments.getOrThrow(Enchantments.SHARPNESS), 5);
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        List<Float> lost = new ArrayList<>();
        List<Boolean> burning = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        // Whatever a screen is told within the hit.
        AbstractContainerMenu menu = player.inventoryMenu;
        menu.addSlotListener(
                new ContainerListener() {
                    @Override
                    public void slotChanged(AbstractContainerMenu of, int slot, ItemStack stack) {
                        if (stack.isEnchanted() && slot != 45) {
                            seen.add("slot " + slot);
                        }
                    }

                    @Override
                    public void dataChanged(AbstractContainerMenu of, int slot, int value) {}
                });
        WITHIN.put(cow, (attacker, target) -> attacker.inventoryMenu.broadcastChanges());
        Map<ResourceLocation, AttributeModifier> before = new HashMap<>();
        helper.runAfterDelay(1, () -> before.putAll(modifiers(player)));
        swings(
                helper,
                player,
                cow,
                new int[] {0, 0},
                number -> {
                    lost.add(1000 - cow.getHealth());
                    burning.add(cow.getRemainingFireTicks() > 0);
                },
                () -> {
                    float first = lost.get(0);
                    float second = lost.get(1) - first;
                    helper.assertTrue(burning.equals(List.of(false, true)), "Burning: " + burning);
                    helper.assertTrue(second > first + 2, "Lost " + first + " then " + second);
                    helper.assertTrue(seen.isEmpty(), "A screen saw the swap: " + seen);
                    helper.assertTrue(
                            modifiers(player).values().stream()
                                    .noneMatch(m ->
                                            m.id().getNamespace().equals("minecraft")
                                                    && !before.isEmpty()
                                                    && before.containsKey(m.id())
                                                    && !before.get(m.id()).equals(m)),
                            "Modifiers changed: " + modifiers(player));
                    WITHIN.remove(cow);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aWeaponThatBreaksInTheOffHandLeavesThatHand(GameTestHelper helper) {
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.DIAMOND_SWORD);
        off.setDamageValue(off.getMaxDamage() - 1);
        ServerPlayer player = player(helper, main, off);
        swings(
                helper,
                player,
                cow(helper),
                new int[] {0, 0},
                number -> {},
                () -> {
                    helper.assertTrue(player.getOffhandItem().isEmpty(), "The broken one stayed");
                    helper.assertTrue(player.getMainHandItem() == main, "The other one left");
                    helper.assertTrue(main.getDamageValue() == 1, "Wear " + main.getDamageValue());
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void anErrorOrAnAttackWithinTheHitLeavesTheHandsRight(GameTestHelper helper) {
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.IRON_SWORD);
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        Mob other = cow(helper);
        List<ItemStack> held = new ArrayList<>();
        // A nested attack first, then an error that nothing on the way catches.
        BEFORE.put(
                cow,
                attacker -> {
                    if (attacker.getMainHandItem() == off) {
                        attacker.attack(other);
                        held.add(attacker.getMainHandItem());
                        held.add(attacker.getOffhandItem());
                        throw new IllegalStateException("as a broken mod would");
                    }
                });
        helper.runAfterDelay(1, () -> helper.assertTrue(Swings.attack(player, 1, 0), "Refused"));
        helper.runAfterDelay(1 + HIT, () -> Swings.hits(player, 1, List.of(cow.getId())));
        helper.runAfterDelay(20, () -> helper.assertTrue(Swings.attack(player, 2, 0), "Refused"));
        helper.runAfterDelay(
                20 + HIT,
                () -> {
                    boolean thrown = false;
                    try {
                        Swings.hits(player, 2, List.of(cow.getId()));
                    } catch (IllegalStateException expected) {
                        thrown = true;
                    }
                    helper.assertTrue(thrown, "No hit of the off hand");
                    helper.assertTrue(
                            held.equals(List.of(off, main)), "Within, after a nested attack");
                    helper.assertTrue(
                            player.getMainHandItem() == main && player.getOffhandItem() == off,
                            "The hands stayed swapped");
                    helper.assertTrue(Swings.blow(player) == null, "The hit stayed");
                    BEFORE.remove(cow);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void dyingWithinTheOffHandsHitDropsEachWeaponOnce(GameTestHelper helper) {
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.IRON_SWORD);
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        List<ItemStack> held = new ArrayList<>();
        WITHIN.put(
                cow,
                (attacker, target) -> {
                    if (attacker.getMainHandItem() == off) {
                        // As thorns would.
                        attacker.hurt(attacker.damageSources().genericKill(), Float.MAX_VALUE);
                        held.add(attacker.getMainHandItem());
                    }
                });
        swings(
                helper,
                player,
                cow,
                new int[] {0},
                number -> {},
                () -> {
                    helper.assertTrue(Swings.attack(player, 2, 0), "Refused");
                    helper.runAfterDelay(
                            HIT,
                            () -> {
                                Swings.hits(player, 2, List.of(cow.getId()));
                                helper.assertTrue(player.isDeadOrDying(), "Alive");
                                List<String> dropped =
                                        helper
                                                .getLevel()
                                                .getEntitiesOfClass(
                                                        ItemEntity.class,
                                                        player.getBoundingBox().inflate(8))
                                                .stream()
                                                .map(item -> item.getItem().getItem().toString())
                                                .sorted()
                                                .toList();
                                helper.assertTrue(
                                        dropped.equals(
                                                List.of(
                                                        "minecraft:diamond_sword",
                                                        "minecraft:iron_sword")),
                                        "Dropped " + dropped);
                                WITHIN.remove(cow);
                                end(helper, player);
                            });
                });
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void leavingWithinTheOffHandsHitLeavesWithTrueHands(GameTestHelper helper) {
        ItemStack main = of(Items.DIAMOND_SWORD);
        ItemStack off = of(Items.IRON_SWORD);
        ServerPlayer player = player(helper, main, off);
        Mob cow = cow(helper);
        WITHIN.put(
                cow,
                (attacker, target) -> {
                    if (attacker.getMainHandItem() == off) {
                        attacker.server.getPlayerList().remove(attacker);
                    }
                });
        swings(
                helper,
                player,
                cow,
                new int[] {0, 0},
                number -> {},
                () -> {
                    helper.assertTrue(
                            AT_LEAVING.get(player.getUUID()).equals(List.of(main, off)),
                            "Left with " + AT_LEAVING.get(player.getUUID()));
                    WITHIN.remove(cow);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void whatCanBeUsedNeverPairs(GameTestHelper helper) {
        ServerPlayer player = player(helper, of(Items.DIAMOND_SWORD), ItemStack.EMPTY);
        for (var item :
                List.of(
                        Items.SHIELD,
                        Items.TOTEM_OF_UNDYING,
                        Items.BREAD,
                        Items.TORCH,
                        Items.BOW,
                        Items.STONE,
                        Items.TRIDENT)) {
            player.setItemSlot(EquipmentSlot.OFFHAND, of(item));
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Paired with " + item);
        }
        player.setItemSlot(EquipmentSlot.OFFHAND, of(Items.IRON_SWORD));
        helper.assertTrue(DualWielding.of(player).isPresent(), "No pair of swords");
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aTwoHandedWeaponNeedsGripOrToBeMadeOneHanded(GameTestHelper helper) {
        ServerPlayer player = player(helper, of(Items.BLAZE_ROD), of(Items.IRON_SWORD));
        AttributeInstance grip = player.getAttribute(DualWielding.grip());
        for (boolean swapped : new boolean[] {false, true}) {
            ItemStack rod = of(Items.BLAZE_ROD);
            player.setItemSlot(EquipmentSlot.MAINHAND, swapped ? of(Items.IRON_SWORD) : rod);
            player.setItemSlot(EquipmentSlot.OFFHAND, swapped ? rod : of(Items.IRON_SWORD));
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Allowed without grip");
            grip.setBaseValue(1);
            helper.assertTrue(DualWielding.of(player).isPresent(), "Refused with grip");
            grip.setBaseValue(0);
            rod.set(DualWielding.oneHanded(), true);
            helper.assertTrue(DualWielding.of(player).isPresent(), "Refused though one-handed");
        }
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void anotherModsWeaponIsPairedByGuess(GameTestHelper helper) {
        ItemStack stick = of(Items.STICK);
        stick.set(
                DataComponents.ATTRIBUTE_MODIFIERS,
                ItemAttributeModifiers.builder()
                        .add(
                                Attributes.ATTACK_DAMAGE,
                                new AttributeModifier(
                                        net.minecraft.world.item.Item.BASE_ATTACK_DAMAGE_ID,
                                        5,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .add(
                                Attributes.ATTACK_SPEED,
                                new AttributeModifier(
                                        net.minecraft.world.item.Item.BASE_ATTACK_SPEED_ID,
                                        -2.4,
                                        AttributeModifier.Operation.ADD_VALUE),
                                EquipmentSlotGroup.MAINHAND)
                        .build());
        ServerPlayer player = player(helper, of(Items.DIAMOND_SWORD), stick);
        var pair = DualWielding.of(player).orElse(null);
        helper.assertTrue(pair != null, "No pair");
        helper.assertTrue(
                pair.hands().equals(List.of(Hand.MAIN, Hand.OFF, Hand.MAIN, Hand.OFF, Hand.BOTH)),
                "Hands " + pair.hands());
        helper.assertTrue(
                Math.abs(pair.speed() - 1.6) < 0.001 && pair.offSpeed() > 1.5,
                "Speed " + pair.speed() + " " + pair.offSpeed());
        helper.assertTrue(
                pair.weapon().moveset().block().orElseThrow().reduction() == 0.4, "Block");
        end(helper, player);
    }

    // Synchronous: the config of the other tests is theirs again before any of them runs.
    @GameTest(template = EMPTY_STRUCTURE)
    public void theConfigWinsOverDataPacksAndThoseOverTheGuess(GameTestHelper helper) {
        ServerPlayer player = player(helper, of(Items.STONE_SWORD), of(Items.DIAMOND_SWORD));
        var fromData = DualWielding.of(player).orElseThrow().hands();
        helper.assertTrue(fromData.equals(List.of(Hand.OFF, Hand.BOTH)), "Data: " + fromData);
        var broken =
                DualEntry.CODEC.parse(
                        JsonOps.INSTANCE,
                        JsonParser.parseString(
                                "{\"main\":{},\"off\":{\"items\":\"minecraft:stick\"},"
                                        + "\"light\":[{\"hand\":\"left\"}]}"));
        String error = broken.error().orElseThrow().message();
        helper.assertTrue(
                error.contains("main: needs either") && error.contains("main, off or both"),
                "Error: " + error);
        String attack =
                "{'shape':{'type':'arc','angle':100,'reach':3},"
                        + "'hit_at':0.2,'duration':1,'damage':1}";
        try {
            Overrides.synced(
                    ("{'pairs':[{'main':'nonsense'},{'main':'#minecraft:swords',"
                                    + "'off':'minecraft:diamond_sword','style':{'light':"
                                    + "[{'hand':'both','attack':"
                                    + attack
                                    + "}]}}]}")
                            .replace('\'', '"'));
            var fromConfig = DualWielding.of(player).orElseThrow().hands();
            helper.assertTrue(fromConfig.equals(List.of(Hand.BOTH)), "Config: " + fromConfig);
            Overrides.synced(
                    "{\"items\":{\"minecraft:stone_sword\":{\"dual_wield\":false},\"x y\":{}}}");
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Not switched off");
            Overrides.synced("{\"items\":{\"minecraft:stone_sword\":{\"two_handed\":true}}}");
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Not two-handed");
            Overrides.synced(
                    "{\"items\":{\"minecraft:stone_sword\":"
                            + "{\"moveset\":\"slop_combat:none\"}}}");
            helper.assertTrue(DualWielding.of(player).isEmpty(), "Still has a moveset");
        } finally {
            Overrides.forget();
        }
        end(helper, player);
    }

    @GameTest(template = EMPTY_STRUCTURE, timeoutTicks = 100)
    public void aPairBlocksLessThanOneWeapon(GameTestHelper helper) {
        ServerPlayer player = player(helper, of(Items.DIAMOND_SWORD), of(Items.DIAMOND_SWORD));
        Mob zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, NEAR);
        zombie.setNoAi(true);
        List<Float> through = new ArrayList<>();
        helper.runAfterDelay(1, () -> helper.assertTrue(Blocks.raise(player, 1), "No block"));
        // Long after a block could be perfect.
        helper.runAfterDelay(
                20,
                () -> {
                    float[] amount = {10};
                    Blocks.hit(
                            player,
                            player.damageSources().mobAttack(zombie),
                            false,
                            new Blocks.Amount() {
                                @Override
                                public float get() {
                                    return amount[0];
                                }

                                @Override
                                public void set(float value) {
                                    amount[0] = value;
                                }
                            });
                    through.add(amount[0]);
                    helper.assertTrue(
                            Math.abs(through.getFirst() - 6) < 0.01F, "Through: " + through);
                    end(helper, player);
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theOtherHandDoesNotSwingSooner(GameTestHelper helper) {
        ServerPlayer player = player(helper, of(Items.DIAMOND_SWORD), of(Items.DIAMOND_SWORD));
        helper.runAfterDelay(
                1,
                () -> {
                    helper.assertTrue(Swings.attack(player, 1, 0), "Refused");
                    helper.assertTrue(!Swings.attack(player, 2, 0), "Two hands at once");
                    end(helper, player);
                });
    }
}
