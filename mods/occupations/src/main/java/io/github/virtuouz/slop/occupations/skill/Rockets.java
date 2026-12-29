package io.github.virtuouz.slop.occupations.skill;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import io.github.virtuouz.slop.occupations.SlopOccupations;
import io.github.virtuouz.slop.occupations.impl.Occupied;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.List;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.item.component.Fireworks;

/** A crossbow's ammunition. Loading, aim time and enchantments stay with the crossbow. */
public record Rockets() implements Skill {
    static final MapCodec<Rockets> CODEC = MapCodec.unit(new Rockets());
    public static final AttachmentType<Boolean> SHOT =
            AttachmentRegistry.create(
                    SlopOccupations.id("rocket_shot"), builder -> builder.persistent(Codec.BOOL));
    private static final Fireworks STARS =
            new Fireworks(
                    2,
                    List.of(
                            new FireworkExplosion(
                                    FireworkExplosion.Shape.STAR,
                                    IntList.of(0xff5522, 0xffc040),
                                    IntList.of(0x990018),
                                    true,
                                    false)));

    @Override
    public Type type() {
        return Type.FIREWORKS;
    }

    @Override
    public Runnable start(Mob mob) {
        return () -> {};
    }

    public static boolean uses(LivingEntity shooter) {
        return shooter instanceof Mob mob && Occupied.hasSkill(mob, Type.FIREWORKS);
    }

    public static ItemStack rocket() {
        ItemStack rocket = new ItemStack(Items.FIREWORK_ROCKET);
        rocket.set(DataComponents.FIREWORKS, STARS);
        return rocket;
    }
}
