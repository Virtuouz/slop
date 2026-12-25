package io.github.virtuouz.slop.weapons.test;

import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.Gear;
import io.github.virtuouz.slop.core.api.gear.GearEffect;
import io.github.virtuouz.slop.core.api.gear.GearMod;
import io.github.virtuouz.slop.core.api.gear.GearPiece;
import io.github.virtuouz.slop.core.api.gear.GearSlot;
import io.github.virtuouz.slop.core.api.gear.Loaded;
import io.github.virtuouz.slop.core.api.gear.gem.GemBehaviors;
import io.github.virtuouz.slop.weapons.impl.Rework;
import io.github.virtuouz.slop.weapons.impl.WeaponItems;
import io.github.virtuouz.slop.weapons.impl.gem.BloodDebt;
import io.github.virtuouz.slop.weapons.impl.gem.GemItem;
import java.util.List;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;

/**
 * A gem of the weapons' data in another mod's armor. The other mod is this class: its armor is any
 * chest piece whose custom data names a gem.
 */
public final class ArmorGemGameTest implements FabricGameTest, ModInitializer, GearMod {
    private static final String KEY = "slop_weapons_test_gem";

    @Override
    public void onInitialize() {
        Gear.register(id("slop_weapons_test", "armor"), this);
    }

    // It has no effects of its own.
    @Override
    public ResourceKey<Registry<Loaded<EffectData>>> effects() {
        return ResourceKey.createRegistryKey(id("slop_weapons_test", "no_effects"));
    }

    @Override
    public List<GearPiece> worn(Player player) {
        ItemStack stack = player.getItemBySlot(EquipmentSlot.CHEST);
        String gem =
                stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)
                        .copyTag()
                        .getString(KEY);
        return gem.isEmpty()
                ? List.of()
                : List.of(new Chest(stack, ResourceLocation.parse(gem)));
    }

    private record Chest(ItemStack stack, ResourceLocation gem) implements GearPiece {
        @Override
        public GearSlot slot() {
            return GearSlot.CHEST;
        }

        @Override
        public List<GearEffect> effects() {
            return List.of();
        }

        @Override
        public List<ResourceLocation> gems() {
            return List.of(gem);
        }

        @Override
        public int gemSlots() {
            return 1;
        }
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aWeaponGemForArmorWorksThere(GameTestHelper helper) {
        ServerPlayer player = join(helper);
        // Nothing hurts a player who has just joined.
        for (int i = 0; i < 70; i++) {
            player.tick();
        }
        player.setItemSlot(EquipmentSlot.CHEST, chest("slop_weapons_test:anywhere"));
        helper.assertTrue(GemBehaviors.active(player).size() == 1, "Asleep in armor");
        player.hurt(player.damageSources().magic(), 4);
        helper.assertTrue(BloodDebt.owed(player) > 0, "Nothing was held back");

        // Without armor in its slots it stays a weapon's gem.
        player.setItemSlot(EquipmentSlot.CHEST, chest("slop_weapons:blood_debt"));
        helper.assertTrue(GemBehaviors.active(player).isEmpty(), "A weapon gem works in armor");
        helper.getLevel().getServer().getPlayerList().remove(player);
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void theWorkbenchRefusesAGemThatIsNotForWeapons(GameTestHelper helper) {
        var registries = helper.getLevel().registryAccess();
        ItemStack weapon = new ItemStack(WeaponItems.SWORD);
        weapon.set(
                io.github.virtuouz.slop.weapons.impl.WeaponComponent.TYPE,
                io.github.virtuouz.slop.weapons.impl.WeaponComponent.of(
                        new io.github.virtuouz.slop.weapons.impl.WeaponData(
                                0.5,
                                java.util.Optional.of(id("slop_weapons", "legendary")),
                                java.util.Optional.empty(),
                                java.util.Optional.empty(),
                                java.util.Optional.empty(),
                                List.of(),
                                List.of(),
                                java.util.Optional.empty(),
                                io.github.virtuouz.slop.weapons.impl.WeaponData.VERSION)));
        ItemStack gem = GemItem.of(id("slop_weapons_test", "chest_only"));
        String why =
                Rework.setGem(registries, weapon, gem, 0)
                        .map(Component::getString)
                        .orElse("nothing");
        helper.assertTrue(why.contains("wrong_slot") || why.contains("into a weapon"), why);
        helper.assertTrue(gem.getCount() == 1, "The gem was taken");
        helper.succeed();
    }

    private static ItemStack chest(String gem) {
        ItemStack stack = new ItemStack(Items.LEATHER_CHESTPLATE);
        CompoundTag tag = new CompoundTag();
        tag.putString(KEY, gem);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));
        return stack;
    }

    private static ResourceLocation id(String namespace, String path) {
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
    }

    @SuppressWarnings("removal")
    private static ServerPlayer join(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }
}
