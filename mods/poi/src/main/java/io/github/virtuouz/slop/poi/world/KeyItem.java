package io.github.virtuouz.slop.poi.world;

import io.github.virtuouz.slop.poi.SlopPoi;
import io.github.virtuouz.slop.poi.planner.data.Lock;
import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;

/** The key of a kind of place as an item that any client can show. */
public final class KeyItem {
    private static final String KEY = "slop_poi:key";
    private static final int PRICE = 6;

    private KeyItem() {}

    private static Optional<Lock> lock(String poi) {
        return SlopPoi.catalog().recipe(poi).flatMap(recipe -> recipe.poi().key());
    }

    /** Always the same for one kind of place, as a vault compares everything about it. */
    public static Optional<ItemStack> of(String poi) {
        return lock(poi)
                .map(lock -> {
                    ItemStack key =
                            new ItemStack(
                                    BuiltInRegistries.ITEM
                                            .getOptional(ResourceLocation.parse(lock.item()))
                                            .orElse(Items.TRIAL_KEY));
                    key.set(DataComponents.ITEM_NAME, name(poi));
                    lock.lore()
                            .ifPresent(lore ->
                                    key.set(
                                            DataComponents.LORE,
                                            new ItemLore(
                                                    List.of(
                                                            Component.literal(lore)
                                                                    .withStyle(
                                                                            ChatFormatting
                                                                                    .GRAY)))));
                    CompoundTag data = new CompoundTag();
                    data.putString(KEY, poi);
                    key.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
                    return key;
                });
    }

    static Component name(String poi) {
        return Component.literal(lock(poi).map(Lock::name).orElse("Key"))
                .withStyle(ChatFormatting.GOLD);
    }

    static boolean opens(ItemStack stack, String poi) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getString(KEY).equals(poi);
    }

    static void fit(VaultBlockEntity vault, ItemStack key, String lootTable) {
        VaultConfig usual = vault.getConfig();
        vault.setConfig(
                new VaultConfig(
                        ResourceKey.create(
                                Registries.LOOT_TABLE, ResourceLocation.parse(lootTable)),
                        usual.activationRange(),
                        usual.deactivationRange(),
                        key,
                        Optional.empty()));
    }

    /** A captive has it for sale, everybody else in the off hand until death. */
    static void give(Mob mob, ItemStack key) {
        if (mob instanceof Villager villager) {
            // One who has traded keeps the profession without a place to work.
            villager.setVillagerData(
                    villager.getVillagerData()
                            .setProfession(VillagerProfession.LEATHERWORKER)
                            .setLevel(1));
            villager.setVillagerXp(1);
            MerchantOffers offers = new MerchantOffers();
            offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, PRICE), key, 4, 2, 0.05f));
            offers.add(
                    new MerchantOffer(
                            new ItemCost(Items.BREAD, 3),
                            new ItemStack(Items.EMERALD),
                            4,
                            2,
                            0.05f));
            villager.setOffers(offers);
            return;
        }
        mob.setItemSlot(EquipmentSlot.OFFHAND, key);
        // Above 1 it falls undamaged, whoever killed it.
        mob.setDropChance(EquipmentSlot.OFFHAND, 2);
    }
}
