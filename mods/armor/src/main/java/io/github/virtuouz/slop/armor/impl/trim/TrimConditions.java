package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.core.api.combat.CombatSignals;
import io.github.virtuouz.slop.core.api.gear.DataCodecs;
import io.github.virtuouz.slop.core.api.gear.effect.Condition;
import io.github.virtuouz.slop.core.api.gear.effect.Conditions;
import io.github.virtuouz.slop.core.api.gear.effect.EffectContext;
import java.util.List;
import java.util.function.Predicate;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** When trim materials help. They are ordinary conditions, so other effects can use them too. */
public final class TrimConditions {
    private static final TagKey<Item> GOLDEN_FOOD =
            TagKey.create(Registries.ITEM, SlopArmor.id("golden_food"));
    private static final ResourceLocation ATE = SlopArmor.id("ate_golden");
    private static final ResourceLocation STRUCK = SlopArmor.id("struck");
    private static final ResourceLocation ROLLED = SlopArmor.id("rolled");

    private TrimConditions() {}

    static void register() {
        simple("open_sky", TrimConditions::underOpenSky);
        simple("full_health", player -> player.getHealth() >= player.getMaxHealth());
        simple("half_health", player -> player.getHealth() <= player.getMaxHealth() / 2);
        Conditions.register(PiecesAlike.ID, PiecesAlike.CODEC);
        Conditions.register(Below.ID, Below.CODEC);
        Conditions.register(InDimension.ID, InDimension.CODEC);
        Conditions.register(Levels.ID, Levels.CODEC);
        Conditions.register(Lately.EATEN, Lately.codec(Lately.EATEN, ATE));
        Conditions.register(Lately.HIT, Lately.codec(Lately.HIT, STRUCK));
        Conditions.register(ROLLED, Lately.codec(ROLLED, ROLLED));
        CombatSignals.ROLL.register((player, start, direction) -> Marks.set(player, ROLLED));
        Conditions.register(Companion.ID, Companion.CODEC);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, base, taken, blocked) -> struck(entity, source));
        // The last hit isn't told as damage.
        ServerLivingEntityEvents.AFTER_DEATH.register(TrimConditions::struck);
    }

    private static void struck(LivingEntity target, DamageSource source) {
        if (source.getEntity() instanceof ServerPlayer player
                && target != player
                && (target instanceof Enemy
                        || target instanceof Player
                        || target instanceof Mob mob && mob.getTarget() == player)) {
            Marks.set(player, STRUCK);
        }
    }

    /** Somebody finished eating this. */
    public static void ate(Player player, ItemStack food) {
        if (player instanceof ServerPlayer server && food.is(GOLDEN_FOOD)) {
            Marks.set(server, ATE);
        }
    }

    private static boolean underOpenSky(LivingEntity player) {
        return player.level().canSeeSky(BlockPos.containing(player.getEyePosition()));
    }

    private static void simple(String name, Predicate<LivingEntity> test) {
        ResourceLocation id = SlopArmor.id(name);
        Conditions.register(id, MapCodec.unit(new Simple(id, test)));
    }

    /** A mob has no player effect context. Only conditions it can meet count. */
    static boolean holds(Condition condition, Mob mob, int pieces) {
        return switch (condition) {
            case Simple simple -> simple.test().test(mob);
            case PiecesAlike alike -> pieces == alike.pieces();
            case Below below -> mob.getY() < below.height();
            case InDimension in -> in.dimensions().contains(mob.level().dimension().location());
            case Lately lately ->
                    lately.what().equals(STRUCK)
                            && mob.getLastHurtMob() != null
                            && mob.tickCount - mob.getLastHurtMobTimestamp()
                                    < lately.seconds() * 20;
            default -> false;
        };
    }

    private static Codec<Double> number(String name, double min, double max) {
        return DataCodecs.number(name, min, max);
    }

    private static Component line(ResourceLocation id, Object... values) {
        return Component.translatable(id.toLanguageKey("condition"), values);
    }

    private record Simple(ResourceLocation type, Predicate<LivingEntity> test)
            implements Condition {
        @Override
        public boolean test(EffectContext context) {
            return test.test(context.owner());
        }
    }

    /** Exactly so many pieces have the pattern that asks. Never holds for anything but a trim. */
    private record PiecesAlike(int pieces) implements Condition {
        static final ResourceLocation ID = SlopArmor.id("pieces_alike");
        static final MapCodec<PiecesAlike> CODEC =
                Codec.intRange(1, 4).fieldOf("pieces").xmap(PiecesAlike::new, PiecesAlike::pieces);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public boolean test(EffectContext context) {
            return context.event().equals(WornTrims.EVENT) && context.strength() == pieces;
        }

        @Override
        public Component describe() {
            return Component.translatable(ID.toLanguageKey("condition") + "." + pieces);
        }
    }

    private record Below(double height) implements Condition {
        static final ResourceLocation ID = SlopArmor.id("below");
        static final MapCodec<Below> CODEC =
                number("height", -4096, 4096).fieldOf("height").xmap(Below::new, Below::height);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public boolean test(EffectContext context) {
            return context.owner().getY() < height;
        }

        @Override
        public Component describe() {
            return line(ID, RuleText.number(height));
        }
    }

    private record InDimension(List<ResourceLocation> dimensions) implements Condition {
        static final ResourceLocation ID = SlopArmor.id("in_dimension");
        static final MapCodec<InDimension> CODEC =
                ResourceLocation.CODEC
                        .listOf(1, 64)
                        .fieldOf("dimensions")
                        .xmap(InDimension::new, InDimension::dimensions);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public boolean test(EffectContext context) {
            return dimensions.contains(context.owner().level().dimension().location());
        }

        @Override
        public Component describe() {
            return line(
                    ID,
                    ComponentUtils.formatList(
                            dimensions,
                            Component.translatable("condition.slop_armor.in_dimension.or"),
                            id ->
                                    Component.translatableWithFallback(
                                            id.toLanguageKey("dimension"), id.getPath())));
        }
    }

    private record Levels(int least) implements Condition {
        static final ResourceLocation ID = SlopArmor.id("levels");
        static final MapCodec<Levels> CODEC =
                Codec.intRange(0, 1_000_000).fieldOf("least").xmap(Levels::new, Levels::least);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public boolean test(EffectContext context) {
            return context.owner().experienceLevel >= least;
        }

        @Override
        public Component describe() {
            return line(ID, least);
        }
    }

    /** Something happened to the player not long ago. */
    private record Lately(ResourceLocation type, ResourceLocation what, double seconds)
            implements Condition {
        static final ResourceLocation EATEN = SlopArmor.id("ate_golden");
        static final ResourceLocation HIT = SlopArmor.id("struck");

        static MapCodec<Lately> codec(ResourceLocation type, ResourceLocation what) {
            return number("seconds", 0.05, 86_400)
                    .fieldOf("seconds")
                    .xmap(seconds -> new Lately(type, what, seconds), Lately::seconds);
        }

        @Override
        public boolean test(EffectContext context) {
            return Marks.within(context.owner(), what, seconds);
        }

        @Override
        public Component describe() {
            return line(type, RuleText.number(seconds), RuleText.number(seconds / 60));
        }
    }

    /** Another player is near, or one of the player's own pets. */
    private record Companion(double blocks) implements Condition {
        static final ResourceLocation ID = SlopArmor.id("companion");
        static final MapCodec<Companion> CODEC =
                number("blocks", 1, 64).fieldOf("blocks").xmap(Companion::new, Companion::blocks);

        @Override
        public ResourceLocation type() {
            return ID;
        }

        @Override
        public boolean test(EffectContext context) {
            ServerPlayer owner = context.owner();
            // Players first: there are few of them, and no search is needed.
            for (ServerPlayer other : owner.serverLevel().players()) {
                if (other != owner
                        && other.isAlive()
                        && !other.isSpectator()
                        && other.distanceToSqr(owner) <= blocks * blocks) {
                    return true;
                }
            }
            return !owner.level()
                    .getEntitiesOfClass(
                            Mob.class,
                            owner.getBoundingBox().inflate(blocks),
                            mob ->
                                    mob instanceof OwnableEntity pet
                                            && owner.getUUID().equals(pet.getOwnerUUID())
                                            && mob.isAlive()
                                            && mob.distanceToSqr(owner) <= blocks * blocks)
                    .isEmpty();
        }

        @Override
        public Component describe() {
            return line(ID, RuleText.number(blocks));
        }
    }
}
