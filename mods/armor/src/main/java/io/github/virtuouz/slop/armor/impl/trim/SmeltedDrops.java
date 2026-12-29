package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the wearer mines from ores is already smelted, and meat already cooked. Now and then an ore
 * gives one more. Only what would drop anyway is changed.
 *
 * @param oneMoreEvery every how many ores one gives one more
 */
public record SmeltedDrops(List<Integer> oneMoreEvery) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("smelted_drops");
    static final MapCodec<SmeltedDrops> CODEC =
            Codec.intRange(1, 1000)
                    .listOf(STEPS, STEPS)
                    .fieldOf("one_more_every")
                    .xmap(SmeltedDrops::new, SmeltedDrops::oneMoreEvery);

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        return RuleText.line(ID, value(step));
    }

    @Override
    public Component value(int step) {
        return Component.literal(oneMoreEvery.get(step - 1).toString());
    }

    /** What a broken block drops. */
    public static List<ItemStack> mined(
            List<ItemStack> drops,
            BlockState state,
            ServerLevel level,
            Entity breaker,
            ItemStack tool) {
        if (!(breaker instanceof ServerPlayer player)
                || drops.isEmpty()
                || !state.is(ConventionalBlockTags.ORES)) {
            return drops;
        }
        var rule = Trims.rule(player, SmeltedDrops.class).orElse(null);
        if (rule == null || silkTouch(level, tool)) {
            return drops;
        }
        List<ItemStack> smelted = new ArrayList<>();
        for (ItemStack drop : drops) {
            smelted.add(cooked(drop, level, RecipeType.SMELTING));
        }
        // One that drops itself could be placed and mined for ever.
        if (smelted.stream().noneMatch(drop -> drop.is(state.getBlock().asItem()))) {
            int every = rule.rule().oneMoreEvery.get(rule.step() - 1);
            if (Marks.count(player, ID) % every == 0) {
                smelted.add(smelted.getFirst().copyWithCount(1));
            }
        }
        return smelted;
    }

    /** Where what a killed mob drops goes. */
    public static Consumer<ItemStack> killed(
            Consumer<ItemStack> drops, ServerLevel level, Entity killer) {
        return killer instanceof LivingEntity player
                        && Trims.rule(player, SmeltedDrops.class).isPresent()
                ? drop -> drops.accept(cooked(drop, level, RecipeType.SMOKING))
                : drops;
    }

    private static boolean silkTouch(ServerLevel level, ItemStack tool) {
        return level.registryAccess()
                .registryOrThrow(Registries.ENCHANTMENT)
                .getHolder(Enchantments.SILK_TOUCH)
                .filter(silk -> EnchantmentHelper.getItemEnchantmentLevel(silk, tool) > 0)
                .isPresent();
    }

    private static ItemStack cooked(
            ItemStack raw, ServerLevel level, RecipeType<? extends AbstractCookingRecipe> in) {
        if (raw.isEmpty()) {
            return raw;
        }
        SingleRecipeInput input = new SingleRecipeInput(raw);
        ItemStack one =
                level.getRecipeManager()
                        .getRecipeFor(in, input, level)
                        .map(recipe -> recipe.value().assemble(input, level.registryAccess()))
                        .orElse(ItemStack.EMPTY);
        return one.isEmpty() ? raw : one.copyWithCount(one.getCount() * raw.getCount());
    }
}
