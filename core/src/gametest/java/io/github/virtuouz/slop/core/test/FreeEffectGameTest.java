package io.github.virtuouz.slop.core.test;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import io.github.virtuouz.slop.core.api.gear.EffectData;
import io.github.virtuouz.slop.core.api.gear.effect.Effects;
import io.github.virtuouz.slop.core.api.gear.effect.Prices;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Effects without a price: passives and spells that come with something else. */
public final class FreeEffectGameTest implements FabricGameTest {
    // The mock server player is what the effects are given to.
    @SuppressWarnings("removal")
    @GameTest(template = EMPTY_STRUCTURE)
    public void ofAFreeEffectOnlyTheStrongestCounts(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LivingEntity pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 2, 2));
        player.setItemSlot(
                EquipmentSlot.HEAD,
                TestGear.piece(new ItemStack(Items.LEATHER_HELMET), "free", 2, "free_vigor", 4));
        player.setItemSlot(
                EquipmentSlot.CHEST,
                TestGear.piece(
                        new ItemStack(Items.LEATHER_CHESTPLATE), "free", 3, "free_vigor", 6));
        player.setItemSlot(
                EquipmentSlot.LEGS,
                TestGear.piece(new ItemStack(Items.LEATHER_LEGGINGS), "free", 3, "free_vigor", 2));
        Effects.fire(ResourceLocation.parse("slop_weapons:use"), player, pig);
        helper.assertTrue(pig.getHealth() == 7, "3 damage, but left " + pig.getHealth());
        helper.runAfterDelay(
                2,
                () -> {
                    helper.assertTrue(
                            player.getMaxHealth() == 26, "6 health, but " + player.getMaxHealth());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    helper.succeed();
                });
    }

    @GameTest(template = EMPTY_STRUCTURE)
    public void priceAndShareAreLeftOutTogether(GameTestHelper helper) {
        String boost = "\"attribute\":\"minecraft:generic.luck\",\"operation\":\"add_value\"";
        String price = ",\"price\":{\"type\":\"per_unit\",\"points\":1}";
        String share = ",\"share\":[0,0]";
        EffectData free = read(helper, "{" + boost + "}", "");
        helper.assertTrue(free.free() && free.weight() == 0, "It could be rolled");
        helper.assertTrue(
                free.price().price().pointsPerUnit(1) == Double.POSITIVE_INFINITY
                        && free.price() == Prices.FREE,
                "It has a price");
        helper.assertFalse(read(helper, "{" + boost + price + share + "}", "").free(), "Free");
        read(helper, "{" + boost + price + "}", "share");
        read(helper, "{" + boost + share + "}", "price");
        // As it is sent to players.
        for (String file : new String[] {"{" + boost + "}", "{" + boost + price + share + "}"}) {
            EffectData sent = read(helper, file, "");
            var json = EffectData.CODEC.encodeStart(JsonOps.INSTANCE, sent).getOrThrow();
            helper.assertTrue(
                    EffectData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().equals(sent),
                    "It arrives as something else: " + json);
        }
        helper.succeed();
    }

    private static EffectData read(GameTestHelper helper, String file, String mistake) {
        var result = EffectData.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(file));
        String said = result.error().map(error -> error.message()).orElse("");
        helper.assertTrue(
                mistake.isEmpty() ? said.isEmpty() : said.startsWith(mistake),
                file + " says: " + said);
        return result.result().orElse(null);
    }
}
