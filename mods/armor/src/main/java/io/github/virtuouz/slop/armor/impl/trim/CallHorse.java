package io.github.virtuouz.slop.armor.impl.trim;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.virtuouz.slop.armor.SlopArmor;
import io.github.virtuouz.slop.armor.api.trim.TrimRule;
import io.github.virtuouz.slop.armor.api.trim.TrimRules;
import io.github.virtuouz.slop.armor.api.trim.Trims;
import io.github.virtuouz.slop.core.api.combat.MayMove;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

/**
 * Calls a pale horse. It leaves when its time is over or its rider gets off, and rests from then
 * on.
 *
 * @param seconds how long it stays, 0 for as long as it is ridden
 * @param rest seconds until it comes again
 * @param water the number of pieces from which it gallops over water
 */
public record CallHorse(List<Double> seconds, List<Double> rest, int water) implements TrimRule {
    static final ResourceLocation ID = SlopArmor.id("call_horse");
    static final MapCodec<CallHorse> CODEC =
            RecordCodecBuilder.mapCodec(i ->
                    i.group(
                                    TrimRules.steps("seconds", 0, 3600)
                                            .fieldOf("seconds")
                                            .forGetter(CallHorse::seconds),
                                    TrimRules.steps("rest", 0, 3600)
                                            .fieldOf("rest")
                                            .forGetter(CallHorse::rest),
                                    Codec.intRange(1, STEPS + 1)
                                            .optionalFieldOf("water", 4)
                                            .forGetter(CallHorse::water))
                            .apply(i, CallHorse::new));

    public static final EntityType<PaleHorse> HORSE =
            EntityType.Builder.of(PaleHorse::new, MobCategory.MISC)
                    // As the game's horses.
                    .sized(1.3964844F, 1.6F)
                    .eyeHeight(1.52F)
                    .passengerAttachments(1.44375F)
                    .clientTrackingRange(10)
                    .noSave()
                    .noSummon()
                    .build("pale_horse");

    private static final double AWAY = 2.2;

    private static final Map<UUID, PaleHorse> HORSES = new HashMap<>();

    static void register() {
        TrimRules.register(ID, CODEC);
        Registry.register(BuiltInRegistries.ENTITY_TYPE, SlopArmor.id("pale_horse"), HORSE);
        FabricDefaultAttributeRegistry.register(HORSE, PaleHorse.attributes());
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HORSES.clear());
    }

    @Override
    public ResourceLocation type() {
        return ID;
    }

    @Override
    public Component describe(int step) {
        double stays = seconds.get(step - 1);
        String rests = RuleText.number(rest, step);
        var line =
                (stays > 0
                                ? RuleText.line(ID, RuleText.number(stays), rests)
                                : RuleText.line(ID.withSuffix(".stays"), rests))
                        .copy();
        return step >= water ? line.append(RuleText.line(ID.withSuffix(".water"))) : line;
    }

    @Override
    public Component value(int step) {
        return seconds.get(step - 1) > 0
                ? Component.translatable("trim.slop_armor.seconds", RuleText.number(seconds, step))
                : RuleText.line(ID.withSuffix(".value.stays"));
    }

    static MayMove.Request request(ServerPlayer player) {
        return new MayMove.Request(player, ID, Optional.empty());
    }

    double rest(int step) {
        return rest.get(step - 1);
    }

    /** The player's game says that they call. */
    public static void call(ServerPlayer player) {
        var active = Trims.rule(player, CallHorse.class);
        if (active.isEmpty()
                || !player.isAlive()
                || player.isSpectator()
                || player.isPassenger()
                || !player.isShiftKeyDown()
                || !player.getMainHandItem().isEmpty()) {
            return;
        }
        PaleHorse before = HORSES.get(player.getUUID());
        if (before != null && !before.isRemoved()) {
            return;
        }
        int step = active.get().step();
        int left = Marks.left(player, ID, active.get().rule().rest(step));
        if (left > 0) {
            say(player, "rests", (left + 19) / 20);
            return;
        }
        if (!MayMove.ask(request(player))) {
            return;
        }
        PaleHorse horse = place(player);
        if (horse == null) {
            say(player, "no_room");
            return;
        }
        Marks.set(player, ID);
        HORSES.put(player.getUUID(), horse);
        horse.comes(player, active.get().rule().seconds.get(step - 1));
    }

    private static void say(ServerPlayer player, String what, Object... values) {
        player.displayClientMessage(
                Component.translatable("trim.slop_armor.call_horse." + what, values)
                        .withStyle(ChatFormatting.GRAY),
                true);
    }

    /** Beside the player, where it can stand: first before them, then all around. */
    private static PaleHorse place(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        PaleHorse horse = new PaleHorse(HORSE, level);
        for (int i = 0; i < 8; i++) {
            float turn = player.getYRot() + (i % 2 == 0 ? 1 : -1) * 45 * ((i + 1) / 2);
            Vec3 at = player.position().add(Vec3.directionFromRotation(0, turn).scale(AWAY));
            for (int up : new int[] {0, 1, -1, 2, -2}) {
                BlockPos feet = BlockPos.containing(at.x, player.getY() + up, at.z);
                double floor = level.getBlockFloorHeight(feet);
                if (!Double.isFinite(floor)) {
                    continue;
                }
                // Its side to the player, ready to mount.
                horse.moveTo(at.x, feet.getY() + floor, at.z, turn + 90, 0);
                if (level.noCollision(horse)
                        && !level.containsAnyLiquid(horse.getBoundingBox())
                        && level.getWorldBorder().isWithinBounds(horse.blockPosition())) {
                    horse.setYBodyRot(turn + 90);
                    horse.setYHeadRot(turn + 90);
                    return horse;
                }
            }
        }
        return null;
    }
}
