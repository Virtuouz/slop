package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Piglins take the wearer for one of theirs, and pay better.
 *
 * @param doubleEvery every how many barters pays double, 0 for none
 * @param tripleEvery every how many barters pays three times
 * @param brutesFrom from which step brutes leave the wearer alone too
 */
public record PiglinFriend(List<Integer> doubleEvery, List<Integer> tripleEvery, int brutesFrom)
        implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("piglin_friend");

    private static final Codec<List<Integer>> EVERY = Codec.intRange(0, 1000).listOf(STEPS, STEPS);

    static final MapCodec<PiglinFriend> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    EVERY.fieldOf("double_every")
                                            .forGetter(PiglinFriend::doubleEvery),
                                    EVERY.fieldOf("triple_every")
                                            .forGetter(PiglinFriend::tripleEvery),
                                    Codec.intRange(1, STEPS + 1)
                                            .optionalFieldOf("brutes_from", 4)
                                            .forGetter(PiglinFriend::brutesFrom))
                            .apply(i, PiglinFriend::new));

    // Who gave a piglin what it is looking at.
    private static final Map<Piglin, UUID> CUSTOMERS = new WeakHashMap<>();

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        MutableComponent text = RuleText.line(ID, value(step)).copy();
        return step >= brutesFrom
                ? text.append(Component.translatable("rule.slop_armor.piglin_friend.brutes"))
                : text;
    }

    @Override
    public Component value(int step) {
        MutableComponent text = every("double", doubleEvery.get(step - 1));
        int triple = tripleEvery.get(step - 1);
        return triple == 0 ? text : text.append(", ").append(every("triple", triple));
    }

    private static MutableComponent every(String pay, int every) {
        String key = "rule.slop_armor.piglin_friend." + pay;
        return every <= 1
                ? Component.translatable(key + "." + (every == 1 ? "all" : "none"))
                : Component.translatable(key, every);
    }

    public static boolean isFriend(LivingEntity entity) {
        return entity instanceof Player player
                && Trims.rule(player, PiglinFriend.class).isPresent();
    }

    /** Whether brutes leave this one alone, until they are struck. */
    public static boolean sparedByBrutes(LivingEntity entity) {
        return entity instanceof Player player
                && Trims.rule(player, PiglinFriend.class)
                        .filter(friend -> friend.step() >= friend.rule().brutesFrom)
                        .isPresent();
    }

    /** Somebody gave the piglin something, or it picked up what they threw. */
    public static void gave(Piglin piglin, Entity giver) {
        if (giver instanceof ServerPlayer player) {
            CUSTOMERS.put(piglin, player.getUUID());
        } else {
            CUSTOMERS.remove(piglin);
        }
    }

    /** What the piglin gives back, once or several times. */
    public static List<ItemStack> pay(Piglin piglin, Supplier<List<ItemStack>> once) {
        UUID customer = CUSTOMERS.remove(piglin);
        List<ItemStack> paid = once.get();
        ServerPlayer player =
                customer == null || piglin.getServer() == null
                        ? null
                        : piglin.getServer().getPlayerList().getPlayer(customer);
        if (player == null) {
            return paid;
        }
        int times =
                Trims.rule(player, PiglinFriend.class)
                        .map(friend -> friend.rule().times(Marks.count(player, ID), friend.step()))
                        .orElse(1);
        if (times == 1) {
            return paid;
        }
        List<ItemStack> all = new ArrayList<>(paid);
        for (int i = 1; i < times; i++) {
            all.addAll(once.get());
        }
        return all;
    }

    private int times(int count, int step) {
        if (falls(count, tripleEvery.get(step - 1))) {
            return 3;
        }
        return falls(count, doubleEvery.get(step - 1)) ? 2 : 1;
    }

    private static boolean falls(int count, int every) {
        return every > 0 && count % every == 0;
    }
}
