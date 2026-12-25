package io.github.virtuouz.slop.armor.test;

import static io.github.virtuouz.slop.armor.test.TestArmor.rolled;

import io.github.virtuouz.slop.armor.impl.WornGems;
import io.github.virtuouz.slop.armor.impl.WornGems.Seen;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Which gems others see on armor, and which of them are dark. */
public final class WornGemsGameTest implements FabricGameTest {
    private static final Seen RED = new Seen(EquipmentSlot.HEAD, 0, 0xC8321E, 0, true);
    private static final Seen GREEN = new Seen(EquipmentSlot.HEAD, 1, 0x2FA39A, 0, true);

    @GameTest(template = EMPTY_STRUCTURE)
    public void theThirdGemIsDarkOnPlayersAndArmorStands(GameTestHelper helper) {
        List<Seen> wanted =
                List.of(RED, GREEN, new Seen(EquipmentSlot.CHEST, 0, 0x8A5AD0, 0, false));
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, 1, 2, 1);
        wear(stand);
        expect(helper, stand, wanted);
        TestArmor.withPlayer(
                helper,
                player -> {
                    wear(player);
                    expect(helper, player, wanted);
                    player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
                    expect(
                            helper,
                            player,
                            List.of(new Seen(EquipmentSlot.CHEST, 0, 0x8A5AD0, 0, true)));
                });
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void aGemWithoutASlotOrFileIsDark(GameTestHelper helper) {
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, 1, 2, 1);
        // Epic armor has one slot.
        stand.setItemSlot(
                EquipmentSlot.HEAD,
                rolled(Items.LEATHER_HELMET, gems("epic", "slop_armor_test:red", "gone:gem")));
        List<Seen> seen = WornGems.of(stand);
        helper.assertTrue(seen.size() == 2 && seen.get(0).equals(RED), "Seen: " + seen);
        helper.assertFalse(seen.get(1).awake(), "An unknown gem shines");
        helper.succeed();
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void onlyArmorInItsOwnSlotShowsGems(GameTestHelper helper) {
        LivingEntity stand = helper.spawn(EntityType.ARMOR_STAND, 1, 2, 1);
        ItemStack boots = rolled(Items.IRON_BOOTS, gems("legendary", "slop_armor_test:red"));
        stand.setItemSlot(EquipmentSlot.HEAD, boots);
        stand.setItemSlot(EquipmentSlot.MAINHAND, boots.copy());
        expect(helper, stand, List.of());
        helper.succeed();
    }

    private static void wear(LivingEntity wearer) {
        wearer.setItemSlot(
                EquipmentSlot.HEAD,
                rolled(
                        Items.IRON_HELMET,
                        gems("legendary", "slop_armor_test:red", "slop_armor_test:green")));
        wearer.setItemSlot(
                EquipmentSlot.CHEST,
                rolled(Items.IRON_CHESTPLATE, gems("epic", "slop_armor_test:violet")));
    }

    private static String gems(String rarity, String... gems) {
        return "{rarity:'slop_armor:" + rarity + "',gems:['" + String.join("','", gems) + "']}";
    }

    private static void expect(GameTestHelper helper, LivingEntity wearer, List<Seen> wanted) {
        List<Seen> seen = WornGems.of(wearer);
        helper.assertTrue(seen.equals(wanted), "Seen: " + seen + ", wanted: " + wanted);
    }
}
